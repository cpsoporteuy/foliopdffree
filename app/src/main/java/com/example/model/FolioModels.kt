package com.example.model

import java.util.Locale

enum class ThemeMode { DARK, LIGHT, PEACH }
enum class ReadMode { LIQUID, ORIGINAL }
enum class LiquidFontFamily { SANS, SERIF }
enum class LiquidTone { THEME, PEACH, SEPIA, SOFT_DARK }
enum class LiquidAlign { LEFT, JUSTIFY }
enum class ReflowBlockType { H1, H2, P, LI, PAGE_BREAK }

data class PdfDocumentMeta(
    val id: String,
    val uriString: String,
    val name: String,
    val sizeBytes: Long,
    val pageCount: Int,
    val downloadedAt: Long,
    val lastOpenedAt: Long,
    val pinned: Boolean = false,
    val lastPage: Int = 1,
    val lastMode: ReadMode = ReadMode.LIQUID,
    val folderName: String? = null,
    val processed: Boolean = false,
    val sortOrder: Int = 0
)

data class LiquidPreferences(
    val defaultMode: ReadMode = ReadMode.LIQUID,
    val fontScale: Float = 1.15f,
    val lineHeight: Float = 1.65f,
    val paragraphSpacing: Float = 1.05f,
    val fontFamily: LiquidFontFamily = LiquidFontFamily.SANS,
    val align: LiquidAlign = LiquidAlign.LEFT,
    val tone: LiquidTone = LiquidTone.THEME,
    val invertOriginalInDark: Boolean = true
)

data class ReflowBlock(
    val id: String,
    val type: ReflowBlockType,
    val text: String,
    val page: Int,
    val listMarker: String? = null
)

data class DocumentOutlineItem(
    val id: String,
    val text: String,
    val page: Int,
    val blockIndex: Int
)

data class LiquidDocumentData(
    val blocks: List<ReflowBlock>,
    val outline: List<DocumentOutlineItem>,
    val hasExtractableText: Boolean
)

fun cleanTitle(name: String): String =
    name.removeSuffix(".pdf")
        .removeSuffix(".PDF")
        .replace('_', ' ')
        .trim()
        .ifEmpty { name }

fun formatBytes(bytes: Long): String = when {
    bytes <= 0L -> "0 KB"
    bytes < 1024L * 1024L -> "${(bytes / 1024.0).coerceAtLeast(1.0).toInt()} KB"
    else -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
}
