package com.example

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.cleanTitle
import com.example.pdf.AndroidActions
import com.example.ui.FolioViewModel
import com.example.ui.components.FolderExplorerSheet
import com.example.ui.components.MissingDocumentDialog
import com.example.ui.components.OnboardingBubbles
import com.example.ui.components.OptionsSheet
import com.example.ui.components.TourTarget
import com.example.ui.components.WelcomeSplash
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.ReaderScreen
import com.example.ui.theme.FolioTheme

class MainActivity : ComponentActivity() {
    private val viewModel: FolioViewModel by viewModels()

    private val openPdfLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            viewModel.importFromUri(uri, openImmediately = true)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingIntent(intent)

        setContent {
            val context = LocalContext.current
            val documents by viewModel.documents.collectAsStateWithLifecycle()
            val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
            val liquidPrefs by viewModel.liquidPreferences.collectAsStateWithLifecycle()
            val showWelcome by viewModel.showWelcome.collectAsStateWithLifecycle()
            val showTour by viewModel.showTour.collectAsStateWithLifecycle()
            val showOptions by viewModel.showOptions.collectAsStateWithLifecycle()
            val activeDocId by viewModel.activeDocId.collectAsStateWithLifecycle()
            val transientDoc by viewModel.transientDoc.collectAsStateWithLifecycle()
            val activeMode by viewModel.activeMode.collectAsStateWithLifecycle()
            val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()
            val missingDoc by viewModel.missingDocument.collectAsStateWithLifecycle()
            val recentlySavedDocId by viewModel.recentlySavedDocId.collectAsStateWithLifecycle()
            val folderTargetDoc by viewModel.folderTargetDoc.collectAsStateWithLifecycle()

            val activeDoc = remember(documents, transientDoc, activeDocId) {
                documents.firstOrNull { it.id == activeDocId }
                    ?: transientDoc?.takeIf { it.id == activeDocId }
            }
            val isActiveDocSaved = remember(documents, activeDocId) {
                activeDocId != null && documents.any { it.id == activeDocId }
            }
            val tourTargets = remember { mutableStateMapOf<TourTarget, Rect>() }
            val snackbarHostState = remember { SnackbarHostState() }

            LaunchedEffect(snackbarMessage) {
                snackbarMessage?.let { msg ->
                    snackbarHostState.showSnackbar(msg)
                    viewModel.clearSnackbar()
                }
            }

            val launchPdfPicker: () -> Unit = {
                openPdfLauncher.launch(arrayOf("application/pdf"))
            }

            FolioTheme(themeMode = themeMode) {
                Box(modifier = Modifier.fillMaxSize()) {
                    AnimatedContent(
                        targetState = activeDoc,
                        transitionSpec = {
                            if (targetState != null) {
                                fadeIn(tween(140)).togetherWith(fadeOut(tween(140)))
                            } else if (recentlySavedDocId != null) {
                                fadeIn(tween(200)).togetherWith(fadeOut(tween(80)))
                            } else {
                                fadeIn(tween(180))
                                    .togetherWith(slideOutHorizontally(tween(200)) { it / 6 } + fadeOut(tween(160)))
                            }
                        },
                        contentKey = { it?.id },
                        label = "main_screen_transition"
                    ) { doc ->
                        if (doc != null) {
                            ReaderScreen(
                                doc = doc,
                                pdfEngine = viewModel.pdfEngine,
                                themeMode = themeMode,
                                readMode = activeMode,
                                preferences = liquidPrefs,
                                isSavedInList = isActiveDocSaved,
                                onSaveToList = viewModel::saveTransientDocument,
                                onModeChange = viewModel::setActiveMode,
                                onPreferencesChange = viewModel::updateLiquidPreferences,
                                onOpenOptions = viewModel::openOptions,
                                onTogglePin = viewModel::togglePin,
                                onProgressChange = { page, mode ->
                                    viewModel.updateProgress(doc.id, page, mode)
                                },
                                onBack = viewModel::closeDocument
                            )
                        } else {
                            LibraryScreen(
                                documents = documents,
                                themeMode = themeMode,
                                recentlySavedDocId = recentlySavedDocId,
                                onToggleTheme = viewModel::cycleTheme,
                                onOpenOptions = viewModel::openOptions,
                                onOpenFilePicker = launchPdfPicker,
                                onOpenDocument = viewModel::openDocument,
                                onTogglePin = viewModel::togglePin,
                                onToggleProcessed = viewModel::toggleProcessed,
                                onOpenFolder = viewModel::openFolderForDocument,
                                onMoveUp = viewModel::moveDocumentUp,
                                onMoveDown = viewModel::moveDocumentDown,
                                onMoveToTop = viewModel::moveDocumentToTop,
                                onReorderDocuments = viewModel::persistDocumentOrder,
                                onDeleteDocument = viewModel::deleteDocument,
                                onRegisterTourTarget = { target, rect ->
                                    tourTargets[target] = rect
                                }
                            )
                        }
                    }

                    if (showOptions) {
                        OptionsSheet(
                            themeMode = themeMode,
                            preferences = liquidPrefs,
                            hasActiveDoc = activeDoc != null,
                            onDismiss = viewModel::dismissOptions,
                            onSetTheme = viewModel::setTheme,
                            onUpdatePrefs = viewModel::updateLiquidPreferences,
                            onOpenFile = launchPdfPicker,
                            onOpenFolder = {
                                val target = activeDoc ?: documents.firstOrNull()
                                if (target != null) {
                                    viewModel.openFolderForDocument(target)
                                } else {
                                    launchPdfPicker()
                                }
                            },
                            onPrint = {
                                activeDoc?.let { doc ->
                                    AndroidActions.printPdf(context, Uri.parse(doc.uriString), doc.name)
                                }
                            },
                            onShare = {
                                activeDoc?.let { doc ->
                                    AndroidActions.sharePdf(
                                        context,
                                        Uri.parse(doc.uriString),
                                        cleanTitle(doc.name)
                                    )
                                }
                            },
                            onStartTour = viewModel::startTour
                        )
                    }

                    folderTargetDoc?.let { target ->
                        FolderExplorerSheet(
                            targetDoc = target,
                            allDocuments = documents,
                            onDismiss = viewModel::dismissFolderSheet,
                            onOpenDocument = viewModel::openDocument,
                            onNotify = viewModel::showMessage
                        )
                    }

                    missingDoc?.let { doc ->
                        MissingDocumentDialog(
                            docName = cleanTitle(doc.name),
                            onRelocate = {
                                viewModel.prepareRelocateDocument(doc)
                                launchPdfPicker()
                            },
                            onRemove = { viewModel.deleteDocument(doc.id) },
                            onDismiss = viewModel::dismissMissingDocument
                        )
                    }

                    AnimatedVisibility(
                        visible = showWelcome,
                        enter = fadeIn(tween(150)),
                        exit = fadeOut(tween(240))
                    ) {
                        WelcomeSplash(onComplete = viewModel::dismissWelcome)
                    }

                    AnimatedVisibility(
                        visible = !showWelcome && showTour && activeDoc == null,
                        enter = fadeIn(tween(200)),
                        exit = fadeOut(tween(180))
                    ) {
                        OnboardingBubbles(
                            targets = tourTargets,
                            onComplete = viewModel::completeOnboarding
                        )
                    }

                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(bottom = 16.dp)
                    ) { data ->
                        Snackbar(snackbarData = data)
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_VIEW) {
            intent.data?.let { uri ->
                runCatching {
                    contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
                viewModel.dismissWelcome()
                viewModel.importFromUri(uri, openImmediately = true)
            }
        }
    }
}
