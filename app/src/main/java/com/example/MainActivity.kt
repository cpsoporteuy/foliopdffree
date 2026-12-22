package com.example

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.cleanTitle
import com.example.pdf.AndroidActions
import com.example.ui.FolioViewModel
import com.example.ui.components.OnboardingBubbles
import com.example.ui.components.OptionsSheet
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
            val activeMode by viewModel.activeMode.collectAsStateWithLifecycle()
            val errorMessage by viewModel.errorMessage.collectAsStateWithLifecycle()

            val activeDoc = remember(documents, activeDocId) {
                documents.firstOrNull { it.id == activeDocId }
            }
            val snackbarHostState = remember { SnackbarHostState() }

            LaunchedEffect(errorMessage) {
                errorMessage?.let { msg ->
                    snackbarHostState.showSnackbar(msg)
                    viewModel.clearError()
                }
            }

            val launchPdfPicker: () -> Unit = {
                openPdfLauncher.launch(arrayOf("application/pdf"))
            }

            FolioTheme(themeMode = themeMode) {
                Box(modifier = Modifier.fillMaxSize()) {
                    if (activeDoc != null) {
                        ReaderScreen(
                            doc = activeDoc,
                            pdfEngine = viewModel.pdfEngine,
                            themeMode = themeMode,
                            readMode = activeMode,
                            preferences = liquidPrefs,
                            onModeChange = viewModel::setActiveMode,
                            onPreferencesChange = viewModel::updateLiquidPreferences,
                            onOpenOptions = viewModel::openOptions,
                            onTogglePin = viewModel::togglePin,
                            onProgressChange = { page, mode ->
                                viewModel.updateProgress(activeDoc.id, page, mode)
                            },
                            onBack = viewModel::closeDocument
                        )
                    } else {
                        LibraryScreen(
                            documents = documents,
                            themeMode = themeMode,
                            onToggleTheme = viewModel::cycleTheme,
                            onOpenOptions = viewModel::openOptions,
                            onOpenFilePicker = launchPdfPicker,
                            onOpenDocument = viewModel::openDocument,
                            onTogglePin = viewModel::togglePin,
                            onOpenFolder = { launchPdfPicker() },
                            onDeleteDocument = viewModel::deleteDocument
                        )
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
                            onOpenFolder = launchPdfPicker,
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

                    if (showWelcome) {
                        WelcomeSplash(onComplete = viewModel::dismissWelcome)
                    } else if (showTour && activeDoc == null) {
                        OnboardingBubbles(onComplete = viewModel::completeOnboarding)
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
