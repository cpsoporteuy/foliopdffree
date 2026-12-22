package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.PdfDocumentMeta
import com.example.model.ThemeMode
import com.example.model.cleanTitle
import com.example.model.formatBytes
import com.example.ui.components.FolioLogo
import com.example.ui.theme.LocalFolioPalette

@Composable
fun LibraryScreen(
    documents: List<PdfDocumentMeta>,
    themeMode: ThemeMode,
    onToggleTheme: () -> Unit,
    onOpenOptions: () -> Unit,
    onOpenFilePicker: () -> Unit,
    onOpenDocument: (PdfDocumentMeta) -> Unit,
    onTogglePin: (String) -> Unit,
    onOpenFolder: (PdfDocumentMeta) -> Unit,
    onDeleteDocument: (String) -> Unit
) {
    val palette = LocalFolioPalette.current
    var searchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var docToDelete by remember { mutableStateOf<PdfDocumentMeta?>(null) }

    BackHandler(enabled = searchOpen) {
        searchOpen = false
        searchQuery = ""
    }

    val filtered = remember(documents, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) documents
        else documents.filter {
            it.name.lowercase().contains(q) || cleanTitle(it.name).lowercase().contains(q)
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
                modifier = Modifier.testTag("open_pdf_fab")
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
                if (searchOpen) {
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
                        Row(verticalAlignment = Alignment.CenterVertically) {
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

                LazyColumn(
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 10.dp,
                        bottom = 96.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    item {
                        Text(
                            text = stringResource(R.string.recent_documents_header),
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.ink,
                            modifier = Modifier.padding(bottom = 6.dp)
                        )
                    }

                    if (filtered.isEmpty()) {
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(palette.surface)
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
                                        if (searchQuery.isNotBlank()) R.string.empty_search_title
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
                                        if (searchQuery.isNotBlank()) R.string.empty_search_subtitle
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
                        items(filtered, key = { it.id }) { doc ->
                            DocumentRowCard(
                                doc = doc,
                                onClick = { onOpenDocument(doc) },
                                onTogglePin = { onTogglePin(doc.id) },
                                onOpenFolder = { onOpenFolder(doc) },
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
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    onOpenFolder: () -> Unit,
    onRequestDelete: () -> Unit
) {
    val palette = LocalFolioPalette.current
    val subtitle = buildString {
        append("${doc.pageCount} págs. · ${formatBytes(doc.sizeBytes)}")
        if (doc.lastPage > 1) append(" · Pág. ${doc.lastPage}")
        if (!doc.folderName.isNullOrBlank()) append(" · ${doc.folderName}")
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(palette.surface)
            .clickable(onClick = onClick)
            .padding(start = 16.dp, end = 4.dp, top = 10.dp, bottom = 10.dp)
            .testTag("document_card_${doc.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = cleanTitle(doc.name),
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = palette.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                fontSize = 12.sp,
                color = palette.inkMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        // Orden exacto: 1) Chincheta, 2) Carpeta, 3) Borrar
        IconButton(
            onClick = onTogglePin,
            modifier = Modifier.testTag("pin_button_${doc.id}")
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
            onClick = onOpenFolder,
            modifier = Modifier.testTag("folder_button_${doc.id}")
        ) {
            Icon(
                imageVector = Icons.Outlined.Folder,
                contentDescription = stringResource(R.string.action_folder),
                tint = palette.inkMuted,
                modifier = Modifier.size(20.dp)
            )
        }
        IconButton(
            onClick = onRequestDelete,
            modifier = Modifier.testTag("delete_button_${doc.id}")
        ) {
            Icon(
                imageVector = Icons.Outlined.Delete,
                contentDescription = stringResource(R.string.action_delete),
                tint = palette.inkMuted,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
