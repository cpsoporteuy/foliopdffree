package com.example.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.util.LruCache
import com.example.model.DocumentOutlineItem
import com.example.model.LiquidDocumentData
import com.example.model.ReflowBlock
import com.example.model.ReflowBlockType
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class PdfEngine(private val context: Context) {
    private val renderMutex = Mutex()
    private val maxCacheBytes = ((Runtime.getRuntime().maxMemory() / 1024L) / 8L).toInt().coerceIn(8192, 48 * 1024)
    private val bitmapCache = object : LruCache<String, Bitmap>(maxCacheBytes) {
        override fun sizeOf(key: String, value: Bitmap): Int = (value.byteCount / 1024).coerceAtLeast(1)
    }

    init {
        runCatching { PDFBoxResourceLoader.init(context.applicationContext) }
    }

    suspend fun getPageCount(uri: Uri): Int = withContext(Dispatchers.IO) {
        renderMutex.withLock {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                PdfRenderer(pfd).use { it.pageCount }
            } ?: 0
        }
    }

    suspend fun renderPageBitmap(
        uri: Uri,
        pageIndex: Int,
        targetWidthPx: Int
    ): Bitmap? = withContext(Dispatchers.IO) {
        val clampedWidth = targetWidthPx.coerceIn(320, 3200)
        val cacheKey = "${uri}#${pageIndex}@${clampedWidth}"
        bitmapCache.get(cacheKey)?.let { cached ->
            if (!cached.isRecycled) return@withContext cached
        }

        renderMutex.withLock {
            bitmapCache.get(cacheKey)?.let { cached ->
                if (!cached.isRecycled) return@withLock cached
            }
            context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    if (pageIndex !in 0 until renderer.pageCount) return@withLock null
                    renderer.openPage(pageIndex).use { page ->
                        val scale = clampedWidth.toFloat() / page.width.toFloat().coerceAtLeast(1f)
                        val w = (page.width * scale).toInt().coerceAtLeast(1)
                        val h = (page.height * scale).toInt().coerceAtLeast(1)
                        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
                            eraseColor(AndroidColor.WHITE)
                            page.render(this, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        }
                        bitmapCache.put(cacheKey, bmp)
                        bmp
                    }
                }
            }
        }
    }

    suspend fun extractLiquidDocument(
        uri: Uri,
        maxPages: Int = 80
    ): LiquidDocumentData = withContext(Dispatchers.IO) {
        val blocks = mutableListOf<ReflowBlock>()
        val outline = mutableListOf<DocumentOutlineItem>()
        var totalChars = 0
        var counter = 0

        val listRegex = Regex("^([•▪◦‣\\-–—*]|\\d{1,2}[.)])\\s+(.*)$")
        val numberedHeadingRegex = Regex("^(\\d+(?:\\.\\d+){0,3})\\.?\\s+[A-ZÁÉÍÓÚÑ].*")
        val majorHeadingKeywordRegex = Regex(
            "^(CAP[IÍ]TULO|TEMA|SECCI[ÓO]N|UNIDAD|PARTE|ANEXO|[IÍ]NDICE|RESUMEN|INTRODUCCI[ÓO]N|CONCLUSI[ÓO]N|CHAPTER|SECTION|PART|APPENDIX)\\b.*",
            RegexOption.IGNORE_CASE
        )
        val whitespaceRegex = Regex("\\s+")
        val pageNumberOnlyRegex = Regex("^\\d{1,4}$")

        context.contentResolver.openInputStream(uri)?.use { stream ->
            PDDocument.load(stream).use { doc ->
                val count = minOf(doc.numberOfPages, maxPages)
                val stripper = PDFTextStripper()
                for (pageNum in 1..count) {
                    if (pageNum > 1) {
                        blocks += ReflowBlock(
                            id = "pb-$pageNum",
                            type = ReflowBlockType.PAGE_BREAK,
                            text = "Página $pageNum",
                            page = pageNum
                        )
                    }
                    stripper.startPage = pageNum
                    stripper.endPage = pageNum
                    val raw = stripper.getText(doc).orEmpty().replace("\r\n", "\n")
                    totalChars += raw.count { !it.isWhitespace() }

                    val lines = raw.split('\n')
                    val paragraphBuffer = StringBuilder()

                    fun flushParagraph() {
                        val text = paragraphBuffer.toString().replace(whitespaceRegex, " ").trim()
                        paragraphBuffer.clear()
                        if (text.isEmpty()) return
                        val match = listRegex.find(text)
                        if (match != null) {
                            val markerRaw = match.groupValues[1]
                            blocks += ReflowBlock(
                                id = "li-${++counter}",
                                type = ReflowBlockType.LI,
                                text = match.groupValues[2],
                                page = pageNum,
                                listMarker = if (markerRaw.first().isDigit()) markerRaw else "•"
                            )
                        } else {
                            blocks += ReflowBlock(
                                id = "b-${++counter}",
                                type = ReflowBlockType.P,
                                text = text,
                                page = pageNum
                            )
                        }
                    }

                    for (i in lines.indices) {
                        val line = lines[i].replace(whitespaceRegex, " ").trim()
                        if (line.isEmpty()) {
                            flushParagraph()
                            continue
                        }
                        if (pageNumberOnlyRegex.matches(line)) {
                            continue
                        }

                        val prevBlank = i == 0 || lines[i - 1].isBlank()
                        val nextBlank = i == lines.lastIndex || lines[i + 1].isBlank()
                        val nextLine = lines.getOrNull(i + 1)?.replace(whitespaceRegex, " ")?.trim().orEmpty()

                        val listMatch = listRegex.find(line)
                        if (listMatch != null && !numberedHeadingRegex.matches(line)) {
                            flushParagraph()
                            val markerRaw = listMatch.groupValues[1]
                            blocks += ReflowBlock(
                                id = "li-${++counter}",
                                type = ReflowBlockType.LI,
                                text = listMatch.groupValues[2],
                                page = pageNum,
                                listMarker = if (markerRaw.first().isDigit()) markerRaw else "•"
                            )
                            continue
                        }

                        val letters = line.filter { it.isLetter() }
                        val isAllCaps = letters.length >= 3 && letters.all { it.isUpperCase() }
                        val endsSentencePunctuation = line.endsWith('.') || line.endsWith(',') || line.endsWith(';')
                        val looksMajorKeyword = majorHeadingKeywordRegex.matches(line)
                        val looksNumberedHeading = numberedHeadingRegex.matches(line) && line.length <= 76 && !line.endsWith('.')
                        val startsWithUpper = line.firstOrNull()?.isUpperCase() == true
                        val nextStartsNewThought = nextBlank || nextLine.firstOrNull()?.isUpperCase() == true

                        val isH1 = line.length in 3..76 &&
                            !line.endsWith(',') &&
                            !line.endsWith(';') &&
                            (looksMajorKeyword || (isAllCaps && !line.endsWith('.')) || (pageNum == 1 && counter == 0 && line.length <= 64 && !endsSentencePunctuation))

                        val isH2 = !isH1 &&
                            line.length in 3..72 &&
                            letters.isNotEmpty() &&
                            !endsSentencePunctuation &&
                            (looksNumberedHeading || (startsWithUpper && (prevBlank || nextBlank || (line.length <= 50 && nextStartsNewThought))))

                        if (isH1 || isH2) {
                            flushParagraph()
                            val blockType = if (isH1) ReflowBlockType.H1 else ReflowBlockType.H2
                            val id = "h-${++counter}"
                            val blockIdx = blocks.size
                            blocks += ReflowBlock(
                                id = id,
                                type = blockType,
                                text = line,
                                page = pageNum
                            )
                            outline += DocumentOutlineItem(
                                id = id,
                                text = line,
                                page = pageNum,
                                blockIndex = blockIdx
                            )
                            continue
                        }

                        if (paragraphBuffer.isEmpty()) {
                            paragraphBuffer.append(line)
                        } else if (paragraphBuffer.endsWith("-")) {
                            paragraphBuffer.deleteCharAt(paragraphBuffer.length - 1)
                            paragraphBuffer.append(line)
                        } else {
                            paragraphBuffer.append(' ').append(line)
                        }

                        if (line.endsWith('.') && nextLine.isNotEmpty() && nextLine.first().isUpperCase() && line.length < 58) {
                            flushParagraph()
                        }
                    }
                    flushParagraph()
                }
            }
        }
        LiquidDocumentData(
            blocks = blocks,
            outline = outline,
            hasExtractableText = totalChars >= 12
        )
    }

    fun clearCache() {
        bitmapCache.evictAll()
    }
}
