package com.example.data.network

import android.content.Context
import android.net.Uri
import com.example.data.storage.KronoStorageRepository
import com.example.model.WifiSharedItem
import com.example.util.FormatUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

class KronoWifiTransferServer(
  private val context: Context,
  private val uploadsDir: File,
  private val onEvent: (direction: String, fileName: String, sizeBytes: Long) -> Unit = { _, _, _ -> },
  private val onFileUploaded: (File) -> Unit = {},
) {
  @Volatile private var serverSocket: ServerSocket? = null
  @Volatile private var acceptJob: Job? = null
  @Volatile private var scope: CoroutineScope? = null
  @Volatile private var sharedItemsSnapshot: List<WifiSharedItem> = emptyList()

  val isRunning: Boolean
    get() = serverSocket?.let { !it.isClosed } == true

  val localPort: Int
    get() = serverSocket?.localPort ?: 0

  fun updateSharedItems(items: List<WifiSharedItem>) {
    sharedItemsSnapshot = items.toList()
  }

  fun start(preferredPort: Int = 0): Result<Pair<String, Int>> =
    runCatching {
      if (isRunning) {
        val ip = resolveLocalIpv4Address()
        return@runCatching ip to localPort
      }
      if (!uploadsDir.exists()) uploadsDir.mkdirs()
      val socket =
        runCatching { ServerSocket(preferredPort) }
          .getOrElse { ServerSocket(0) }
      serverSocket = socket
      val newScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
      scope = newScope
      acceptJob =
        newScope.launch {
          while (isActive && !socket.isClosed) {
            val client =
              runCatching { socket.accept() }.getOrNull() ?: break
            newScope.launch {
              runCatching { handleClient(client) }
              runCatching { client.close() }
            }
          }
        }
      val ip = resolveLocalIpv4Address()
      ip to socket.localPort
    }

  fun stop() {
    runCatching { acceptJob?.cancel() }
    acceptJob = null
    runCatching { serverSocket?.close() }
    serverSocket = null
    runCatching { scope?.cancel() }
    scope = null
  }

  private fun handleClient(socket: Socket) {
    socket.soTimeout = 30_000
    val input = BufferedInputStream(socket.getInputStream(), 16 * 1024)
    val output = socket.getOutputStream()

    val requestLine = readAsciiLine(input, maxLen = 4096) ?: return
    val parts = requestLine.split(' ')
    if (parts.size < 2) {
      writeSimpleResponse(output, 400, "text/plain; charset=utf-8", "Bad Request")
      return
    }
    val method = parts[0].uppercase()
    val rawTarget = parts[1]
    val pathOnly = rawTarget.substringBefore('?')
    val queryString = rawTarget.substringAfter('?', "")

    val headers = HashMap<String, String>()
    var headerBytes = 0
    while (true) {
      val line = readAsciiLine(input, maxLen = 8192) ?: break
      if (line.isEmpty()) break
      headerBytes += line.length
      if (headerBytes > MAX_HEADER_BYTES) {
        writeSimpleResponse(output, 431, "text/plain; charset=utf-8", "Headers Too Large")
        return
      }
      val colon = line.indexOf(':')
      if (colon > 0) {
        val key = line.substring(0, colon).trim().lowercase()
        val value = line.substring(colon + 1).trim()
        headers[key] = value
      }
    }

    when {
      method == "GET" && (pathOnly == "/" || pathOnly == "/index.html") -> {
        val html = buildPortalHtml(sharedItemsSnapshot)
        writeSimpleResponse(output, 200, "text/html; charset=utf-8", html)
      }
      method == "GET" && pathOnly == "/download" -> {
        val idxParam =
          queryString.split('&')
            .mapNotNull { kv ->
              val eq = kv.indexOf('=')
              if (eq > 0) kv.substring(0, eq) to kv.substring(eq + 1) else null
            }
            .firstOrNull { it.first == "id" || it.first == "idx" }
            ?.second
            ?.toIntOrNull()
        val item = idxParam?.let { sharedItemsSnapshot.getOrNull(it) }
        if (item == null) {
          writeSimpleResponse(output, 404, "text/plain; charset=utf-8", "Shared file not found")
          return
        }
        streamFileDownload(output, item)
      }
      method == "POST" && pathOnly == "/upload" -> {
        val contentLength = headers["content-length"]?.toLongOrNull() ?: -1L
        val contentType = headers["content-type"].orEmpty()
        val boundary = extractMultipartBoundary(contentType)
        if (boundary.isNullOrBlank() || contentLength <= 0L) {
          writeSimpleResponse(output, 400, "text/plain; charset=utf-8", "Invalid multipart upload")
          return
        }
        val savedFiles = saveMultipartUploads(input, contentLength, boundary)
        val statusHtml =
          if (savedFiles.isNotEmpty()) {
            val names = savedFiles.joinToString(", ") { escapeHtml(it.name) }
            buildPortalHtml(
              sharedItemsSnapshot,
              bannerMessage = "Uploaded ${savedFiles.size} file(s) to KronoFiles/Uploads: $names",
            )
          } else {
            buildPortalHtml(
              sharedItemsSnapshot,
              bannerMessage = "No valid file received in upload request.",
            )
          }
        writeSimpleResponse(output, 200, "text/html; charset=utf-8", statusHtml)
      }
      else -> {
        writeSimpleResponse(output, 404, "text/plain; charset=utf-8", "Not Found")
      }
    }
  }

  private fun streamFileDownload(output: OutputStream, item: WifiSharedItem) {
    val file = File(item.absolutePath)
    val stream: InputStream? =
      when {
        file.exists() && file.canRead() && !file.isDirectory -> FileInputStream(file)
        !item.contentUri.isNullOrBlank() ->
          runCatching { context.contentResolver.openInputStream(Uri.parse(item.contentUri)) }.getOrNull()
        else -> null
      }
    if (stream == null) {
      writeSimpleResponse(output, 404, "text/plain; charset=utf-8", "File unavailable")
      return
    }
    val safeName = sanitizeHeaderFileName(item.name)
    val mime = KronoStorageRepository.guessMimeType(item.extension)
    val lengthHeader = if (file.exists() && file.canRead()) "Content-Length: ${file.length()}\r\n" else ""
    val headerText =
      "HTTP/1.1 200 OK\r\n" +
        "Content-Type: $mime\r\n" +
        "Content-Disposition: attachment; filename=\"$safeName\"\r\n" +
        lengthHeader +
        "Cache-Control: no-store\r\n" +
        "Connection: close\r\n\r\n"
    output.write(headerText.toByteArray(StandardCharsets.US_ASCII))
    var sentBytes = 0L
    stream.use { input ->
      val buf = ByteArray(32 * 1024)
      while (true) {
        val n = input.read(buf)
        if (n <= 0) break
        output.write(buf, 0, n)
        sentBytes += n
      }
    }
    output.flush()
    onEvent("DOWNLOAD", item.name, sentBytes)
  }

  private fun saveMultipartUploads(
    input: BufferedInputStream,
    contentLength: Long,
    boundary: String,
  ): List<File> {
    if (!uploadsDir.exists()) uploadsDir.mkdirs()
    val tmpBody = File.createTempFile("krono_upload_", ".part", uploadsDir)
    val saved = mutableListOf<File>()
    try {
      // Stream exact Content-Length bytes into temporary file on disk (O(1) RAM regardless of file size)
      var remaining = contentLength
      FileOutputStream(tmpBody).use { fos ->
        val buf = ByteArray(32 * 1024)
        while (remaining > 0L) {
          val toRead = minOf(buf.size.toLong(), remaining).toInt()
          val n = input.read(buf, 0, toRead)
          if (n <= 0) break
          fos.write(buf, 0, n)
          remaining -= n
        }
        fos.flush()
      }

      val boundaryBytes = "--$boundary".toByteArray(StandardCharsets.ISO_8859_1)
      val headerEndSep = byteArrayOf('\r'.code.toByte(), '\n'.code.toByte(), '\r'.code.toByte(), '\n'.code.toByte())

      FileInputStream(tmpBody).buffered(64 * 1024).use { bodyStream ->
        val rawBytes = bodyStream.readBytes()
        var pos = indexOfBytes(rawBytes, boundaryBytes, 0)
        while (pos >= 0) {
          var partStart = pos + boundaryBytes.size
          // End of multipart ("--")
          if (partStart + 1 < rawBytes.size &&
            rawBytes[partStart] == '-'.code.toByte() &&
            rawBytes[partStart + 1] == '-'.code.toByte()
          ) {
            break
          }
          if (partStart + 1 < rawBytes.size &&
            rawBytes[partStart] == '\r'.code.toByte() &&
            rawBytes[partStart + 1] == '\n'.code.toByte()
          ) {
            partStart += 2
          }
          val hdrEnd = indexOfBytes(rawBytes, headerEndSep, partStart)
          if (hdrEnd < 0) break
          val partHeaders = String(rawBytes, partStart, hdrEnd - partStart, StandardCharsets.UTF_8)
          val dataStart = hdrEnd + 4
          val nextBoundary = indexOfBytes(rawBytes, boundaryBytes, dataStart)
          if (nextBoundary < 0) break
          var dataEnd = nextBoundary
          if (dataEnd >= 2 &&
            rawBytes[dataEnd - 2] == '\r'.code.toByte() &&
            rawBytes[dataEnd - 1] == '\n'.code.toByte()
          ) {
            dataEnd -= 2
          }

          val rawFilename = extractDispositionFilename(partHeaders)
          if (!rawFilename.isNullOrBlank() && dataEnd >= dataStart) {
            val safeName = sanitizeUploadFileName(rawFilename)
            val target = safeUniqueTargetInUploads(uploadsDir, safeName)
            FileOutputStream(target).use { fos ->
              fos.write(rawBytes, dataStart, dataEnd - dataStart)
              fos.flush()
            }
            saved.add(target)
            onEvent("UPLOAD", target.name, target.length())
            onFileUploaded(target)
          }
          pos = nextBoundary
        }
      }
    } finally {
      runCatching { tmpBody.delete() }
    }
    return saved
  }

  private fun writeSimpleResponse(
    output: OutputStream,
    statusCode: Int,
    contentType: String,
    body: String,
  ) {
    val bodyBytes = body.toByteArray(StandardCharsets.UTF_8)
    val statusText =
      when (statusCode) {
        200 -> "OK"
        400 -> "Bad Request"
        404 -> "Not Found"
        431 -> "Request Header Fields Too Large"
        else -> "Error"
      }
    val headers =
      "HTTP/1.1 $statusCode $statusText\r\n" +
        "Content-Type: $contentType\r\n" +
        "Content-Length: ${bodyBytes.size}\r\n" +
        "Cache-Control: no-store\r\n" +
        "Connection: close\r\n\r\n"
    output.write(headers.toByteArray(StandardCharsets.US_ASCII))
    output.write(bodyBytes)
    output.flush()
  }

  private fun readAsciiLine(input: InputStream, maxLen: Int): String? {
    val out = ByteArrayOutputStream(128)
    var prevCr = false
    while (out.size() < maxLen) {
      val b = input.read()
      if (b == -1) {
        return if (out.size() == 0) null else String(out.toByteArray(), StandardCharsets.ISO_8859_1)
      }
      if (b == '\n'.code) {
        val raw = out.toByteArray()
        val len = if (prevCr && raw.isNotEmpty()) raw.size - 1 else raw.size
        return String(raw, 0, len, StandardCharsets.ISO_8859_1)
      }
      prevCr = (b == '\r'.code)
      out.write(b)
    }
    return String(out.toByteArray(), StandardCharsets.ISO_8859_1)
  }

  companion object {
    private const val MAX_HEADER_BYTES = 64 * 1024

    fun resolveLocalIpv4Address(): String {
      val interfaces =
        runCatching { NetworkInterface.getNetworkInterfaces()?.toList().orEmpty() }
          .getOrDefault(emptyList())
      val candidates = mutableListOf<Pair<Int, String>>()
      for (ni in interfaces) {
        val isUp = runCatching { ni.isUp && !ni.isLoopback }.getOrDefault(false)
        if (!isUp) continue
        val ifaceName = ni.name.lowercase()
        val priority =
          when {
            ifaceName.startsWith("wlan") || ifaceName.startsWith("ap") || ifaceName.startsWith("swlan") -> 0
            ifaceName.startsWith("eth") -> 1
            else -> 2
          }
        for (addr in ni.inetAddresses.toList()) {
          if (addr is Inet4Address && !addr.isLoopbackAddress && addr.isSiteLocalAddress) {
            candidates.add(priority to (addr.hostAddress ?: continue))
          }
        }
      }
      return candidates.minByOrNull { it.first }?.second ?: "127.0.0.1"
    }

    fun escapeHtml(raw: String): String =
      buildString(raw.length) {
        for (ch in raw) {
          when (ch) {
            '&' -> append("&amp;")
            '<' -> append("&lt;")
            '>' -> append("&gt;")
            '"' -> append("&quot;")
            '\'' -> append("&#39;")
            else -> append(ch)
          }
        }
      }

    fun sanitizeUploadFileName(raw: String): String {
      val decoded =
        runCatching { URLDecoder.decode(raw, StandardCharsets.UTF_8.name()) }
          .getOrDefault(raw)
      val baseOnly = decoded.substringAfterLast('/').substringAfterLast('\\')
      val clean =
        baseOnly.trim()
          .replace(Regex("[\\\\/:*?\"<>|\\u0000-\\u001F]"), "_")
          .replace("..", "_")
          .take(120)
          .trim('.')
      return clean.ifBlank { "uploaded_${System.currentTimeMillis()}.bin" }
    }

    fun sanitizeHeaderFileName(raw: String): String =
      raw.replace(Regex("[\"\\r\\n\\\\/;]"), "_").ifBlank { "file.bin" }

    fun safeUniqueTargetInUploads(uploadsDir: File, desiredName: String): File {
      val cleanName = sanitizeUploadFileName(desiredName)
      val dirCanon = uploadsDir.canonicalPath
      val dirPrefix = if (dirCanon.endsWith(File.separator)) dirCanon else "$dirCanon${File.separator}"
      val dot = cleanName.lastIndexOf('.')
      val stem = if (dot > 0) cleanName.substring(0, dot) else cleanName
      val ext = if (dot > 0) cleanName.substring(dot) else ""
      var idx = 0
      while (true) {
        val name = if (idx == 0) cleanName else "${stem}_$idx$ext"
        val candidate = File(uploadsDir, name)
        val candCanon = candidate.canonicalPath
        require(candCanon.startsWith(dirPrefix)) { "Upload path escapes target directory" }
        if (!candidate.exists()) return candidate
        idx++
      }
    }

    fun extractMultipartBoundary(contentType: String): String? {
      val regex = Regex("boundary=(?:\"([^\"]+)\"|([^;\\s]+))", RegexOption.IGNORE_CASE)
      val match = regex.find(contentType) ?: return null
      return (match.groupValues[1].ifBlank { match.groupValues[2] }).trim()
    }

    fun extractDispositionFilename(headersBlock: String): String? {
      val regex = Regex("filename=\"([^\"]*)\"", RegexOption.IGNORE_CASE)
      return regex.find(headersBlock)?.groupValues?.getOrNull(1)
    }

    private fun indexOfBytes(haystack: ByteArray, needle: ByteArray, fromIndex: Int): Int {
      if (needle.isEmpty() || fromIndex > haystack.size - needle.size) return -1
      outer@ for (i in fromIndex..(haystack.size - needle.size)) {
        for (j in needle.indices) {
          if (haystack[i + j] != needle[j]) continue@outer
        }
        return i
      }
      return -1
    }

    fun buildPortalHtml(
      items: List<WifiSharedItem>,
      bannerMessage: String? = null,
    ): String {
      val bannerHtml =
        if (!bannerMessage.isNullOrBlank()) {
          "<div class=\"banner\">${escapeHtml(bannerMessage)}</div>"
        } else {
          ""
        }
      val rowsHtml =
        if (items.isEmpty()) {
          "<div class=\"empty\">No shared files selected yet. Add files in KronoFiles on your device or upload files below.</div>"
        } else {
          items.mapIndexed { idx, item ->
            val name = escapeHtml(item.name)
            val size = escapeHtml(FormatUtils.formatBytes(item.sizeBytes))
            val rel = escapeHtml(item.relativePath)
            "<div class=\"row\"><div><div class=\"name\">$name</div><div class=\"meta\">$size • $rel</div></div><a class=\"btn\" href=\"/download?id=$idx\">Download</a></div>"
          }.joinToString("")
        }
      return """
        <!doctype html>
        <html lang="en">
        <head>
          <meta charset="utf-8" />
          <meta name="viewport" content="width=device-width,initial-scale=1" />
          <title>KronoFiles Wi-Fi Transfer</title>
          <style>
            body{margin:0;padding:24px;font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,sans-serif;background:#EBF2FA;color:#0F172A;}
            .wrap{max-width:720px;margin:0 auto;}
            .card{background:#F5F9FF;border-radius:26px;padding:22px;margin-bottom:18px;box-shadow:8px 12px 24px rgba(148,163,184,0.34),inset 2px 2px 6px #FFFFFF;}
            h1{margin:0 0 6px 0;font-size:24px;color:#0F172A;}
            .sub{margin:0;font-size:14px;color:#475569;}
            .banner{background:#DCFCE7;color:#065F46;padding:12px 16px;border-radius:18px;margin-bottom:16px;font-weight:600;}
            .row{display:flex;justify-content:space-between;align-items:center;gap:12px;padding:14px 16px;border-radius:20px;background:#FFFFFF;margin-top:10px;box-shadow:3px 5px 12px rgba(148,163,184,0.2);}
            .name{font-weight:600;word-break:break-word;}
            .meta{font-size:12px;color:#64748B;margin-top:2px;}
            .btn{display:inline-block;padding:10px 16px;border-radius:16px;background:linear-gradient(135deg,#0369A1,#0284C7);color:#FFFFFF;text-decoration:none;font-weight:600;border:none;cursor:pointer;white-space:nowrap;}
            input[type=file]{display:block;width:100%;margin:12px 0;padding:12px;border-radius:16px;background:#E2ECF8;box-sizing:border-box;}
            .empty{padding:18px;border-radius:18px;background:#F1F5F9;color:#475569;text-align:center;}
          </style>
        </head>
        <body>
          <div class="wrap">
            <div class="card">
              <h1>KronoFiles Wi-Fi Transfer</h1>
              <p class="sub">100% offline LAN &amp; hotspot transfer — files stay on your local network.</p>
            </div>
            $bannerHtml
            <div class="card">
              <h2 style="margin:0 0 8px 0;font-size:18px;">Send File to Device</h2>
              <form method="POST" action="/upload" enctype="multipart/form-data">
                <input type="file" name="file" required />
                <button class="btn" type="submit">Upload to KronoFiles</button>
              </form>
            </div>
            <div class="card">
              <h2 style="margin:0 0 8px 0;font-size:18px;">Shared from Device (${items.size})</h2>
              $rowsHtml
            </div>
          </div>
        </body>
        </html>
      """.trimIndent()
    }
  }
}
