package com.example.ui.components

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.PdfDocumentMeta
import com.example.model.formatBytes
import com.example.pdf.FolioDocumentsProvider
import com.example.ui.theme.LocalFolioPalette
import java.io.File

data class FolderFileEntry(
    val file: File,
    val linkedDoc: PdfDocumentMeta?,
    val isInitialSelection: Boolean
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FolderExplorerSheet(
    targetDoc: PdfDocumentMeta,
    allDocuments: List<PdfDocumentMeta>,
    onDismiss: () -> Unit,
    onOpenDocument: (PdfDocumentMeta) -> Unit,
    onNotify: (String) -> Unit
) {
    val palette = LocalFolioPalette.current
    val context = LocalContext.current
    val foliosDir = remember(context) { File(context.filesDir, "folios").apply { mkdirs() } }
    val targetFilePath = remember(targetDoc.uriString) {
        val parsed = Uri.parse(targetDoc.uriString)
        if (parsed.scheme == "file") parsed.path else null
    }

    val entries = remember(foliosDir, targetDoc.id, allDocuments) {
        val files = foliosDir.listFiles()
            ?.filter { it.isFile && it.extension.equals("pdf", ignoreCase = true) }
            ?.sortedByDescending { it.lastModified() }
            .orEmpty()

        val mapped = files.map { f ->
            val linked = allDocuments.firstOrNull {
                Uri.parse(it.uriString).path == f.absolutePath
            }
            val selected = f.absolutePath == targetFilePath || linked?.id == targetDoc.id
            FolderFileEntry(file = f, linkedDoc = linked, isInitialSelection = selected)
        }
        mapped.sortedByDescending { it.isInitialSelection }
    }

    var selectedPath by remember(targetDoc.id, entries) {
        mutableStateOf(
            entries.firstOrNull { it.isInitialSelection }?.file?.absolutePath
                ?: entries.firstOrNull()?.file?.absolutePath
        )
    }

    val listState = rememberLazyListState()
    LaunchedEffect(selectedPath, entries) {
        val idx = entries.indexOfFirst { it.file.absolutePath == selectedPath }
        if (idx >= 0) {
            listState.scrollToItem(idx)
        }
    }

    val selectedEntry = entries.firstOrNull { it.file.absolutePath == selectedPath }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        modifier = Modifier.testTag("folder_explorer_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.FolderOpen,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.folder_sheet_title),
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.ink
                    )
                    Text(
                        text = stringResource(R.string.folder_sheet_subtitle, "files/folios"),
                        fontSize = 12.sp,
                        color = palette.inkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            if (entries.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.surfaceSubtle)
                        .padding(20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.folder_empty_message),
                        fontSize = 13.sp,
                        color = palette.inkMuted
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(entries, key = { it.file.absolutePath }) { entry ->
                        val isSelected = entry.file.absolutePath == selectedPath
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (isSelected) palette.accent.copy(alpha = 0.14f)
                                    else palette.surfaceSubtle
                                )
                                .border(
                                    border = BorderStroke(
                                        1.5.dp,
                                        if (isSelected) palette.accent else Color.Transparent
                                    ),
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable { selectedPath = entry.file.absolutePath }
                                .padding(horizontal = 14.dp, vertical = 12.dp)
                                .testTag("folder_file_row_${entry.file.name}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (isSelected) Icons.Rounded.CheckCircle else Icons.Outlined.Description,
                                contentDescription = null,
                                tint = if (isSelected) palette.accent else palette.inkMuted,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = entry.file.name,
                                    fontSize = 14.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = palette.ink,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = formatBytes(entry.file.length()),
                                    fontSize = 11.sp,
                                    color = palette.inkMuted
                                )
                            }
                            if (isSelected) {
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.folder_selected_badge),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.accent,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(99.dp))
                                        .background(palette.surface)
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        val authority = FolioDocumentsProvider.authority(context)
                        val docId = selectedEntry?.file?.name ?: FolioDocumentsProvider.FOLDER_DOC_ID
                        val targetUri = DocumentsContract.buildDocumentUri(authority, docId)
                        val folderUri = DocumentsContract.buildDocumentUri(
                            authority,
                            FolioDocumentsProvider.FOLDER_DOC_ID
                        )
                        val intent = Intent(Intent.ACTION_VIEW).apply {
                            setDataAndType(folderUri, DocumentsContract.Document.MIME_TYPE_DIR)
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                putExtra(DocumentsContract.EXTRA_INITIAL_URI, targetUri)
                            }
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        val opened = runCatching {
                            context.startActivity(intent)
                            true
                        }.getOrElse {
                            val browseIntent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                    putExtra(DocumentsContract.EXTRA_INITIAL_URI, targetUri)
                                }
                            }
                            runCatching {
                                context.startActivity(browseIntent)
                                true
                            }.getOrDefault(false)
                        }
                        if (!opened) {
                            onNotify(context.getString(R.string.folder_open_system_error))
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("folder_open_system_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.folder_open_system),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }

                Button(
                    onClick = {
                        val docToOpen = selectedEntry?.linkedDoc ?: targetDoc
                        onDismiss()
                        onOpenDocument(docToOpen)
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = palette.canvas
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("folder_open_selected_button")
                ) {
                    Text(
                        text = stringResource(R.string.action_open),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}
