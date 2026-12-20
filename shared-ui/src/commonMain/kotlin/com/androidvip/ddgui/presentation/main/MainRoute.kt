package com.androidvip.ddgui.presentation.main

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.toMutableStateList
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.ui.NavDisplay
import com.androidvip.ddgui.presentation.PlatformBackHandler
import com.androidvip.ddgui.presentation.files.FilePickerEvent
import com.androidvip.ddgui.presentation.files.FilePickerScreen
import com.androidvip.ddgui.presentation.files.FilePickerViewModel
import com.androidvip.ddgui.shared.resources.Res
import com.androidvip.ddgui.shared.resources.dialog_alert_title
import com.androidvip.ddgui.shared.resources.error_missing_input
import com.androidvip.ddgui.shared.resources.error_missing_output
import com.androidvip.ddgui.shared.resources.no
import com.androidvip.ddgui.shared.resources.ok
import com.androidvip.ddgui.shared.resources.ppending_operations_warning
import com.androidvip.ddgui.shared.resources.root_not_found
import com.androidvip.ddgui.shared.resources.select_input_file
import com.androidvip.ddgui.shared.resources.select_output_file
import com.androidvip.ddgui.shared.resources.settings_unavailable
import com.androidvip.ddgui.shared.resources.yes
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

private const val MAIN_DESTINATION = "main"
private const val SETTINGS_DESTINATION = "settings"
private const val FILE_PICKER_DESTINATION = "file-picker"

private val navigationBackStackSaver = listSaver<SnapshotStateList<String>, String>(
    save = { it.toList() },
    restore = { it.toMutableStateList() }
)

@Composable
internal fun MainRoute(
    onExit: () -> Unit,
    onDisclaimer: () -> Unit,
    onNativeFilePick: (suspend (PickerTarget, String) -> String?)? = null,
    exitRequestTrigger: Int = 0,
    mainViewModel: MainViewModel = koinViewModel(),
    filePickerViewModel: FilePickerViewModel = koinViewModel()
) {
    val state by mainViewModel.uiState.collectAsStateWithLifecycle()
    val pickerState by filePickerViewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    val missingInputMessage = stringResource(Res.string.error_missing_input)
    val missingOutputMessage = stringResource(Res.string.error_missing_output)
    val settingsUnavailableMessage = stringResource(Res.string.settings_unavailable)
    val selectInputTitle = stringResource(Res.string.select_input_file)
    val selectOutputTitle = stringResource(Res.string.select_output_file)
    var pendingExitConfirmation by rememberSaveable { mutableStateOf(false) }
    val backStack = rememberSaveable(saver = navigationBackStackSaver) {
        mutableStateListOf(MAIN_DESTINATION)
    }
    val dismissFilePicker = {
        mainViewModel.onEvent(MainUiEvent.DismissPicker)
        filePickerViewModel.onEvent(FilePickerEvent.Close)
        if (backStack.lastOrNull() == FILE_PICKER_DESTINATION) {
            backStack.removeLastOrNull()
        }
    }

    LaunchedEffect(exitRequestTrigger, onExit) {
        if (exitRequestTrigger > 0) {
            if (state.executionStatus == ExecutionUiStatus.Running) {
                pendingExitConfirmation = true
            } else {
                onExit()
            }
        }
    }

    LaunchedEffect(
        mainViewModel,
        lifecycleOwner,
        missingInputMessage,
        missingOutputMessage,
        settingsUnavailableMessage
    ) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            mainViewModel.effects.collect { effect ->
                when (effect) {
                    is MainUiEffect.ShowMessage -> {
                        val message = when (effect.message) {
                            MainUiMessage.MissingInput -> missingInputMessage
                            MainUiMessage.MissingOutput -> missingOutputMessage
                            MainUiMessage.SettingsUnavailable -> settingsUnavailableMessage
                        }
                        snackbarHostState.showSnackbar(message)
                    }

                    MainUiEffect.NavigateToSettings -> {
                        if (backStack.lastOrNull() != SETTINGS_DESTINATION) {
                            backStack.add(SETTINGS_DESTINATION)
                        }
                    }
                }
            }
        }
    }

    PlatformBackHandler(enabled = state.pickerTarget == null && backStack.size == 1) {
        when {
            state.executionReview != null ->
                mainViewModel.onEvent(MainUiEvent.CancelExecutionReview)

            state.executionStatus == ExecutionUiStatus.Running ->
                pendingExitConfirmation = true

            state.executionStatus == ExecutionUiStatus.Succeeded ||
                state.executionStatus == ExecutionUiStatus.Failed ->
                mainViewModel.onEvent(MainUiEvent.ResetAfterExecution)

            else -> onExit()
        }
    }

    NavDisplay(
        backStack = backStack,
        onBack = {
            if (backStack.lastOrNull() == FILE_PICKER_DESTINATION) {
                dismissFilePicker()
            } else if (backStack.size > 1) {
                backStack.removeLastOrNull()
            }
        },
        entryProvider = { key ->
            when (key) {
                MAIN_DESTINATION -> NavEntry(key) {
                    MainScreen(
                        state = state,
                        snackbarHostState = snackbarHostState,
                        onEvent = { event ->
                            when (event) {
                                is MainUiEvent.OpenPicker -> {
                                    mainViewModel.onEvent(event)
                                    if (state.supportsNativeFilePicker &&
                                        state.useNativeFilePicker &&
                                        onNativeFilePick != null
                                    ) {
                                        coroutineScope.launch {
                                            val dialogTitle = when (event.target) {
                                                PickerTarget.Input -> selectInputTitle
                                                PickerTarget.Output -> selectOutputTitle
                                            }
                                            val selected = onNativeFilePick(event.target, dialogTitle)
                                            if (selected != null) {
                                                mainViewModel.onEvent(MainUiEvent.FileSelected(selected))
                                            } else {
                                                mainViewModel.onEvent(MainUiEvent.DismissPicker)
                                            }
                                        }
                                    } else {
                                        filePickerViewModel.onEvent(FilePickerEvent.Open)
                                        if (backStack.lastOrNull() != FILE_PICKER_DESTINATION) {
                                            backStack.add(FILE_PICKER_DESTINATION)
                                        }
                                    }
                                }

                                MainUiEvent.DismissPicker ->
                                    dismissFilePicker()

                                else -> mainViewModel.onEvent(event)
                            }
                        },
                        onDisclaimer = onDisclaimer,
                        onExit = {
                            if (state.executionStatus == ExecutionUiStatus.Running) {
                                pendingExitConfirmation = true
                            } else {
                                onExit()
                            }
                        }
                    )
                }

                SETTINGS_DESTINATION -> NavEntry(key) {
                    SettingsScreen(
                        state = state,
                        onEvent = mainViewModel::onEvent,
                        onBack = { backStack.removeLastOrNull() }
                    )
                }

                FILE_PICKER_DESTINATION -> NavEntry(key) {
                    val switchToNative: (() -> Unit)? = if (
                        state.supportsNativeFilePicker &&
                        onNativeFilePick != null
                    ) {
                        {
                            val target = state.pickerTarget ?: PickerTarget.Input
                            filePickerViewModel.onEvent(FilePickerEvent.Close)
                            if (backStack.lastOrNull() == FILE_PICKER_DESTINATION) {
                                backStack.removeLastOrNull()
                            }
                            coroutineScope.launch {
                                val dialogTitle = when (target) {
                                    PickerTarget.Input -> selectInputTitle
                                    PickerTarget.Output -> selectOutputTitle
                                }
                                val selected = onNativeFilePick(target, dialogTitle)
                                if (selected != null) {
                                    mainViewModel.onEvent(MainUiEvent.FileSelected(selected))
                                } else {
                                    mainViewModel.onEvent(MainUiEvent.DismissPicker)
                                }
                            }
                        }
                    } else {
                        null
                    }
                    FilePickerScreen(
                        state = pickerState,
                        effects = filePickerViewModel.effects,
                        onEvent = filePickerViewModel::onEvent,
                        onFileSelect = { path ->
                            mainViewModel.onEvent(MainUiEvent.FileSelected(path))
                            filePickerViewModel.onEvent(FilePickerEvent.Close)
                            backStack.removeLastOrNull()
                        },
                        onDismiss = dismissFilePicker,
                        onUseNativePicker = switchToNative
                    )
                }

                else -> error("Unknown navigation destination: $key")
            }
        }
    )

    if (pendingExitConfirmation && state.executionStatus == ExecutionUiStatus.Running) {
        AlertDialog(
            onDismissRequest = { pendingExitConfirmation = false },
            title = { Text(stringResource(Res.string.dialog_alert_title)) },
            text = { Text(stringResource(Res.string.ppending_operations_warning)) },
            confirmButton = {
                TextButton(onClick = onExit) {
                    Text(stringResource(Res.string.yes))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingExitConfirmation = false }) {
                    Text(stringResource(Res.string.no))
                }
            }
        )
    }

    if (state.rootStatus == RootUiStatus.Denied) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text(stringResource(Res.string.dialog_alert_title)) },
            text = { Text(stringResource(Res.string.root_not_found)) },
            confirmButton = {
                TextButton(onClick = onExit) {
                    Text(stringResource(Res.string.ok))
                }
            }
        )
    }

    ExecutionReviewDialog(state = state, onEvent = mainViewModel::onEvent)
}
