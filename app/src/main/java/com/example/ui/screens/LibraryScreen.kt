package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.VerticalAlignTop
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.R
import com.example.model.PdfDocumentMeta
import com.example.model.ThemeMode
import com.example.model.cleanTitle
import com.example.model.formatBytes
import com.example.ui.components.FolioLogo
import com.example.ui.components.TourTarget
import com.example.ui.theme.LocalFolioPalette

@Composable
fun LibraryScreen(
    documents: List<PdfDocumentMeta>,
    themeMode: ThemeMode,
    recentlySavedDocId: String? = null,
    onToggleTheme: () -> Unit,
    onOpenOptions: () -> Unit,
    onOpenFilePicker: () -> Unit,
    onOpenDocument: (PdfDocumentMeta) -> Unit,
    onTogglePin: (String) -> Unit,
    onToggleProcessed: (String) -> Unit,
    onOpenFolder: (PdfDocumentMeta) -> Unit,
    onMoveUp: (String) -> Unit,
    onMoveDown: (String) -> Unit,
    onMoveToTop: (String) -> Unit,
    onReorderDocuments: (List<String>) -> Unit,
    onDeleteDocument: (String) -> Unit,
    onRegisterTourTarget: (TourTarget, Rect) -> Unit = { _, _ -> }
) {
    val palette = LocalFolioPalette.current
    var searchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var docToDelete by remember { mutableStateOf<PdfDocumentMeta?>(null) }
    val listState = rememberLazyListState()

    var draggedDocId by remember { mutableStateOf<String?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var localOrderedDocs by remember(documents) { mutableStateOf(documents) }

    BackHandler(enabled = searchOpen) {
        searchOpen = false
        searchQuery = ""
    }

    val isSearching = searchQuery.trim().isNotEmpty()
    val filtered = remember(localOrderedDocs, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) localOrderedDocs
        else localOrderedDocs.filter {
            it.name.lowercase().contains(q) || cleanTitle(it.name).lowercase().contains(q)
        }
    }

    LaunchedEffect(recentlySavedDocId, filtered) {
        if (recentlySavedDocId != null) {
            val idx = filtered.indexOfFirst { it.id == recentlySavedDocId }
            if (idx >= 0) {
                listState.animateScrollToItem((idx + 1).coerceAtLeast(0))
            }
        }
    }

    Scaffold(
        containerColor = palette.canvas,
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onOpenFilePicker,
                containerColor = palette.accent,
                contentColor = palette.canvas,
                shape = RoundedCornerShape(14.dp),
                icon = {
                    Icon(
                        imageVector = Icons.Outlined.FolderOpen,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                },
                text = {
                    Text(
                        text = stringResource(R.string.open_pdf_action),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                },
                modifier = Modifier
                    .onGloballyPositioned { coords ->
                        onRegisterTourTarget(TourTarget.OPEN_PDF_FAB, coords.boundsInRoot())
                    }
                    .testTag("open_pdf_fab")
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp)
            ) {
                AnimatedContent(
                    targetState = searchOpen,
                    transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                    label = "library_header_transition"
                ) { searching ->
                    if (searching) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = {
                                    searchOpen = false
                                    searchQuery = ""
                                },
                                modifier = Modifier.testTag("close_search_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                    contentDescription = stringResource(R.string.action_close_search),
                                    tint = palette.inkMuted
                                )
                            }
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = {
                                    Text(
                                        text = stringResource(R.string.search_placeholder),
                                        fontSize = 14.sp
                                    )
                                },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("search_input"),
                                shape = RoundedCornerShape(12.dp)
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(60.dp)
                                .padding(start = 16.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                FolioLogo(Modifier.size(30.dp))
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = stringResource(R.string.app_brand_short),
                                    fontSize = 19.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.ink,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.onGloballyPositioned { coords ->
                                    onRegisterTourTarget(TourTarget.TOP_BAR_TOOLS, coords.boundsInRoot())
                                }
                            ) {
                                IconButton(
                                    onClick = { searchOpen = true },
                                    modifier = Modifier.testTag("search_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Search,
                                        contentDescription = stringResource(R.string.action_search),
                                        tint = palette.inkMuted
                                    )
                                }
                                IconButton(
                                    onClick = onToggleTheme,
                                    modifier = Modifier.testTag("theme_toggle_button")
                                ) {
                                    val icon = when (themeMode) {
                                        ThemeMode.DARK -> Icons.Rounded.DarkMode
                                        ThemeMode.LIGHT -> Icons.Rounded.LightMode
                                        ThemeMode.PEACH -> Icons.Rounded.WbTwilight
                                    }
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = stringResource(R.string.action_theme_toggle),
                                        tint = palette.inkMuted
                                    )
                                }
                                IconButton(
                                    onClick = onOpenOptions,
                                    modifier = Modifier.testTag("options_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.MoreVert,
                                        contentDescription = stringResource(R.string.action_options),
                                        tint = palette.inkMuted
                                    )
                                }
                            }
                        }
                    }
                }

                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 10.dp,
                        bottom = 96.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    item(key = "recent_header") {
                        Text(
                            text = stringResource(R.string.recent_documents_header),
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.ink,
                            modifier = Modifier.padding(bottom = 6.dp)
                        )
                    }

                    if (filtered.isEmpty()) {
                        item(key = "empty_card") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(palette.surface)
                                    .onGloballyPositioned { coords ->
                                        onRegisterTourTarget(TourTarget.RECENT_DOC_AREA, coords.boundsInRoot())
                                    }
                                    .padding(horizontal = 24.dp, vertical = 32.dp)
                                    .testTag("empty_library_card"),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Description,
                                    contentDescription = null,
                                    tint = palette.accent.copy(alpha = 0.85f),
                                    modifier = Modifier.size(40.dp)
                                )
                                Spacer(Modifier.height(12.dp))
                                Text(
                                    text = stringResource(
                                        if (isSearching) R.string.empty_search_title
                                        else R.string.empty_library_title
                                    ),
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 15.sp,
                                    color = palette.ink,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = stringResource(
                                        if (isSearching) R.string.empty_search_subtitle
                                        else R.string.empty_library_subtitle
                                    ),
                                    fontSize = 13.sp,
                                    color = palette.inkMuted,
                                    textAlign = TextAlign.Center,
                                    lineHeight = 19.sp
                                )
                            }
                        }
                    } else {
                        itemsIndexed(filtered, key = { _, item -> item.id }) { index, doc ->
                            val isDragging = draggedDocId == doc.id
                            val currentList by rememberUpdatedState(localOrderedDocs)

                            DocumentRowCard(
                                doc = doc,
                                index = index,
                                totalCount = filtered.size,
                                canReorder = !isSearching && filtered.size > 1,
                                isDragging = isDragging,
                                dragTranslationY = if (isDragging) dragOffsetY else 0f,
                                isRecentlySaved = doc.id == recentlySavedDocId,
                                modifier = Modifier
                                    .then(if (isDragging) Modifier else Modifier.animateItem())
                                    .zIndex(if (isDragging) 1f else 0f)
                                    .then(
                                        if (index == 0) {
                                            Modifier.onGloballyPositioned { coords ->
                                                onRegisterTourTarget(TourTarget.RECENT_DOC_AREA, coords.boundsInRoot())
                                            }
                                        } else {
                                            Modifier
                                        }
                                    ),
                                actionsModifier = if (index == 0) {
                                    Modifier.onGloballyPositioned { coords ->
                                        onRegisterTourTarget(TourTarget.ROW_ACTIONS, coords.boundsInRoot())
                                    }
                                } else {
                                    Modifier
                                },
                                dragModifier = if (!isSearching && filtered.size > 1) {
                                    Modifier.pointerInput(doc.id) {
                                        detectDragGestures(
                                            onDragStart = {
                                                draggedDocId = doc.id
                                                dragOffsetY = 0f
                                            },
                                            onDrag = { change, dragAmount ->
                                                change.consume()
                                                dragOffsetY += dragAmount.y
                                                val list = currentList
                                                val currentIdx = list.indexOfFirst { it.id == doc.id }
                                                if (currentIdx < 0) return@detectDragGestures

                                                val visibleItems = listState.layoutInfo.visibleItemsInfo
                                                val currentInfo = visibleItems.firstOrNull { it.key == doc.id }
                                                    ?: return@detectDragGestures
                                                val rowHeight = currentInfo.size.toFloat().coerceAtLeast(1f)

                                                if (dragOffsetY > rowHeight * 0.55f && currentIdx < list.lastIndex) {
                                                    val next = list.toMutableList().apply {
                                                        val moved = removeAt(currentIdx)
                                                        add(currentIdx + 1, moved)
                                                    }
                                                    localOrderedDocs = next
                                                    dragOffsetY -= rowHeight
                                                } else if (dragOffsetY < -rowHeight * 0.55f && currentIdx > 0) {
                                                    val next = list.toMutableList().apply {
                                                        val moved = removeAt(currentIdx)
                                                        add(currentIdx - 1, moved)
                                                    }
                                                    localOrderedDocs = next
                                                    dragOffsetY += rowHeight
                                                }
                                            },
                                            onDragEnd = {
                                                draggedDocId = null
                                                dragOffsetY = 0f
                                                onReorderDocuments(currentList.map { it.id })
                                            },
                                            onDragCancel = {
                                                draggedDocId = null
                                                dragOffsetY = 0f
                                                localOrderedDocs = documents
                                            }
                                        )
                                    }
                                } else {
                                    Modifier
                                },
                                onClick = { onOpenDocument(doc) },
                                onToggleProcessed = { onToggleProcessed(doc.id) },
                                onTogglePin = { onTogglePin(doc.id) },
                                onOpenFolder = { onOpenFolder(doc) },
                                onMoveUp = { onMoveUp(doc.id) },
                                onMoveDown = { onMoveDown(doc.id) },
                                onMoveToTop = { onMoveToTop(doc.id) },
                                onRequestDelete = { docToDelete = doc }
                            )
                        }
                    }
                }
            }
        }
    }

    docToDelete?.let { doc ->
        AlertDialog(
            onDismissRequest = { docToDelete = null },
            containerColor = palette.surface,
            title = {
                Text(
                    text = stringResource(R.string.delete_dialog_title),
                    color = palette.ink
                )
            },
            text = {
                Column {
                    Text(
                        text = cleanTitle(doc.name),
                        fontWeight = FontWeight.SemiBold,
                        color = palette.ink
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.delete_dialog_note),
                        fontSize = 12.sp,
                        color = palette.inkMuted
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { docToDelete = null },
                    modifier = Modifier.testTag("cancel_delete_button")
                ) {
                    Text(
                        text = stringResource(R.string.action_cancel),
                        color = palette.inkMuted
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteDocument(doc.id)
                        docToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.danger),
                    modifier = Modifier.testTag("confirm_delete_button")
                ) {
                    Text(
                        text = stringResource(R.string.action_delete),
                        color = Color.White
                    )
                }
            }
        )
    }
}

@Composable
private fun DocumentRowCard(
    doc: PdfDocumentMeta,
    index: Int,
    totalCount: Int,
    canReorder: Boolean,
    isDragging: Boolean,
    dragTranslationY: Float,
    isRecentlySaved: Boolean = false,
    modifier: Modifier = Modifier,
    actionsModifier: Modifier = Modifier,
    dragModifier: Modifier = Modifier,
    onClick: () -> Unit,
    onToggleProcessed: () -> Unit,
    onTogglePin: () -> Unit,
    onOpenFolder: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onMoveToTop: () -> Unit,
    onRequestDelete: () -> Unit
) {
    val palette = LocalFolioPalette.current
    var menuExpanded by remember { mutableStateOf(false) }

    val settleScale = remember(doc.id) { Animatable(if (isRecentlySaved) 0.84f else 1f) }
    LaunchedEffect(isRecentlySaved) {
        if (isRecentlySaved) {
            settleScale.snapTo(0.84f)
            settleScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
    }

    val rowBg by animateColorAsState(
        targetValue = when {
            isDragging -> palette.surfaceSubtle
            isRecentlySaved -> palette.accent.copy(alpha = 0.14f)
            else -> palette.surface
        },
        animationSpec = tween(durationMillis = 280),
        label = "row_bg"
    )
    val rowBorderColor by animateColorAsState(
        targetValue = when {
            isDragging || isRecentlySaved -> palette.accent
            else -> Color.Transparent
        },
        animationSpec = tween(durationMillis = 280),
        label = "row_border"
    )

    val processedColor = Color(0xFF22C55E)
    val subtitle = buildString {
        append("${doc.pageCount} págs. · ${formatBytes(doc.sizeBytes)}")
        if (doc.lastPage > 1) append(" · Pág. ${doc.lastPage}")
        if (doc.processed) append(" · ${stringResource(R.string.status_processed)}")
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                val s = settleScale.value * if (isDragging) 1.02f else 1f
                scaleX = s
                scaleY = s
                translationY = dragTranslationY
            }
            .then(
                if (isDragging) Modifier.shadow(10.dp, RoundedCornerShape(16.dp))
                else Modifier
            )
            .clip(RoundedCornerShape(16.dp))
            .background(rowBg)
            .border(
                border = BorderStroke(1.5.dp, rowBorderColor),
                shape = RoundedCornerShape(16.dp)
            )
            .clickable(onClick = onClick)
            .padding(start = 4.dp, end = 4.dp, top = 8.dp, bottom = 8.dp)
            .testTag("document_card_${doc.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Drag handle for permanent reordering
        Box(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .then(dragModifier)
                .padding(horizontal = 6.dp)
                .testTag("drag_handle_${doc.id}"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.DragIndicator,
                contentDescription = stringResource(R.string.action_reorder),
                tint = if (canReorder) palette.inkMuted.copy(alpha = 0.7f) else palette.hairline,
                modifier = Modifier.size(20.dp)
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (doc.pinned) {
                    Icon(
                        imageVector = Icons.Rounded.PushPin,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                }
                Text(
                    text = cleanTitle(doc.name),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                fontSize = 12.sp,
                color = if (doc.processed) processedColor else palette.inkMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Visible right controls: 1) Tick (processed), 2) More options (⋮)
        Row(
            modifier = actionsModifier,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onToggleProcessed,
                modifier = Modifier.testTag("processed_tick_${doc.id}")
            ) {
                Icon(
                    imageVector = if (doc.processed) Icons.Rounded.CheckCircle else Icons.Outlined.CheckCircle,
                    contentDescription = stringResource(
                        if (doc.processed) R.string.action_mark_pending else R.string.action_mark_processed
                    ),
                    tint = if (doc.processed) processedColor else palette.inkMuted,
                    modifier = Modifier.size(22.dp)
                )
            }

            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.testTag("doc_more_button_${doc.id}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.MoreVert,
                        contentDescription = stringResource(R.string.action_more_options),
                        tint = palette.inkMuted,
                        modifier = Modifier.size(21.dp)
                    )
                }

                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    containerColor = palette.surface
                ) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = stringResource(R.string.action_folder),
                                color = palette.ink
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.Folder,
                                contentDescription = null,
                                tint = palette.accent
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onOpenFolder()
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("menu_folder_${doc.id}")
                    )

                    if (canReorder) {
                        if (index > 0) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = stringResource(R.string.action_move_top),
                                        color = palette.ink
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.VerticalAlignTop,
                                        contentDescription = null,
                                        tint = palette.inkMuted
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    onMoveToTop()
                                },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = stringResource(R.string.action_move_up),
                                        color = palette.ink
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.ArrowUpward,
                                        contentDescription = null,
                                        tint = palette.inkMuted
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    onMoveUp()
                                },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                        if (index < totalCount - 1) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = stringResource(R.string.action_move_down),
                                        color = palette.ink
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.ArrowDownward,
                                        contentDescription = null,
                                        tint = palette.inkMuted
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    onMoveDown()
                                },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }

                    DropdownMenuItem(
                        text = {
                            Text(
                                text = stringResource(
                                    if (doc.pinned) R.string.action_unpin else R.string.action_pin
                                ),
                                color = palette.ink
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = if (doc.pinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                                contentDescription = null,
                                tint = if (doc.pinned) palette.accent else palette.inkMuted
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onTogglePin()
                        },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )

                    HorizontalDivider(color = palette.hairline)

                    DropdownMenuItem(
                        text = {
                            Text(
                                text = stringResource(R.string.action_delete),
                                color = palette.danger
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.Delete,
                                contentDescription = null,
                                tint = palette.danger
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onRequestDelete()
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("menu_delete_${doc.id}")
                    )
                }
            }
        }
    }
}
