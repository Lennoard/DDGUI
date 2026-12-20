package com.androidvip.ddgui.presentation.main

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.androidvip.ddgui.shared.resources.Res
import com.androidvip.ddgui.shared.resources.checking_root
import com.androidvip.ddgui.shared.resources.elevation_cancelled
import com.androidvip.ddgui.shared.resources.error_invalid_block_size
import com.androidvip.ddgui.shared.resources.error_invalid_count
import com.androidvip.ddgui.shared.resources.error_invalid_input_null_char
import com.androidvip.ddgui.shared.resources.error_invalid_output_null_char
import com.androidvip.ddgui.shared.resources.error_invalid_request
import com.androidvip.ddgui.shared.resources.error_invalid_seek
import com.androidvip.ddgui.shared.resources.error_invalid_skip
import com.androidvip.ddgui.shared.resources.error_missing_input
import com.androidvip.ddgui.shared.resources.error_missing_output
import com.androidvip.ddgui.shared.resources.error_unsupported_block_size_suffix
import com.androidvip.ddgui.shared.resources.error_unsupported_conversion
import com.androidvip.ddgui.shared.resources.error_unsupported_input_flag
import com.androidvip.ddgui.shared.resources.error_unsupported_operand
import com.androidvip.ddgui.shared.resources.error_unsupported_output_flag
import com.androidvip.ddgui.shared.resources.executing
import com.androidvip.ddgui.shared.resources.failed
import com.androidvip.ddgui.shared.resources.finished
import com.androidvip.ddgui.shared.resources.new_operation
import com.androidvip.ddgui.shared.resources.retry
import com.androidvip.ddgui.shared.resources.root_not_found
import com.androidvip.ddgui.shared.resources.unexpected_error
import org.jetbrains.compose.resources.stringResource
import androidx.compose.runtime.remember

@Composable
internal fun ResultPanel(
    state: MainUiState,
    onReset: () -> Unit
) {
    val title = when (state.executionStatus) {
        ExecutionUiStatus.Running -> stringResource(Res.string.executing)
        ExecutionUiStatus.Succeeded -> stringResource(Res.string.finished)
        ExecutionUiStatus.Failed -> stringResource(Res.string.failed)
        ExecutionUiStatus.Idle -> return
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(title, style = MaterialTheme.typography.headlineMedium)
        if (state.executionStatus == ExecutionUiStatus.Running) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp)
            )
        }
        state.resultMessage?.let { message ->
            val implName = stringResource(state.capabilities.implementation.toLabelRes())
            val allowedSuffixes = remember(state.capabilities) {
                state.capabilities.supportedBlockSizeSuffixes.joinToString(", ")
            }
            val text = when (message) {
                ResultUiMessage.RootDenied -> stringResource(Res.string.root_not_found)
                ResultUiMessage.ElevationCancelled -> stringResource(Res.string.elevation_cancelled)
                ResultUiMessage.EmptyInput -> stringResource(Res.string.error_missing_input)
                ResultUiMessage.EmptyOutput -> stringResource(Res.string.error_missing_output)
                ResultUiMessage.InvalidInputNullChar ->
                    stringResource(Res.string.error_invalid_input_null_char)

                ResultUiMessage.InvalidOutputNullChar ->
                    stringResource(Res.string.error_invalid_output_null_char)

                ResultUiMessage.InvalidBlockSize ->
                    stringResource(Res.string.error_invalid_block_size)

                ResultUiMessage.UnsupportedBlockSizeSuffix ->
                    stringResource(
                        Res.string.error_unsupported_block_size_suffix,
                        implName,
                        allowedSuffixes
                    )

                ResultUiMessage.InvalidCount -> stringResource(Res.string.error_invalid_count)
                ResultUiMessage.InvalidSkip -> stringResource(Res.string.error_invalid_skip)
                ResultUiMessage.InvalidSeek -> stringResource(Res.string.error_invalid_seek)
                ResultUiMessage.UnsupportedOperand ->
                    stringResource(Res.string.error_unsupported_operand)

                ResultUiMessage.UnsupportedConversion ->
                    stringResource(Res.string.error_unsupported_conversion)

                ResultUiMessage.UnsupportedInputFlag ->
                    stringResource(Res.string.error_unsupported_input_flag)

                ResultUiMessage.UnsupportedOutputFlag ->
                    stringResource(Res.string.error_unsupported_output_flag)

                ResultUiMessage.InvalidRequest -> stringResource(Res.string.error_invalid_request)
                ResultUiMessage.UnexpectedFailure -> stringResource(Res.string.unexpected_error)
            }
            Text(
                text = text,
                modifier = Modifier.padding(top = 16.dp),
                color = MaterialTheme.colorScheme.error
            )
        }
        if (state.outputText.isNotEmpty()) {
            HorizontalDivider(Modifier.padding(vertical = 16.dp))
            SelectionContainer {
                Text(
                    text = state.outputText,
                    modifier = Modifier.fillMaxWidth(),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
        if (state.executionStatus != ExecutionUiStatus.Running) {
            TextButton(onClick = onReset, modifier = Modifier.padding(top = 16.dp)) {
                Text(stringResource(Res.string.new_operation))
            }
        }
    }
}

@Composable
internal fun LoadingPanel() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator()
            Text(
                stringResource(Res.string.checking_root),
                modifier = Modifier.padding(top = 12.dp)
            )
        }
    }
}

@Composable
internal fun RootFailurePanel(message: String?, onRetry: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = stringResource(Res.string.unexpected_error),
            color = MaterialTheme.colorScheme.error
        )
        if (!message.isNullOrBlank()) {
            Text(message, modifier = Modifier.padding(top = 8.dp))
        }
        Button(onClick = onRetry, modifier = Modifier.padding(top = 12.dp)) {
            Text(stringResource(Res.string.retry))
        }
    }
}
