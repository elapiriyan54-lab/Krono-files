package com.example.data.storage

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.example.model.ImageCompressPreset
import com.example.model.KronoFileItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream

object OfflinePdfImageTools {
  private const val A4_WIDTH_PT = 595
  private const val A4_HEIGHT_PT = 842
  private const val PDF_MARGIN_PT = 24
  private const val MAX_IMAGE_PDF_DECODE_DIM = 1654
  private const val MAX_RENDER_PDF_WIDTH_PX = 1240

  fun parsePageRange(spec: String, totalPages: Int): Result<IntRange> =
    runCatching {
      require(totalPages > 0) { "PDF has no readable pages" }
      val clean = spec.trim()
      require(clean.isNotEmpty()) { "Enter a page or range (e.g. 1-3)" }
      if ('-' in clean) {
        val parts = clean.split('-')
        require(parts.size == 2) { "Use format 'start-end' (e.g. 2-5)" }
        val start = parts[0].trim().toIntOrNull() ?: error("Invalid start page")
        val end = parts[1].trim().toIntOrNull() ?: error("Invalid end page")
        require(start in 1..totalPages) { "Start page must be between 1 and $totalPages" }
        require(end in start..totalPages) { "End page must be between $start and $totalPages" }
        start..end
      } else {
        val page = clean.toIntOrNull() ?: error("Invalid page number")
        require(page in 1..totalPages) { "Page must be between 1 and $totalPages" }
        page..page
      }
    }

  suspend fun getPdfPageCount(context: Context, item: KronoFileItem): Int =
    withContext(Dispatchers.IO) {
      runCatching {
        openReadPfd(context, item)?.use { pfd ->
          PdfRenderer(pfd).use { renderer -> renderer.pageCount }
        } ?: 0
      }.getOrDefault(0)
    }

  suspend fun imagesToSinglePdf(
    context: Context,
    images: List<KronoFileItem>,
    outputDir: File,
    outputBaseName: String = "Krono_Images_Bundle",
  ): Result<File> =
    withContext(Dispatchers.IO) {
      runCatching {
        require(images.isNotEmpty()) { "Select at least one image" }
        if (!outputDir.exists()) outputDir.mkdirs()
        val safeBase = sanitizeStem(outputBaseName, "Krono_Images_Bundle")
        val outFile = uniqueTarget(outputDir, "$safeBase.pdf")

        val decodedBitmaps = mutableListOf<Bitmap>()
        try {
          images.forEach { item ->
            decodeSampledBitmap(context, item, MAX_IMAGE_PDF_DECODE_DIM)?.let { decodedBitmaps.add(it) }
          }
          require(decodedBitmaps.isNotEmpty()) { "None of the selected images could be decoded" }

          val nativeWritten =
            runCatching {
                val doc = PdfDocument()
                try {
                  val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                  decodedBitmaps.forEachIndexed { idx, bmp ->
                    val pageInfo = PdfDocument.PageInfo.Builder(A4_WIDTH_PT, A4_HEIGHT_PT, idx + 1).create()
                    val page = doc.startPage(pageInfo)
                    val availW = (A4_WIDTH_PT - PDF_MARGIN_PT * 2).toFloat()
                    val availH = (A4_HEIGHT_PT - PDF_MARGIN_PT * 2).toFloat()
                    val scale = minOf(availW / bmp.width.coerceAtLeast(1), availH / bmp.height.coerceAtLeast(1))
                    val drawW = (bmp.width * scale).toInt().coerceAtLeast(1)
                    val drawH = (bmp.height * scale).toInt().coerceAtLeast(1)
                    val left = (A4_WIDTH_PT - drawW) / 2
                    val top = (A4_HEIGHT_PT - drawH) / 2
                    page.canvas.drawColor(android.graphics.Color.WHITE)
                    page.canvas.drawBitmap(bmp, null, Rect(left, top, left + drawW, top + drawH), paint)
                    doc.finishPage(page)
                  }
                  writePdfAtomically(doc, outFile)
                  outFile.exists() && outFile.length() > 32L
                } finally {
                  runCatching { doc.close() }
                }
              }
              .getOrDefault(false)

          if (!nativeWritten) {
            writeJpegPagesToPdfFallback(decodedBitmaps, outFile)
          }
        } finally {
          decodedBitmaps.forEach { bmp ->
            if (!bmp.isRecycled) bmp.recycle()
          }
        }
        outFile
      }
    }

  suspend fun mergePdfs(
    context: Context,
    pdfs: List<KronoFileItem>,
    outputDir: File,
    outputBaseName: String = "Merged_Document",
  ): Result<File> =
    withContext(Dispatchers.IO) {
      runCatching {
        require(pdfs.size >= 2) { "Select at least 2 PDF files to merge" }
        if (!outputDir.exists()) outputDir.mkdirs()
        val safeBase = sanitizeStem(outputBaseName, "Merged_Document")
        val outFile = uniqueTarget(outputDir, "$safeBase.pdf")

        val doc = PdfDocument()
        var totalPages = 0
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        try {
          pdfs.forEach { pdfItem ->
            openReadPfd(context, pdfItem)?.use { pfd ->
              PdfRenderer(pfd).use { renderer ->
                for (pageIdx in 0 until renderer.pageCount) {
                  renderer.openPage(pageIdx).use { srcPage ->
                    val pageW = srcPage.width.coerceAtLeast(1)
                    val pageH = srcPage.height.coerceAtLeast(1)
                    val renderScale =
                      if (pageW > MAX_RENDER_PDF_WIDTH_PX) MAX_RENDER_PDF_WIDTH_PX.toFloat() / pageW.toFloat()
                      else 1.5f.coerceAtMost(MAX_RENDER_PDF_WIDTH_PX.toFloat() / pageW.toFloat())
                    val bmpW = (pageW * renderScale).toInt().coerceIn(64, MAX_RENDER_PDF_WIDTH_PX)
                    val bmpH = (pageH * renderScale).toInt().coerceIn(64, (MAX_RENDER_PDF_WIDTH_PX * 2))
                    val bmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
                    try {
                      Canvas(bmp).drawColor(android.graphics.Color.WHITE)
                      srcPage.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                      val outInfo = PdfDocument.PageInfo.Builder(pageW, pageH, totalPages + 1).create()
                      val outPage = doc.startPage(outInfo)
                      outPage.canvas.drawBitmap(bmp, null, Rect(0, 0, pageW, pageH), paint)
                      doc.finishPage(outPage)
                      totalPages++
                    } finally {
                      if (!bmp.isRecycled) bmp.recycle()
                    }
                  }
                }
              }
            }
          }
          require(totalPages > 0) { "Selected PDFs contain no renderable pages" }
          writePdfAtomically(doc, outFile)
        } finally {
          runCatching { doc.close() }
        }
        outFile
      }
    }

  suspend fun splitPdf(
    context: Context,
    pdf: KronoFileItem,
    rangeSpec: String,
    outputDir: File,
    outputBaseName: String? = null,
  ): Result<File> =
    withContext(Dispatchers.IO) {
      runCatching {
        if (!outputDir.exists()) outputDir.mkdirs()
        val pfd = openReadPfd(context, pdf) ?: error("Unable to open PDF file")
        val doc = PdfDocument()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        var outFile: File? = null
        try {
          pfd.use {
            PdfRenderer(it).use { renderer ->
              val range = parsePageRange(rangeSpec, renderer.pageCount).getOrThrow()
              val defaultStem = "${pdf.name.substringBeforeLast('.')}_p${range.first}-${range.last}"
              val safeBase = sanitizeStem(outputBaseName ?: defaultStem, defaultStem)
              outFile = uniqueTarget(outputDir, "$safeBase.pdf")
              var outIndex = 1
              for (oneBased in range) {
                renderer.openPage(oneBased - 1).use { srcPage ->
                  val pageW = srcPage.width.coerceAtLeast(1)
                  val pageH = srcPage.height.coerceAtLeast(1)
                  val renderScale = (MAX_RENDER_PDF_WIDTH_PX.toFloat() / pageW.toFloat()).coerceIn(0.5f, 1.5f)
                  val bmpW = (pageW * renderScale).toInt().coerceIn(64, MAX_RENDER_PDF_WIDTH_PX)
                  val bmpH = (pageH * renderScale).toInt().coerceIn(64, MAX_RENDER_PDF_WIDTH_PX * 2)
                  val bmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
                  try {
                    Canvas(bmp).drawColor(android.graphics.Color.WHITE)
                    srcPage.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    val outInfo = PdfDocument.PageInfo.Builder(pageW, pageH, outIndex).create()
                    val outPage = doc.startPage(outInfo)
                    outPage.canvas.drawBitmap(bmp, null, Rect(0, 0, pageW, pageH), paint)
                    doc.finishPage(outPage)
                    outIndex++
                  } finally {
                    if (!bmp.isRecycled) bmp.recycle()
                  }
                }
              }
            }
          }
          val finalTarget = outFile ?: error("Split output failed")
          writePdfAtomically(doc, finalTarget)
          finalTarget
        } finally {
          runCatching { doc.close() }
        }
      }
    }

  suspend fun compressOrResizeImage(
    context: Context,
    image: KronoFileItem,
    preset: ImageCompressPreset,
    outputDir: File,
  ): Result<File> =
    withContext(Dispatchers.IO) {
      runCatching {
        if (!outputDir.exists()) outputDir.mkdirs()
        val decoded = decodeSampledBitmap(context, image, preset.maxDimPx)
          ?: error("Unable to decode image ${image.name}")
        val scaled =
          try {
            val w = decoded.width
            val h = decoded.height
            val longest = maxOf(w, h)
            if (longest > preset.maxDimPx && longest > 0) {
              val ratio = preset.maxDimPx.toFloat() / longest.toFloat()
              val targetW = (w * ratio).toInt().coerceAtLeast(1)
              val targetH = (h * ratio).toInt().coerceAtLeast(1)
              Bitmap.createScaledBitmap(decoded, targetW, targetH, true).also {
                if (it !== decoded && !decoded.isRecycled) decoded.recycle()
              }
            } else {
              decoded
            }
          } catch (t: Throwable) {
            if (!decoded.isRecycled) decoded.recycle()
            throw t
          }

        val stem = sanitizeStem(image.name.substringBeforeLast('.', image.name), "photo")
        val outFile = uniqueTarget(outputDir, "${stem}_compressed.jpg")
        val tmpFile = File(outFile.parentFile, ".${outFile.name}.tmp")
        try {
          val bytes =
            ByteArrayOutputStream().use { bos ->
              // Flatten alpha on white background before JPEG encode so PNG screenshots look crisp
              val rgbBitmap =
                if (scaled.hasAlpha()) {
                  Bitmap.createBitmap(scaled.width, scaled.height, Bitmap.Config.ARGB_8888).also { flat ->
                    val c = Canvas(flat)
                    c.drawColor(android.graphics.Color.WHITE)
                    c.drawBitmap(scaled, 0f, 0f, null)
                  }
                } else {
                  scaled
                }
              try {
                rgbBitmap.compress(Bitmap.CompressFormat.JPEG, preset.jpegQuality, bos)
              } finally {
                if (rgbBitmap !== scaled && !rgbBitmap.isRecycled) rgbBitmap.recycle()
              }
              bos.toByteArray()
            }
          FileOutputStream(tmpFile).use { fos ->
            fos.write(bytes)
            fos.flush()
          }
          if (!tmpFile.renameTo(outFile)) {
            tmpFile.copyTo(outFile, overwrite = true)
            tmpFile.delete()
          }
          outFile
        } catch (t: Throwable) {
          runCatching { tmpFile.delete() }
          throw t
        } finally {
          if (!scaled.isRecycled) scaled.recycle()
        }
      }
    }

  private fun decodeSampledBitmap(
    context: Context,
    item: KronoFileItem,
    maxLongEdgePx: Int,
  ): Bitmap? {
    val file = File(item.absolutePath)
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    if (file.exists() && file.canRead()) {
      BitmapFactory.decodeFile(file.absolutePath, bounds)
    } else if (!item.contentUri.isNullOrBlank()) {
      context.contentResolver.openInputStream(Uri.parse(item.contentUri))?.use { input ->
        BitmapFactory.decodeStream(input, null, bounds)
      }
    }
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

    var sampleSize = 1
    var longest = maxOf(bounds.outWidth, bounds.outHeight)
    while (longest / (sampleSize * 2) >= maxLongEdgePx) {
      sampleSize *= 2
    }
    val decodeOpts =
      BitmapFactory.Options().apply {
        inSampleSize = sampleSize
        inPreferredConfig = Bitmap.Config.ARGB_8888
      }
    return if (file.exists() && file.canRead()) {
      BitmapFactory.decodeFile(file.absolutePath, decodeOpts)
    } else if (!item.contentUri.isNullOrBlank()) {
      context.contentResolver.openInputStream(Uri.parse(item.contentUri))?.use { input ->
        BitmapFactory.decodeStream(input, null, decodeOpts)
      }
    } else {
      null
    }
  }

  private fun openReadPfd(context: Context, item: KronoFileItem): ParcelFileDescriptor? {
    val f = File(item.absolutePath)
    if (f.exists() && f.canRead()) {
      return runCatching { ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY) }.getOrNull()
    }
    if (!item.contentUri.isNullOrBlank()) {
      return runCatching {
        context.contentResolver.openFileDescriptor(Uri.parse(item.contentUri), "r")
      }.getOrNull()
    }
    return null
  }

  private fun writePdfAtomically(doc: PdfDocument, outFile: File) {
    val tmp = File(outFile.parentFile, ".${outFile.name}.tmp")
    try {
      FileOutputStream(tmp).use { fos ->
        doc.writeTo(fos)
        fos.flush()
      }
      if (!tmp.renameTo(outFile)) {
        tmp.copyTo(outFile, overwrite = true)
        tmp.delete()
      }
    } catch (t: Throwable) {
      runCatching { tmp.delete() }
      throw t
    }
  }

  private fun sanitizeStem(raw: String, fallback: String): String {
    val clean =
      raw.trim()
        .removeSuffix(".pdf")
        .removeSuffix(".PDF")
        .replace(Regex("[\\\\/:*?\"<>|\\u0000-\\u001F]"), "_")
        .take(80)
        .trim('.')
    return clean.ifBlank { fallback }
  }

  private fun uniqueTarget(dir: File, desiredName: String): File {
    val base = File(dir, desiredName)
    if (!base.exists()) return base
    val dotIdx = desiredName.lastIndexOf('.')
    val stem = if (dotIdx > 0) desiredName.substring(0, dotIdx) else desiredName
    val ext = if (dotIdx > 0) desiredName.substring(dotIdx) else ""
    var count = 1
    while (true) {
      val candidate = File(dir, "${stem}_$count$ext")
      if (!candidate.exists()) return candidate
      count++
    }
  }

  private fun writeJpegPagesToPdfFallback(bitmaps: List<Bitmap>, outFile: File) {
    val tmp = File(outFile.parentFile, ".${outFile.name}.tmp")
    val availW = (A4_WIDTH_PT - PDF_MARGIN_PT * 2).toFloat()
    val availH = (A4_HEIGHT_PT - PDF_MARGIN_PT * 2).toFloat()

    // Flatten each bitmap onto white canvas and compress as baseline JPEG for /DCTDecode XObjects
    data class EncodedPage(val jpeg: ByteArray, val imgW: Int, val imgH: Int, val drawW: Float, val drawH: Float, val x: Float, val y: Float)
    val encodedPages =
      bitmaps.map { src ->
        val flat =
          if (src.hasAlpha()) {
            Bitmap.createBitmap(src.width.coerceAtLeast(1), src.height.coerceAtLeast(1), Bitmap.Config.ARGB_8888).also { f ->
              val c = Canvas(f)
              c.drawColor(android.graphics.Color.WHITE)
              c.drawBitmap(src, 0f, 0f, null)
            }
          } else {
            src
          }
        val jpegBytes =
          try {
            ByteArrayOutputStream().use { bos ->
              flat.compress(Bitmap.CompressFormat.JPEG, 88, bos)
              bos.toByteArray()
            }
          } finally {
            if (flat !== src && !flat.isRecycled) flat.recycle()
          }
        val w = src.width.coerceAtLeast(1)
        val h = src.height.coerceAtLeast(1)
        val scale = minOf(availW / w.toFloat(), availH / h.toFloat())
        val dw = (w * scale).coerceAtLeast(1f)
        val dh = (h * scale).coerceAtLeast(1f)
        EncodedPage(
          jpeg = jpegBytes,
          imgW = w,
          imgH = h,
          drawW = dw,
          drawH = dh,
          x = (A4_WIDTH_PT - dw) / 2f,
          y = (A4_HEIGHT_PT - dh) / 2f,
        )
      }

    // Object numbering:
    // 1: Catalog, 2: Pages
    // Per page i (0-based): pageObj = 3 + i*3, imgObj = 4 + i*3, contentObj = 5 + i*3
    val objects = mutableListOf<ByteArray>()
    val pageIds = encodedPages.indices.map { 3 + it * 3 }
    objects += "<< /Type /Catalog /Pages 2 0 R >>".toByteArray(Charsets.US_ASCII)
    objects += "<< /Type /Pages /Kids [${pageIds.joinToString(" ") { "$it 0 R" }}] /Count ${encodedPages.size} >>".toByteArray(Charsets.US_ASCII)

    encodedPages.forEachIndexed { idx, pg ->
      val pageId = 3 + idx * 3
      val imgId = pageId + 1
      val contentId = pageId + 2
      val pageDict =
        "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 $A4_WIDTH_PT $A4_HEIGHT_PT] " +
          "/Resources << /XObject << /Im0 $imgId 0 R >> >> /Contents $contentId 0 R >>"
      objects += pageDict.toByteArray(Charsets.US_ASCII)

      val imgStream = ByteArrayOutputStream()
      val imgHdr =
        "<< /Type /XObject /Subtype /Image /Width ${pg.imgW} /Height ${pg.imgH} " +
          "/ColorSpace /DeviceRGB /BitsPerComponent 8 /Filter /DCTDecode /Length ${pg.jpeg.size} >>\nstream\n"
      imgStream.write(imgHdr.toByteArray(Charsets.US_ASCII))
      imgStream.write(pg.jpeg)
      imgStream.write("\nendstream".toByteArray(Charsets.US_ASCII))
      objects += imgStream.toByteArray()

      val contentOps =
        java.lang.String.format(
          java.util.Locale.US,
          "q\n%.2f 0 0 %.2f %.2f %.2f cm\n/Im0 Do\nQ\n",
          pg.drawW,
          pg.drawH,
          pg.x,
          pg.y,
        )
      val contentBytes = contentOps.toByteArray(Charsets.US_ASCII)
      val contentFull =
        "<< /Length ${contentBytes.size} >>\nstream\n$contentOps\nendstream".toByteArray(Charsets.US_ASCII)
      objects += contentFull
    }

    try {
      FileOutputStream(tmp).use { fos ->
        val offsets = IntArray(objects.size + 1)
        var pos = 0
        fun writeAscii(s: String) {
          val b = s.toByteArray(Charsets.US_ASCII)
          fos.write(b)
          pos += b.size
        }
        writeAscii("%PDF-1.4\n%\u00E2\u00E3\u00CF\u00D3\n")
        objects.forEachIndexed { i, objBytes ->
          val objNum = i + 1
          offsets[objNum] = pos
          writeAscii("$objNum 0 obj\n")
          fos.write(objBytes)
          pos += objBytes.size
          writeAscii("\nendobj\n")
        }
        val xrefPos = pos
        writeAscii("xref\n0 ${objects.size + 1}\n")
        writeAscii("0000000000 65535 f \n")
        for (i in 1..objects.size) {
          writeAscii(java.lang.String.format(java.util.Locale.US, "%010d 00000 n \n", offsets[i]))
        }
        writeAscii("trailer\n<< /Size ${objects.size + 1} /Root 1 0 R >>\nstartxref\n$xrefPos\n%%EOF\n")
        fos.flush()
      }
      if (!tmp.renameTo(outFile)) {
        tmp.copyTo(outFile, overwrite = true)
        tmp.delete()
      }
    } catch (t: Throwable) {
      runCatching { tmp.delete() }
      throw t
    }
  }
}
