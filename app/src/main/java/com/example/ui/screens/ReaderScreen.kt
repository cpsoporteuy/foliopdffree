package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun ReaderScreen(
    doc: PdfDocumentMeta,
    pdfEngine: PdfEngine,
    themeMode: ThemeMode,
    readMode: ReadMode,
    preferences: LiquidPreferences,
    isSavedInList: Boolean,
    onSaveToList: () -> Unit,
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
    val screenDensity = LocalDensity.current
    val uri = remember(doc.uriString) { Uri.parse(doc.uriString) }
    val openProgress = remember(doc.id) { Animatable(0f) }
    val saveProgress = remember(doc.id) { Animatable(0f) }
    var isSavingOut by remember(doc.id) { mutableStateOf(false) }
    var liquidData by remember(doc.id) { mutableStateOf<LiquidDocumentData?>(null) }
    var loading by remember(doc.id) { mutableStateOf(true) }
    var currentPage by remember(doc.id) {
        mutableIntStateOf(doc.lastPage.coerceIn(1, doc.pageCount.coerceAtLeast(1)))
    }
    var zoom by remember(doc.id) { mutableFloatStateOf(1f) }
    var showOutline by remember { mutableStateOf(false) }
    var showFluidFallbackNotice by remember(doc.id) { mutableStateOf(false) }

    val triggerSaveAndShrink: () -> Unit = {
        if (!isSavingOut && !isSavedInList) {
            isSavingOut = true
            scope.launch {
                saveProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing)
                )
                onSaveToList()
            }
        }
    }

    val liquidListState = rememberLazyListState()
    val originalListState = rememberLazyListState(
        initialFirstVisibleItemIndex = (doc.lastPage - 1).coerceIn(0, (doc.pageCount - 1).coerceAtLeast(0))
    )

    LaunchedEffect(doc.id) {
        openProgress.snapTo(0f)
        launch {
            openProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing)
            )
        }
        loading = true
        liquidData = runCatching { pdfEngine.extractLiquidDocument(uri) }.getOrNull()
        loading = false
    }

    LaunchedEffect(doc.id, loading, liquidData, readMode) {
        val data = liquidData
        if (!loading && readMode == ReadMode.LIQUID && (data == null || !data.hasExtractableText)) {
            onModeChange(ReadMode.ORIGINAL)
            showFluidFallbackNotice = true
        }
    }

    LaunchedEffect(showFluidFallbackNotice) {
        if (showFluidFallbackNotice) {
            delay(3600)
            showFluidFallbackNotice = false
        }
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

    val animatedProgress by animateFloatAsState(
        targetValue = (currentPage.toFloat() / doc.pageCount.coerceAtLeast(1)).coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "page_progress"
    )

    val effectivePeach = preferences.tone == LiquidTone.PEACH ||
        (preferences.tone == LiquidTone.THEME && themeMode == ThemeMode.PEACH)
    val readerBg by animateColorAsState(
        targetValue = when {
            effectivePeach -> PeachPalette.canvas
            preferences.tone == LiquidTone.SEPIA -> SepiaReaderCanvas
            preferences.tone == LiquidTone.SOFT_DARK -> SoftDarkReaderCanvas
            else -> palette.canvas
        },
        animationSpec = tween(220),
        label = "reader_bg"
    )
    val readerInk by animateColorAsState(
        targetValue = when {
            effectivePeach -> PeachPalette.ink
            preferences.tone == LiquidTone.SEPIA -> SepiaReaderInk
            preferences.tone == LiquidTone.SOFT_DARK -> SoftDarkReaderInk
            else -> palette.ink
        },
        animationSpec = tween(220),
        label = "reader_ink"
    )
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

    val currentFontScale by rememberUpdatedState(preferences.fontScale)
    val currentOriginalZoom by rememberUpdatedState(zoom)

    val openFraction = openProgress.value
    val saveFraction = saveProgress.value
    Scaffold(
        containerColor = readerBg,
        modifier = Modifier.graphicsLayer {
            if (saveFraction > 0.001f) {
                val s = (1f - 0.72f * saveFraction).coerceAtLeast(0.28f)
                scaleX = s
                scaleY = s
                rotationZ = saveFraction * 5f
                translationY = -saveFraction * 140f
                alpha = (1f - saveFraction * 0.9f).coerceIn(0f, 1f)
                transformOrigin = TransformOrigin(0.5f, 0.35f)
            } else if (openFraction < 0.999f) {
                rotationY = (1f - openFraction) * -62f
                rotationZ = (1f - openFraction) * -6f
                val s = 0.82f + 0.18f * openFraction
                scaleX = s
                scaleY = s
                alpha = (openFraction * 1.25f).coerceIn(0f, 1f)
                cameraDistance = 16f * screenDensity.density
                transformOrigin = TransformOrigin(0.18f, 0.5f)
            }
        },
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.surface)
                    .statusBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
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
                    if (isSavedInList) {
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
                    } else {
                        Box(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clickable(enabled = !isSavingOut, onClick = triggerSaveAndShrink)
                                .padding(horizontal = 4.dp)
                                .testTag("reader_save_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(99.dp))
                                    .background(palette.accent.copy(alpha = 0.14f))
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.BookmarkAdd,
                                    contentDescription = stringResource(R.string.save_to_list_action),
                                    tint = palette.accent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = stringResource(R.string.save_to_list_short),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.accent
                                )
                            }
                        }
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

                AnimatedVisibility(visible = !isSavedInList) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(palette.surfaceSubtle)
                            .clickable(enabled = !isSavingOut, onClick = triggerSaveAndShrink)
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                            .testTag("temp_doc_save_banner"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.temp_doc_label),
                            fontSize = 12.sp,
                            color = palette.inkMuted
                        )
                        Text(
                            text = stringResource(R.string.save_to_list_action),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.accent
                        )
                    }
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
                    progress = { animatedProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.5.dp),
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
                            val pillBg by animateColorAsState(
                                targetValue = if (selected) palette.surface else Color.Transparent,
                                animationSpec = tween(180),
                                label = "mode_pill_bg"
                            )
                            val pillColor by animateColorAsState(
                                targetValue = if (selected) palette.accent else palette.inkMuted,
                                animationSpec = tween(180),
                                label = "mode_pill_fg"
                            )
                            Box(
                                modifier = Modifier
                                    .heightIn(min = 42.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(pillBg)
                                    .clickable {
                                        if (mode == ReadMode.LIQUID && !loading && liquidData?.hasExtractableText != true) {
                                            showFluidFallbackNotice = true
                                        } else {
                                            onModeChange(mode)
                                        }
                                    }
                                    .padding(horizontal = 14.dp, vertical = 8.dp)
                                    .testTag(if (mode == ReadMode.LIQUID) "mode_liquid_button" else "mode_original_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = pillColor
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
                                color = palette.ink,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { zoom = 1f }
                                    .padding(horizontal = 4.dp, vertical = 6.dp)
                                    .testTag("zoom_reset_label")
                            )
                            IconButton(
                                onClick = { zoom = (zoom + 0.25f).coerceAtMost(3.0f) },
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
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            AnimatedContent(
                targetState = readMode,
                transitionSpec = {
                    (fadeIn(tween(200)) + scaleIn(initialScale = 0.985f, animationSpec = tween(200)))
                        .togetherWith(fadeOut(tween(150)))
                },
                label = "reader_mode_transition"
            ) { mode ->
                if (mode == ReadMode.LIQUID) {
                    if (loading) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = palette.accent)
                        }
                    } else {
                        val data = liquidData
                        if (data == null || !data.hasExtractableText) {
                            Box(Modifier.fillMaxSize())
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
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.TopCenter
                            ) {
                                LazyColumn(
                                    state = liquidListState,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .widthIn(max = 720.dp)
                                        .pointerInput(Unit) {
                                            detectTwoFingerPinch { gestureZoom ->
                                                val next = (currentFontScale * gestureZoom).coerceIn(0.9f, 2.4f)
                                                onPreferencesChange(preferences.copy(fontScale = next))
                                            }
                                        },
                                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 22.dp)
                                ) {
                                    items(data.blocks, key = { it.id }) { block ->
                                        when (block.type) {
                                            ReflowBlockType.PAGE_BREAK -> {
                                                HorizontalDivider(
                                                    modifier = Modifier.padding(top = 20.dp, bottom = 8.dp),
                                                    color = readerInk.copy(alpha = 0.14f)
                                                )
                                                Text(
                                                    text = block.text,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    color = readerInk.copy(alpha = 0.55f),
                                                    modifier = Modifier.padding(bottom = 12.dp)
                                                )
                                            }
                                            ReflowBlockType.H1 -> {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(top = 24.dp, bottom = 12.dp)
                                                        .height(IntrinsicSize.Min),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .width(3.5.dp)
                                                            .fillMaxHeight()
                                                            .clip(RoundedCornerShape(99.dp))
                                                            .background(palette.accent)
                                                    )
                                                    Spacer(Modifier.width(12.dp))
                                                    Text(
                                                        text = block.text,
                                                        fontFamily = fontFam,
                                                        fontSize = (baseSp * 1.38f).coerceAtMost(38f).sp,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        letterSpacing = (-0.3).sp,
                                                        color = readerInk,
                                                        lineHeight = (baseSp * 1.38f * 1.24f).coerceAtMost(46f).sp
                                                    )
                                                }
                                            }
                                            ReflowBlockType.H2 -> {
                                                Column(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(top = 20.dp, bottom = 10.dp)
                                                ) {
                                                    Text(
                                                        text = block.text,
                                                        fontFamily = fontFam,
                                                        fontSize = (baseSp * 1.20f).coerceAtMost(32f).sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = palette.accent,
                                                        lineHeight = (baseSp * 1.20f * 1.26f).coerceAtMost(40f).sp
                                                    )
                                                    Spacer(Modifier.height(5.dp))
                                                    Box(
                                                        modifier = Modifier
                                                            .width(32.dp)
                                                            .height(2.dp)
                                                            .clip(RoundedCornerShape(99.dp))
                                                            .background(palette.accent.copy(alpha = 0.45f))
                                                    )
                                                }
                                            }
                                            ReflowBlockType.LI -> {
                                                Row(
                                                    modifier = Modifier.padding(bottom = (preferences.paragraphSpacing * 9).dp)
                                                ) {
                                                    Text(
                                                        text = "${block.listMarker ?: "•"}  ",
                                                        fontFamily = fontFam,
                                                        fontSize = baseSp.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = palette.accent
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
                    val horizontalScrollState = rememberScrollState()
                    val density = LocalDensity.current

                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(readerBg)
                            .pointerInput(Unit) {
                                detectTwoFingerPinch { gestureZoom ->
                                    zoom = (currentOriginalZoom * gestureZoom).coerceIn(0.75f, 3.0f)
                                }
                            }
                    ) {
                        val viewportWidth = maxWidth
                        val basePageWidth = viewportWidth.coerceAtMost(900.dp)
                        val pageWidthDp = basePageWidth * zoom
                        val contentWidthDp = max(viewportWidth, pageWidthDp)
                        val renderBucketZoom = when {
                            zoom <= 1.15f -> 1f
                            zoom <= 1.75f -> 1.6f
                            zoom <= 2.45f -> 2.3f
                            else -> 3.0f
                        }
                        val targetRenderWidthPx = with(density) {
                            (basePageWidth * renderBucketZoom).roundToPx().coerceIn(720, 3200)
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .horizontalScroll(horizontalScrollState, enabled = zoom > 1.02f)
                        ) {
                            LazyColumn(
                                state = originalListState,
                                modifier = Modifier
                                    .width(contentWidthDp)
                                    .fillMaxHeight(),
                                contentPadding = PaddingValues(12.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                items((0 until doc.pageCount.coerceAtLeast(1)).toList(), key = { it }) { pageIdx ->
                                    var bitmap by remember(doc.id, pageIdx) { mutableStateOf<Bitmap?>(null) }
                                    var failed by remember(doc.id, pageIdx) { mutableStateOf(false) }

                                    LaunchedEffect(doc.id, pageIdx, targetRenderWidthPx) {
                                        failed = false
                                        val rendered = runCatching {
                                            pdfEngine.renderPageBitmap(uri, pageIdx, targetRenderWidthPx)
                                        }.getOrNull()
                                        if (rendered != null) {
                                            bitmap = rendered
                                        } else if (bitmap == null) {
                                            failed = true
                                        }
                                    }

                                    val currentBmp = bitmap
                                    val renderedPageWidth = (pageWidthDp - 24.dp).coerceAtLeast(120.dp)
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
                                                    .width(renderedPageWidth)
                                                    .clip(RoundedCornerShape(8.dp))
                                            )
                                        }
                                        failed -> {
                                            Box(
                                                modifier = Modifier
                                                    .width(renderedPageWidth)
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
                                                    .width(renderedPageWidth)
                                                    .height((renderedPageWidth * 1.35f).coerceAtLeast(240.dp))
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
            }

            AnimatedVisibility(
                visible = showFluidFallbackNotice,
                enter = slideInVertically(
                    initialOffsetY = { -it },
                    animationSpec = tween(220, easing = FastOutSlowInEasing)
                ) + fadeIn(tween(180)),
                exit = slideOutVertically(
                    targetOffsetY = { -it },
                    animationSpec = tween(180)
                ) + fadeOut(tween(150)),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 12.dp, start = 16.dp, end = 16.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(99.dp),
                    color = palette.surface.copy(alpha = 0.96f),
                    shadowElevation = 6.dp,
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .clickable { showFluidFallbackNotice = false }
                        .testTag("fluid_fallback_notice")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Info,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.fluid_unavailable_notice),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = palette.ink
                        )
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

private suspend fun PointerInputScope.detectTwoFingerPinch(
    onZoom: (Float) -> Unit
) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false)
        do {
            val event = awaitPointerEvent()
            val pressedCount = event.changes.count { it.pressed }
            if (pressedCount >= 2) {
                val zoomChange = event.calculateZoom()
                if (zoomChange != 1f) {
                    onZoom(zoomChange)
                    event.changes.forEach { if (it.positionChanged()) it.consume() }
                }
            }
        } while (event.changes.any { it.pressed })
    }
}
