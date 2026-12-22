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
        val clampedWidth = targetWidthPx.coerceIn(320, 2600)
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
        val paragraphBreakRegex = Regex("\\r?\\n\\s*\\r?\\n")
        val hyphenBreakRegex = Regex("-\\s*\\r?\\n\\s*")
        val whitespaceRegex = Regex("\\s+")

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
                    val raw = stripper.getText(doc).orEmpty()
                    totalChars += raw.count { !it.isWhitespace() }

                    for (para in raw.split(paragraphBreakRegex)) {
                        val cleaned = para
                            .replace(hyphenBreakRegex, "")
                            .replace(whitespaceRegex, " ")
                            .trim()
                        if (cleaned.isEmpty()) continue

                        val match = listRegex.find(cleaned)
                        when {
                            match != null -> {
                                val markerRaw = match.groupValues[1]
                                blocks += ReflowBlock(
                                    id = "li-${++counter}",
                                    type = ReflowBlockType.LI,
                                    text = match.groupValues[2],
                                    page = pageNum,
                                    listMarker = if (markerRaw.first().isDigit()) markerRaw else "•"
                                )
                            }
                            cleaned.length <= 72 && !cleaned.endsWith('.') && cleaned.any { it.isLetter() } -> {
                                val id = "h-${++counter}"
                                val blockIdx = blocks.size
                                blocks += ReflowBlock(
                                    id = id,
                                    type = ReflowBlockType.H2,
                                    text = cleaned,
                                    page = pageNum
                                )
                                outline += DocumentOutlineItem(
                                    id = id,
                                    text = cleaned,
                                    page = pageNum,
                                    blockIndex = blockIdx
                                )
                            }
                            else -> {
                                blocks += ReflowBlock(
                                    id = "b-${++counter}",
                                    type = ReflowBlockType.P,
                                    text = cleaned,
                                    page = pageNum
                                )
                            }
                        }
                    }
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
