package com.example.viewmodel

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.storage.OfficeDocEngine
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.util.Collections

enum class StudioMode {
  TEXT_CODE,
  DOCX,
  XLSX,
  PDF_VIEW,
}

data class DocStudioUiState(
  val fileName: String = "Untitled.txt",
  val filePath: String = "",
  val contentUri: String? = null,
  val extension: String = "txt",
  val mode: StudioMode = StudioMode.TEXT_CODE,
  val textContent: String = "",
  val undoStack: List<String> = emptyList(),
  val redoStack: List<String> = emptyList(),
  val sheetGrid: List<List<String>> = emptyList(),
  val pdfPageCount: Int = 0,
  val showCodePreview: Boolean = false,
  val isLoading: Boolean = false,
  val hasUnsavedChanges: Boolean = false,
  val statusMessage: String? = null,
)

class DocStudioViewModel(application: Application) : AndroidViewModel(application) {
  private val _state = MutableStateFlow(DocStudioUiState())
  val state: StateFlow<DocStudioUiState> = _state.asStateFlow()

  private val pdfPageCache: MutableMap<Int, Bitmap> =
    Collections.synchronizedMap(
      object : LinkedHashMap<Int, Bitmap>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Int, Bitmap>?): Boolean = size > 8
      }
    )

  private var originalSavedPath: String? = null
  private var openJob: Job? = null

  private fun notifyMediaScanner(path: String) {
    if (path.isNotBlank() && !path.startsWith("content://")) {
      runCatching {
        MediaScannerConnection.scanFile(getApplication(), arrayOf(path), null, null)
      }
    }
  }

  private fun resolveActiveRoot(): File {
    val app = getApplication<Application>()
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      if (runCatching { Environment.isExternalStorageManager() }.getOrDefault(false)) {
        val ext = Environment.getExternalStorageDirectory()
        if (ext.exists() && ext.canWrite()) return ext
      }
    } else {
      val hasWrite =
        androidx.core.content.ContextCompat.checkSelfPermission(
          app,
          android.Manifest.permission.WRITE_EXTERNAL_STORAGE,
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
      if (hasWrite) {
        val ext = Environment.getExternalStorageDirectory()
        if (ext.exists() && ext.canWrite()) return ext
      }
    }
    return File(app.filesDir, "KronoStorage").apply { mkdirs() }
  }

  private fun activeDocsDir(): File = File(resolveActiveRoot(), "Documents").apply { mkdirs() }

  suspend fun loadPdfPage(pageIndex: Int): Bitmap? {
    pdfPageCache[pageIndex]?.let { cached ->
      if (!cached.isRecycled) return cached
    }
    val s = _state.value
    val bmp = OfficeDocEngine.renderPdfPage(getApplication(), s.filePath, s.contentUri, pageIndex)
    if (bmp != null) {
      pdfPageCache[pageIndex] = bmp
    }
    return bmp
  }

  fun openOrCreate(
    filePath: String,
    newExtension: String,
    targetFolder: String,
    contentUri: String? = null,
    displayName: String? = null,
  ) {
    openJob?.cancel()
    openJob = viewModelScope.launch {
      pdfPageCache.clear()
      _state.update {
        it.copy(
          isLoading = true,
          pdfPageCount = 0,
          showCodePreview = false,
          contentUri = contentUri,
        )
      }
      val file = File(filePath)
      val hasLocalFile = filePath.isNotBlank() && file.exists()
      val hasUri = !contentUri.isNullOrBlank()
      if (hasLocalFile || hasUri) {
        originalSavedPath = if (hasLocalFile && !hasUri) file.absolutePath else null
        val resolvedName =
          displayName?.takeIf { it.isNotBlank() }
            ?: file.name.ifBlank { "Document.${newExtension.ifBlank { "txt" }}" }
        val ext =
          resolvedName.substringAfterLast('.', newExtension.ifBlank { "txt" }).lowercase()
        when (ext) {
          "pdf" -> {
            val pageCount = OfficeDocEngine.getPdfPageCount(getApplication(), filePath, contentUri)
            _state.update {
              it.copy(
                fileName = resolvedName,
                filePath = filePath,
                contentUri = contentUri,
                extension = ext,
                mode = StudioMode.PDF_VIEW,
                pdfPageCount = pageCount,
                isLoading = false,
                hasUnsavedChanges = false,
              )
            }
          }
          "docx" -> {
            val text = OfficeDocEngine.readDocxText(getApplication(), filePath, contentUri)
            _state.update {
              it.copy(
                fileName = resolvedName,
                filePath = filePath,
                contentUri = contentUri,
                extension = ext,
                mode = StudioMode.DOCX,
                textContent = text,
                undoStack = emptyList(),
                redoStack = emptyList(),
                isLoading = false,
                hasUnsavedChanges = false,
              )
            }
          }
          "xlsx" -> {
            val grid = OfficeDocEngine.readXlsxGrid(getApplication(), filePath, contentUri)
            _state.update {
              it.copy(
                fileName = resolvedName,
                filePath = filePath,
                contentUri = contentUri,
                extension = ext,
                mode = StudioMode.XLSX,
                sheetGrid = grid,
                isLoading = false,
                hasUnsavedChanges = false,
              )
            }
          }
          "csv" -> {
            val grid = OfficeDocEngine.readCsvGrid(getApplication(), filePath, contentUri)
            _state.update {
              it.copy(
                fileName = resolvedName,
                filePath = filePath,
                contentUri = contentUri,
                extension = ext,
                mode = StudioMode.XLSX,
                sheetGrid = grid,
                isLoading = false,
                hasUnsavedChanges = false,
              )
            }
          }
          else -> {
            val text = OfficeDocEngine.readTextContent(getApplication(), filePath, contentUri)
            _state.update {
              it.copy(
                fileName = resolvedName,
                filePath = filePath,
                contentUri = contentUri,
                extension = ext,
                mode = StudioMode.TEXT_CODE,
                textContent = text,
                undoStack = emptyList(),
                redoStack = emptyList(),
                isLoading = false,
                hasUnsavedChanges = false,
              )
            }
          }
        }
        return@launch
      }

      // Create new offline document
      originalSavedPath = null
      val baseRoot = resolveActiveRoot()
      val folderDir =
        if (targetFolder.isBlank()) activeDocsDir()
        else File(baseRoot, targetFolder).apply { mkdirs() }
      val ext = newExtension.lowercase().ifBlank { "txt" }
      val prefix =
        when (ext) {
          "pdf" -> "Krono_PDF"
          "docx" -> "Krono_Doc"
          "xlsx", "csv" -> "Krono_Sheet"
          else -> "Krono_Note"
        }
      val newFile = resolveUniqueNewFile(folderDir, prefix, ext)
      val name = newFile.name
      val starterText =
        when (ext) {
          "html", "htm" -> "<!DOCTYPE html>\n<html>\n<head><title>KronoPage</title></head>\n<body>\n  <h1>Hello KronoFiles</h1>\n</body>\n</html>"
          "css" -> ".glass {\n  background: rgba(11, 14, 23, 0.7);\n  border: 1px solid #00E5FF;\n}"
          "js" -> "// Offline JavaScript\nconsole.log('KronoFiles Studio Ready');"
          "json" -> "{\n  \"app\": \"KronoFiles\",\n  \"offline\": true\n}\n"
          "xml" -> "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<document>\n  <title>KronoFiles</title>\n</document>\n"
          "kt" -> "// Kotlin Snippet\nfun main() {\n  println(\"KronoFiles Studio\")\n}\n"
          "py" -> "# Python Script\nprint(\"KronoFiles Studio Ready\")\n"
          "md" -> "# New Offline Note\n\n- Created inside KronoFiles Studio"
          "pdf" -> "Title: Offline PDF Document\n\nWrite your notes here and tap Save to compile a real PDF."
          "docx" -> "New Word document created offline in KronoFiles Studio."
          else -> "New offline document created in KronoFiles Studio."
        }
      val mode =
        when (ext) {
          "docx" -> StudioMode.DOCX
          "xlsx", "csv" -> StudioMode.XLSX
          "pdf" -> StudioMode.TEXT_CODE // Write text then save/export directly to PDF!
          else -> StudioMode.TEXT_CODE
        }
      val defaultGrid =
        listOf(
          listOf("Column A", "Column B", "Column C", "Total"),
          listOf("", "", "", ""),
          listOf("", "", "", ""),
          listOf("", "", "", ""),
          listOf("", "", "", ""),
        )
      _state.update {
        it.copy(
          fileName = name,
          filePath = newFile.absolutePath,
          contentUri = null,
          extension = ext,
          mode = mode,
          textContent = starterText,
          sheetGrid = if (mode == StudioMode.XLSX) defaultGrid else emptyList(),
          pdfPageCount = 0,
          undoStack = emptyList(),
          redoStack = emptyList(),
          isLoading = false,
          hasUnsavedChanges = false,
        )
      }
    }
  }

  private fun resolveUniqueNewFile(dir: File, prefix: String, ext: String): File {
    val stamp = System.currentTimeMillis() % 100000
    var candidate = File(dir, "${prefix}_$stamp.$ext")
    var idx = 1
    while (candidate.exists()) {
      candidate = File(dir, "${prefix}_${stamp}_$idx.$ext")
      idx++
    }
    return candidate
  }

  fun updateFileName(newName: String) {
    val sanitized = newName.trim().replace(Regex("[\\\\/:*?\"<>|\\u0000-\\u001F]"), "_")
    if (sanitized.isEmpty() || sanitized == "." || sanitized == "..") return
    val currentExt = _state.value.extension
    val finalName =
      if (!sanitized.contains('.') && currentExt.isNotBlank()) "$sanitized.$currentExt"
      else sanitized
    val current = File(_state.value.filePath)
    val parent = current.parentFile ?: activeDocsDir()
    val updated = File(parent, finalName)
    val updatedExt = finalName.substringAfterLast('.', currentExt).lowercase()
    _state.update {
      it.copy(
        fileName = finalName,
        filePath = updated.absolutePath,
        extension = updatedExt,
        hasUnsavedChanges = true,
      )
    }
  }

  fun onTextChange(newText: String) {
    val current = _state.value.textContent
    if (current == newText) return
    _state.update {
      it.copy(
        textContent = newText,
        undoStack = (it.undoStack + current).takeLast(30),
        redoStack = emptyList(),
        hasUnsavedChanges = true,
      )
    }
  }

  fun undo() {
    val stack = _state.value.undoStack
    if (stack.isEmpty()) return
    val prev = stack.last()
    _state.update {
      it.copy(
        textContent = prev,
        undoStack = stack.dropLast(1),
        redoStack = it.redoStack + it.textContent,
        hasUnsavedChanges = true,
      )
    }
  }

  fun redo() {
    val stack = _state.value.redoStack
    if (stack.isEmpty()) return
    val next = stack.last()
    _state.update {
      it.copy(
        textContent = next,
        redoStack = stack.dropLast(1),
        undoStack = it.undoStack + it.textContent,
        hasUnsavedChanges = true,
      )
    }
  }

  fun updateSheetCell(row: Int, col: Int, value: String) {
    val grid = _state.value.sheetGrid.map { it.toMutableList() }.toMutableList()
    if (row in grid.indices && col in grid[row].indices) {
      grid[row][col] = value
      _state.update { it.copy(sheetGrid = grid.map { r -> r.toList() }, hasUnsavedChanges = true) }
    }
  }

  fun addSheetRow() {
    val cols = _state.value.sheetGrid.firstOrNull()?.size ?: 4
    _state.update {
      it.copy(
        sheetGrid = it.sheetGrid + listOf(List(cols) { "" }),
        hasUnsavedChanges = true,
      )
    }
  }

  fun togglePreviewMode() {
    _state.update { it.copy(showCodePreview = !it.showCodePreview) }
  }

  fun formatTextSnippet() {
    val current = _state.value.textContent
    val formatted =
      current.lines().joinToString("\n") { it.trimEnd() }.trim() + "\n"
    onTextChange(formatted)
    _state.update { it.copy(statusMessage = "Whitespace & line endings formatted") }
  }

  fun saveCurrentFile(onSaved: () -> Unit = {}) {
    viewModelScope.launch {
      val s = _state.value
      val rawFile =
        if (s.filePath.isNotBlank() && !s.filePath.startsWith("content://")) File(s.filePath)
        else File(activeDocsDir(), s.fileName)
      val targetFile =
        if (rawFile.parentFile?.canWrite() == true || !rawFile.exists() && rawFile.parentFile?.mkdirs() == true) rawFile
        else File(activeDocsDir(), s.fileName)

      val ok =
        when (s.mode) {
          StudioMode.DOCX -> OfficeDocEngine.writeDocxText(targetFile, s.textContent)
          StudioMode.XLSX ->
            if (s.extension.equals("csv", ignoreCase = true)) {
              OfficeDocEngine.writeCsvGrid(targetFile, s.sheetGrid)
            } else {
              OfficeDocEngine.writeXlsxGrid(targetFile, s.sheetGrid)
            }
          StudioMode.PDF_VIEW -> true
          StudioMode.TEXT_CODE -> {
            if (s.extension == "pdf") {
              val saved = OfficeDocEngine.exportTextToPdf(s.fileName, s.textContent, targetFile)
              if (saved) {
                pdfPageCache.clear()
                val pageCount = OfficeDocEngine.getPdfPageCount(getApplication(), targetFile.absolutePath, null)
                _state.update {
                  it.copy(
                    fileName = targetFile.name,
                    filePath = targetFile.absolutePath,
                    contentUri = null,
                    pdfPageCount = pageCount,
                    mode = StudioMode.PDF_VIEW,
                  )
                }
              }
              saved
            } else {
              kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching {
                    targetFile.parentFile?.mkdirs()
                    val tmpFile = File(targetFile.parentFile, ".krono_tmp_${System.nanoTime()}_${targetFile.name}")
                    try {
                      tmpFile.writeText(s.textContent)
                      if (!tmpFile.renameTo(targetFile)) {
                        tmpFile.copyTo(targetFile, overwrite = true)
                        tmpFile.delete()
                      }
                      true
                    } catch (t: Throwable) {
                      runCatching { tmpFile.delete() }
                      throw t
                    }
                  }
                  .getOrDefault(false)
              }
            }
          }
        }
      if (ok) {
        val oldPath = originalSavedPath
        if (!oldPath.isNullOrBlank() && oldPath != targetFile.absolutePath) {
          kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
              val oldFile = File(oldPath)
              if (oldFile.exists() && oldFile.isFile) oldFile.delete()
            }
          }
        }
        originalSavedPath = targetFile.absolutePath
      }
      if (ok && s.mode != StudioMode.PDF_VIEW) {
        notifyMediaScanner(targetFile.absolutePath)
        _state.update {
          it.copy(
            fileName = targetFile.name,
            filePath = targetFile.absolutePath,
            contentUri = null,
            extension = targetFile.extension.lowercase().ifBlank { it.extension },
          )
        }
      } else if (ok) {
        notifyMediaScanner(targetFile.absolutePath)
      }
      _state.update {
        it.copy(
          hasUnsavedChanges = if (ok) false else it.hasUnsavedChanges,
          statusMessage = if (ok) "Saved ${targetFile.name} offline" else "Save failed",
        )
      }
      if (ok) onSaved()
    }
  }

  fun exportAsPdf(onExported: (File) -> Unit = {}) {
    viewModelScope.launch {
      val s = _state.value
      val currentFile = File(s.filePath.ifBlank { s.fileName })
      val targetParent =
        currentFile.parentFile?.takeIf { it.exists() && it.canWrite() } ?: activeDocsDir()
      val pdfTarget =
        File(
          targetParent,
          "${currentFile.nameWithoutExtension.ifBlank { "Document" }}_Export.pdf",
        )
      val exportText =
        if (s.mode == StudioMode.XLSX) {
          s.sheetGrid.joinToString("\n") { row -> row.joinToString("  |  ") }
        } else {
          s.textContent
        }
      val ok = OfficeDocEngine.exportTextToPdf(s.fileName, exportText, pdfTarget)
      if (ok) {
        notifyMediaScanner(pdfTarget.absolutePath)
      }
      _state.update {
        it.copy(
          statusMessage =
            if (ok) "Exported PDF: ${pdfTarget.name}" else "PDF export failed",
        )
      }
      if (ok) onExported(pdfTarget)
    }
  }

  fun printDocument(context: Context) {
    val s = _state.value
    val file = File(s.filePath)
    val fallback =
      if (s.mode == StudioMode.XLSX) {
        s.sheetGrid.joinToString("\n") { it.joinToString(" | ") }
      } else {
        s.textContent
      }
    OfficeDocEngine.printFileOffline(
      context = context,
      jobName = s.fileName,
      file = file,
      contentUri = s.contentUri,
      textFallback = fallback,
    )
  }

  fun consumeStatus() {
    _state.update { it.copy(statusMessage = null) }
  }

  override fun onCleared() {
    super.onCleared()
    pdfPageCache.clear()
  }
}
