package com.androidvip.ddgui.presentation.files

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.androidvip.ddgui.shared.resources.Res
import com.androidvip.ddgui.shared.resources.cancel
import com.androidvip.ddgui.shared.resources.create
import com.androidvip.ddgui.shared.resources.create_file_fail
import com.androidvip.ddgui.shared.resources.create_folder_fail
import com.androidvip.ddgui.shared.resources.failed
import com.androidvip.ddgui.shared.resources.new_file
import com.androidvip.ddgui.shared.resources.new_folder
import com.androidvip.ddgui.shared.resources.select_anyway
import com.androidvip.ddgui.shared.resources.special_entry_title
import com.androidvip.ddgui.shared.resources.special_entry_warning
import com.androidvip.ddgui.shared.resources.unexpected_error
import kotlinx.coroutines.flow.Flow
import org.jetbrains.compose.resources.stringResource

@Composable
fun FilePickerScreen(
    state: FilePickerUiState,
    effects: Flow<FilePickerEffect>,
    onEvent: (FilePickerEvent) -> Unit,
    onFileSelect: (String) -> Unit,
    onDismiss: () -> Unit,
    onUseNativePicker: (() -> Unit)? = null
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbarHostState = remember { SnackbarHostState() }
    val listingFailedMessage = stringResource(Res.string.failed)
    val createFileFailedMessage = stringResource(Res.string.create_file_fail)
    val createFolderFailedMessage = stringResource(Res.string.create_folder_fail)
    val unexpectedFailureMessage = stringResource(Res.string.unexpected_error)

    LaunchedEffect(
        effects,
        lifecycleOwner,
        listingFailedMessage,
        createFileFailedMessage,
        createFolderFailedMessage,
        unexpectedFailureMessage,
        onFileSelect
    ) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            effects.collect { effect ->
                when (effect) {
                    is FilePickerEffect.FileSelected -> onFileSelect(effect.path)
                    is FilePickerEffect.ShowMessage -> {
                        val message = when (effect.message) {
                            FilePickerMessage.ListingFailed -> listingFailedMessage
                            FilePickerMessage.CreateFileFailed -> createFileFailedMessage
                            FilePickerMessage.CreateFolderFailed -> createFolderFailedMessage
                            FilePickerMessage.UnexpectedFailure -> unexpectedFailureMessage
                        }
                        snackbarHostState.showSnackbar(message)
                    }
                }
            }
        }
    }

    FilePickerContent(
        state = state,
        snackbarHostState = snackbarHostState,
        onEvent = onEvent,
        onDismiss = onDismiss,
        onUseNativePicker = onUseNativePicker
    )

    state.newEntryType?.let { type ->
        AlertDialog(
            onDismissRequest = { onEvent(FilePickerEvent.DismissCreateEntry) },
            title = {
                Text(
                    stringResource(
                        if (type == NewEntryType.File) Res.string.new_file else Res.string.new_folder
                    )
                )
            },
            text = {
                OutlinedTextField(
                    value = state.newEntryName,
                    onValueChange = { onEvent(FilePickerEvent.NewEntryNameChanged(it)) },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (state.newEntryName.isNotBlank()) {
                            when (type) {
                                NewEntryType.File -> {
                                    onEvent(FilePickerEvent.CreateFile(state.newEntryName))
                                }

                                NewEntryType.Folder -> {
                                    onEvent(FilePickerEvent.CreateFolder(state.newEntryName))
                                }
                            }
                        }
                    },
                    enabled = state.newEntryName.isNotBlank()
                ) {
                    Text(stringResource(Res.string.create))
                }
            },
            dismissButton = {
                TextButton(onClick = { onEvent(FilePickerEvent.DismissCreateEntry) }) {
                    Text(stringResource(Res.string.cancel))
                }
            }
        )
    }

    state.pendingSpecialEntry?.let { entry ->
        AlertDialog(
            onDismissRequest = { onEvent(FilePickerEvent.CancelSelectSpecialEntry) },
            title = { Text(stringResource(Res.string.special_entry_title)) },
            text = {
                val warning = stringResource(Res.string.special_entry_warning)
                Text(
                    buildAnnotatedString {
                        withStyle(
                            SpanStyle(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold
                            )
                        ) {
                            append("\"${entry.path}\"")
                        }
                        append(" ")
                        append(warning)
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = { onEvent(FilePickerEvent.ConfirmSelectSpecialEntry) }) {
                    Text(stringResource(Res.string.select_anyway))
                }
            },
            dismissButton = {
                TextButton(onClick = { onEvent(FilePickerEvent.CancelSelectSpecialEntry) }) {
                    Text(stringResource(Res.string.cancel))
                }
            }
        )
    }
}
