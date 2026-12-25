package com.example.domain

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Xml
import androidx.core.content.FileProvider
import com.example.data.model.Setlist
import com.example.data.model.Song
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipInputStream
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

object DocumentHelpers {

    fun getFileName(context: Context, uri: Uri): String {
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && cursor.moveToFirst()) {
                return cursor.getString(idx) ?: "Imported"
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "Imported"
    }

    suspend fun readTextFromUri(context: Context, uri: Uri): Pair<String, String> = withContext(Dispatchers.IO) {
        val fileName = getFileName(context, uri)
        val mime = context.contentResolver.getType(uri).orEmpty()
        val isDocx = fileName.endsWith(".docx", ignoreCase = true) ||
            mime.contains("wordprocessingml", ignoreCase = true)

        val content = if (isDocx) {
            extractDocxText(context, uri)
        } else {
            context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: ""
        }
        fileName to content
    }

    private fun extractDocxText(context: Context, uri: Uri): String {
        val sb = StringBuilder()
        context.contentResolver.openInputStream(uri)?.use { raw ->
            ZipInputStream(raw).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    if (entry.name == "word/document.xml") {
                        val parser = Xml.newPullParser()
                        parser.setInput(zip, "UTF-8")
                        var event = parser.eventType
                        while (event != XmlPullParser.END_DOCUMENT) {
                            when (event) {
                                XmlPullParser.START_TAG -> {
                                    when (parser.name) {
                                        "t", "w:t" -> {
                                            sb.append(parser.nextText())
                                        }
                                        "br", "w:br" -> sb.append('\n')
                                        "tab", "w:tab" -> sb.append('\t')
                                    }
                                }
                                XmlPullParser.END_TAG -> {
                                    if (parser.name == "p" || parser.name == "w:p") {
                                        sb.append('\n')
                                    }
                                }
                            }
                            event = parser.next()
                        }
                        break
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }
        }
        return sb.toString().trim()
    }

    suspend fun recognizeTextFromImage(
        context: Context,
        uri: Uri,
        onProgress: (Float, String) -> Unit
    ): String = withContext(Dispatchers.IO) {
        onProgress(0.2f, "Initializing")
        val image = InputImage.fromFilePath(context, uri)
        onProgress(0.55f, "Recognizing text")
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        try {
            val result = suspendCancellableCoroutine<String> { cont ->
                recognizer.process(image)
                    .addOnSuccessListener { visionText ->
                        cont.resume(visionText.text)
                    }
                    .addOnFailureListener { e ->
                        cont.resumeWithException(e)
                    }
            }
            onProgress(1f, "Finalizing")
            result
        } finally {
            recognizer.close()
        }
    }

    fun shareTextFile(context: Context, fileName: String, content: String, mimeType: String = "text/plain") {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeName = sanitizeFileName(fileName)
        val file = File(dir, safeName)
        file.writeText(content)
        shareFile(context, file, mimeType, "Share $safeName")
    }

    fun shareSetlistPdf(context: Context, setlist: Setlist, songs: List<Song>, includeLyrics: Boolean) {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val suffix = if (includeLyrics) "_Lyrics.pdf" else ".pdf"
        val safeName = sanitizeFileName("${setlist.name}$suffix")
        val file = File(dir, safeName)

        val pdf = PdfDocument()
        val pageWidth = 595 // A4 points
        val pageHeight = 842
        val margin = 40f
        var pageNum = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var canvas = page.canvas
        var y = 60f

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 22f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val songTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 15f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.DKGRAY
            textSize = 11f
            typeface = Typeface.DEFAULT
        }

        fun nextPage() {
            pdf.finishPage(page)
            pageNum++
            page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
            canvas = page.canvas
            y = 54f
        }

        canvas.drawText(setlist.name, margin, y, titlePaint)
        y += 32f

        val maxWidth = pageWidth - (margin * 2)
        songs.forEachIndexed { index, song ->
            if (y > pageHeight - 60f) nextPage()
            val header = "${index + 1}. ${song.title}"
            if (includeLyrics) {
                canvas.drawText(header, margin, y, songTitlePaint)
                y += 20f
                val lyricsText = song.lyrics.ifBlank { "(No lyrics)" }
                for (rawLine in lyricsText.split("\n")) {
                    val wrapped = wrapText(rawLine, bodyPaint, maxWidth)
                    for (wl in wrapped) {
                        if (y > pageHeight - 48f) nextPage()
                        canvas.drawText(wl, margin, y, bodyPaint)
                        y += 15f
                    }
                }
                y += 20f
            } else {
                canvas.drawText(header, margin, y, bodyPaint.apply { textSize = 13f; color = Color.BLACK })
                y += 22f
            }
        }

        pdf.finishPage(page)
        FileOutputStream(file).use { pdf.writeTo(it) }
        pdf.close()

        shareFile(context, file, "application/pdf", "Share $safeName")
    }

    private fun wrapText(text: String, paint: Paint, maxWidth: Float): List<String> {
        if (text.isEmpty()) return listOf("")
        val words = text.split(" ")
        val lines = mutableListOf<String>()
        var current = ""
        for (word in words) {
            val candidate = if (current.isEmpty()) word else "$current $word"
            if (paint.measureText(candidate) <= maxWidth) {
                current = candidate
            } else {
                if (current.isNotEmpty()) lines.add(current)
                current = word
            }
        }
        if (current.isNotEmpty()) lines.add(current)
        return lines
    }

    private fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    private fun sanitizeFileName(name: String): String =
        name.replace(Regex("""[\\/:*?"<>|]"""), "_").take(120)
}
