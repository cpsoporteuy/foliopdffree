package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.LiquidAlign
import com.example.model.LiquidDocumentData
import com.example.model.LiquidFontFamily
import com.example.model.LiquidPreferences
import com.example.model.LiquidTone
import com.example.model.PdfDocumentMeta
import com.example.model.ReadMode
import com.example.model.ReflowBlockType
import com.example.model.ThemeMode
import com.example.model.cleanTitle
import com.example.pdf.PdfEngine
import com.example.ui.theme.LocalFolioPalette
import com.example.ui.theme.PeachPalette
import com.example.ui.theme.SepiaReaderCanvas
import com.example.ui.theme.SepiaReaderInk
import com.example.ui.theme.SoftDarkReaderCanvas
import com.example.ui.theme.SoftDarkReaderInk
import kotlinx.coroutines.launch

@Composable
fun ReaderScreen(
    doc: PdfDocumentMeta,
    pdfEngine: PdfEngine,
    themeMode: ThemeMode,
    readMode: ReadMode,
    preferences: LiquidPreferences,
    onModeChange: (ReadMode) -> Unit,
    onPreferencesChange: (LiquidPreferences) -> Unit,
    onOpenOptions: () -> Unit,
    onTogglePin: (String) -> Unit,
    onProgressChange: (Int, ReadMode) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val palette = LocalFolioPalette.current
    val scope = rememberCoroutineScope()
    val uri = remember(doc.uriString) { Uri.parse(doc.uriString) }
    var liquidData by remember(doc.id) { mutableStateOf<LiquidDocumentData?>(null) }
    var loading by remember(doc.id) { mutableStateOf(true) }
    var currentPage by remember(doc.id) { mutableIntStateOf(doc.lastPage.coerceIn(1, doc.pageCount.coerceAtLeast(1))) }
    var zoom by remember(doc.id) { mutableFloatStateOf(1f) }
    var showOutline by remember { mutableStateOf(false) }

    val liquidListState = rememberLazyListState()
    val originalListState = rememberLazyListState(
        initialFirstVisibleItemIndex = (doc.lastPage - 1).coerceIn(0, (doc.pageCount - 1).coerceAtLeast(0))
    )

    LaunchedEffect(doc.id) {
        loading = true
        liquidData = runCatching { pdfEngine.extractLiquidDocument(uri) }.getOrNull()
        loading = false
    }

    val liquidVisiblePage by remember(liquidData) {
        derivedStateOf {
            val blocks = liquidData?.blocks.orEmpty()
            val idx = liquidListState.firstVisibleItemIndex
            blocks.getOrNull(idx)?.page ?: currentPage
        }
    }

    val originalVisiblePage by remember(doc.pageCount) {
        derivedStateOf {
            (originalListState.firstVisibleItemIndex + 1).coerceIn(1, doc.pageCount.coerceAtLeast(1))
        }
    }

    LaunchedEffect(readMode, liquidVisiblePage, originalVisiblePage) {
        val next = if (readMode == ReadMode.LIQUID) liquidVisiblePage else originalVisiblePage
        if (next != currentPage) {
            currentPage = next
        }
    }

    LaunchedEffect(currentPage, readMode) {
        onProgressChange(currentPage, readMode)
    }

    val effectivePeach = preferences.tone == LiquidTone.PEACH ||
        (preferences.tone == LiquidTone.THEME && themeMode == ThemeMode.PEACH)
    val readerBg = when {
        effectivePeach -> PeachPalette.canvas
        preferences.tone == LiquidTone.SEPIA -> SepiaReaderCanvas
        preferences.tone == LiquidTone.SOFT_DARK -> SoftDarkReaderCanvas
        else -> palette.canvas
    }
    val readerInk = when {
        effectivePeach -> PeachPalette.ink
        preferences.tone == LiquidTone.SEPIA -> SepiaReaderInk
        preferences.tone == LiquidTone.SOFT_DARK -> SoftDarkReaderInk
        else -> palette.ink
    }
    val invertColorFilter = remember {
        ColorFilter.colorMatrix(
            ColorMatrix(
                floatArrayOf(
                    -0.92f, 0f, 0f, 0f, 240f,
                    0f, -0.92f, 0f, 0f, 240f,
                    0f, 0f, -0.92f, 0f, 240f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )
    }

    Scaffold(
        containerColor = readerBg,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.surface)
                    .statusBarsPadding()
                    .height(56.dp)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("reader_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = stringResource(R.string.action_back),
                        tint = palette.ink
                    )
                }
                Text(
                    text = cleanTitle(doc.name),
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.ink,
                    fontSize = 15.sp
                )
                IconButton(
                    onClick = { onTogglePin(doc.id) },
                    modifier = Modifier.testTag("reader_pin_button")
                ) {
                    Icon(
                        imageVector = if (doc.pinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                        contentDescription = stringResource(
                            if (doc.pinned) R.string.action_unpin else R.string.action_pin
                        ),
                        tint = if (doc.pinned) palette.accent else palette.inkMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = { showOutline = true },
                    modifier = Modifier.testTag("reader_outline_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.FormatListBulleted,
                        contentDescription = stringResource(R.string.action_outline),
                        tint = palette.inkMuted
                    )
                }
                IconButton(
                    onClick = onOpenOptions,
                    modifier = Modifier.testTag("reader_options_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.MoreVert,
                        contentDescription = stringResource(R.string.action_options),
                        tint = palette.inkMuted
                    )
                }
            }
        },
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.surface)
                    .navigationBarsPadding()
            ) {
                LinearProgressIndicator(
                    progress = { (currentPage.toFloat() / doc.pageCount.coerceAtLeast(1)).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp),
                    color = palette.accent,
                    trackColor = palette.hairline
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 58.dp)
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.surfaceSubtle)
                            .padding(3.dp)
                    ) {
                        listOf(
                            ReadMode.LIQUID to stringResource(R.string.mode_liquid),
                            ReadMode.ORIGINAL to stringResource(R.string.mode_original)
                        ).forEach { (mode, label) ->
                            val selected = mode == readMode
                            Box(
                                modifier = Modifier
                                    .heightIn(min = 42.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(if (selected) palette.surface else Color.Transparent)
                                    .clickable { onModeChange(mode) }
                                    .padding(horizontal = 14.dp, vertical = 8.dp)
                                    .testTag(if (mode == ReadMode.LIQUID) "mode_liquid_button" else "mode_original_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (selected) palette.accent else palette.inkMuted
                                )
                            }
                        }
                    }

                    if (readMode == ReadMode.LIQUID) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    onPreferencesChange(
                                        preferences.copy(fontScale = (preferences.fontScale - 0.1f).coerceAtLeast(0.9f))
                                    )
                                },
                                modifier = Modifier.testTag("font_decrease_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Remove,
                                    contentDescription = stringResource(R.string.action_zoom_out_text),
                                    tint = palette.ink
                                )
                            }
                            Text(
                                text = "${(preferences.fontScale * 100).toInt()} %",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.ink
                            )
                            IconButton(
                                onClick = {
                                    onPreferencesChange(
                                        preferences.copy(fontScale = (preferences.fontScale + 0.1f).coerceAtMost(2.4f))
                                    )
                                },
                                modifier = Modifier.testTag("font_increase_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Add,
                                    contentDescription = stringResource(R.string.action_zoom_in_text),
                                    tint = palette.ink
                                )
                            }
                        }
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { zoom = (zoom - 0.25f).coerceAtLeast(0.75f) },
                                modifier = Modifier.testTag("zoom_out_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Remove,
                                    contentDescription = stringResource(R.string.action_zoom_out),
                                    tint = palette.ink
                                )
                            }
                            Text(
                                text = "${(zoom * 100).toInt()} %",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.ink
                            )
                            IconButton(
                                onClick = { zoom = (zoom + 0.25f).coerceAtMost(2.5f) },
                                modifier = Modifier.testTag("zoom_in_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Add,
                                    contentDescription = stringResource(R.string.action_zoom_in),
                                    tint = palette.ink
                                )
                            }
                        }
                    }
                }
            }
        }
    ) { padding ->
        if (readMode == ReadMode.LIQUID) {
            if (loading) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = palette.accent)
                }
            } else {
                val data = liquidData
                if (data == null || !data.hasExtractableText) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding)
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.widthIn(max = 360.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.scanned_pdf_title),
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 16.sp,
                                color = readerInk,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = stringResource(R.string.scanned_pdf_subtitle),
                                fontSize = 13.sp,
                                color = readerInk.copy(alpha = 0.7f),
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(16.dp))
                            Button(
                                onClick = { onModeChange(ReadMode.ORIGINAL) },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = palette.accent,
                                    contentColor = palette.canvas
                                ),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("switch_to_original_button")
                            ) {
                                Text(stringResource(R.string.view_original_button))
                            }
                        }
                    }
                } else {
                    val fontFam = if (preferences.fontFamily == LiquidFontFamily.SERIF) {
                        FontFamily.Serif
                    } else {
                        FontFamily.SansSerif
                    }
                    val align = if (preferences.align == LiquidAlign.JUSTIFY) {
                        TextAlign.Justify
                    } else {
                        TextAlign.Start
                    }
                    val baseSp = 16f * preferences.fontScale

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        LazyColumn(
                            state = liquidListState,
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 720.dp)
                                .pointerInput(preferences.fontScale) {
                                    detectTransformGestures { _, _, gestureZoom, _ ->
                                        if (gestureZoom != 1f) {
                                            val next = (preferences.fontScale * gestureZoom).coerceIn(0.9f, 2.4f)
                                            onPreferencesChange(preferences.copy(fontScale = next))
                                        }
                                    }
                                },
                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp)
                        ) {
                            items(data.blocks, key = { it.id }) { block ->
                                when (block.type) {
                                    ReflowBlockType.PAGE_BREAK -> {
                                        HorizontalDivider(
                                            modifier = Modifier.padding(vertical = 18.dp),
                                            color = readerInk.copy(alpha = 0.14f)
                                        )
                                        Text(
                                            text = block.text,
                                            fontSize = 11.sp,
                                            color = readerInk.copy(alpha = 0.6f),
                                            modifier = Modifier.padding(bottom = 8.dp)
                                        )
                                    }
                                    ReflowBlockType.H1, ReflowBlockType.H2 -> {
                                        Text(
                                            text = block.text,
                                            fontFamily = fontFam,
                                            fontSize = (baseSp * 1.24f).coerceAtMost(36f).sp,
                                            fontWeight = FontWeight.Bold,
                                            color = readerInk,
                                            lineHeight = (baseSp * 1.24f * 1.28f).coerceAtMost(46f).sp,
                                            modifier = Modifier.padding(top = 14.dp, bottom = 6.dp)
                                        )
                                    }
                                    ReflowBlockType.LI -> {
                                        Row(
                                            modifier = Modifier.padding(bottom = (preferences.paragraphSpacing * 8).dp)
                                        ) {
                                            Text(
                                                text = "${block.listMarker ?: "•"}  ",
                                                fontFamily = fontFam,
                                                fontSize = baseSp.sp,
                                                color = readerInk.copy(alpha = 0.7f)
                                            )
                                            Text(
                                                text = block.text,
                                                fontFamily = fontFam,
                                                fontSize = baseSp.sp,
                                                lineHeight = (baseSp * preferences.lineHeight).sp,
                                                textAlign = align,
                                                color = readerInk
                                            )
                                        }
                                    }
                                    ReflowBlockType.P -> {
                                        Text(
                                            text = block.text,
                                            fontFamily = fontFam,
                                            fontSize = baseSp.sp,
                                            lineHeight = (baseSp * preferences.lineHeight).sp,
                                            textAlign = align,
                                            color = readerInk,
                                            modifier = Modifier.padding(bottom = (preferences.paragraphSpacing * 14).dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .background(readerBg),
                contentAlignment = Alignment.TopCenter
            ) {
                LazyColumn(
                    state = originalListState,
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 900.dp),
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items((0 until doc.pageCount.coerceAtLeast(1)).toList(), key = { it }) { pageIdx ->
                        var bitmap by remember(doc.id, pageIdx, zoom) { mutableStateOf<Bitmap?>(null) }
                        var failed by remember(doc.id, pageIdx, zoom) { mutableStateOf(false) }

                        LaunchedEffect(doc.id, pageIdx, zoom) {
                            failed = false
                            val rendered = runCatching {
                                pdfEngine.renderPageBitmap(uri, pageIdx, (1080 * zoom).toInt())
                            }.getOrNull()
                            bitmap = rendered
                            failed = rendered == null
                        }

                        val currentBmp = bitmap
                        when {
                            currentBmp != null -> {
                                Image(
                                    bitmap = currentBmp.asImageBitmap(),
                                    contentDescription = "Página ${pageIdx + 1}",
                                    contentScale = ContentScale.FillWidth,
                                    colorFilter = if (themeMode == ThemeMode.DARK && preferences.invertOriginalInDark) {
                                        invertColorFilter
                                    } else {
                                        null
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                )
                            }
                            failed -> {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(220.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(palette.surface),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = stringResource(R.string.render_error_message),
                                        fontSize = 13.sp,
                                        color = palette.inkMuted
                                    )
                                }
                            }
                            else -> {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(420.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(palette.surface),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(color = palette.accent)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showOutline) {
        AlertDialog(
            onDismissRequest = { showOutline = false },
            containerColor = palette.surface,
            title = {
                Text(
                    text = stringResource(R.string.outline_title),
                    color = palette.ink
                )
            },
            text = {
                val itemsList = liquidData?.outline.orEmpty()
                if (itemsList.isEmpty()) {
                    Text(
                        text = "Página actual: $currentPage de ${doc.pageCount}",
                        color = palette.inkMuted
                    )
                } else {
                    LazyColumn(Modifier.heightIn(max = 320.dp)) {
                        items(itemsList, key = { it.id }) { item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clickable {
                                        currentPage = item.page
                                        showOutline = false
                                        scope.launch {
                                            if (readMode == ReadMode.LIQUID) {
                                                liquidListState.animateScrollToItem(item.blockIndex)
                                            } else {
                                                originalListState.animateScrollToItem(
                                                    (item.page - 1).coerceIn(0, (doc.pageCount - 1).coerceAtLeast(0))
                                                )
                                            }
                                        }
                                    }
                                    .padding(vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = item.text,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = palette.ink
                                )
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    text = "${item.page}",
                                    color = palette.accent,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { showOutline = false },
                    modifier = Modifier.testTag("close_outline_button")
                ) {
                    Text(
                        text = stringResource(R.string.action_close),
                        color = palette.accent
                    )
                }
            }
        )
    }
}
