package com.androidvip.ddgui.presentation.main

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.androidvip.ddgui.shared.resources.Res
import com.androidvip.ddgui.shared.resources.cancel
import com.androidvip.ddgui.shared.resources.confirm_write
import com.androidvip.ddgui.shared.resources.destructive_review_title
import com.androidvip.ddgui.shared.resources.destructive_review_warning
import com.androidvip.ddgui.shared.resources.review_conversions
import com.androidvip.ddgui.shared.resources.review_destination
import com.androidvip.ddgui.shared.resources.review_input_flags
import com.androidvip.ddgui.shared.resources.review_no_conversions
import com.androidvip.ddgui.shared.resources.review_operands
import com.androidvip.ddgui.shared.resources.review_output_flags
import com.androidvip.ddgui.shared.resources.review_source
import com.androidvip.ddgui.shared.resources.review_unverified_bs_suffix_note
import com.androidvip.ddgui.shared.resources.show_write_warning
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun ExecutionReviewDialog(
    state: MainUiState,
    onEvent: (MainUiEvent) -> Unit
) {
    val executionReview = state.executionReview
    if (executionReview != null && state.showWarningDialog) {
        AlertDialog(
            onDismissRequest = {
                onEvent(MainUiEvent.CancelExecutionReview)
            },
            title = { Text(stringResource(Res.string.destructive_review_title)) },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ExecutionReviewDetails(executionReview)
                    WarningDialogPreference(
                        checked = state.showWarningDialog,
                        onCheckedChange = {
                            onEvent(MainUiEvent.WarningDialogChanged(it))
                        }
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { onEvent(MainUiEvent.ConfirmExecution) }) {
                    Text(stringResource(Res.string.confirm_write))
                }
            },
            dismissButton = {
                TextButton(onClick = { onEvent(MainUiEvent.CancelExecutionReview) }) {
                    Text(stringResource(Res.string.cancel))
                }
            }
        )
    }
}

@Composable
internal fun ExecutionReviewCard(
    review: ExecutionReviewUiModel,
    onConfirm: () -> Unit,
    onCancel: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = stringResource(Res.string.destructive_review_title),
                style = MaterialTheme.typography.headlineSmall
            )
            ExecutionReviewDetails(review)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onCancel) {
                    Text(stringResource(Res.string.cancel))
                }
                Button(onClick = onConfirm) {
                    Text(stringResource(Res.string.confirm_write))
                }
            }
        }
    }
}

@Composable
private fun ExecutionReviewDetails(review: ExecutionReviewUiModel) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(Res.string.destructive_review_warning),
            color = MaterialTheme.colorScheme.error
        )
        ReviewPath(stringResource(Res.string.review_source), review.inputPath)
        ReviewPath(stringResource(Res.string.review_destination), review.outputPath)

        HorizontalDivider(modifier = Modifier.fillMaxWidth())

        val operands = buildList {
            review.blockSize?.let { add("bs=$it") }
            review.inputBlockSize?.let { add("ibs=$it") }
            review.outputBlockSize?.let { add("obs=$it") }
            review.count?.let { add("count=$it") }
            review.skip?.let { add("skip=$it") }
            review.seek?.let { add("seek=$it") }
        }
        val hasBlockSizeOperand = review.blockSize != null ||
            review.inputBlockSize != null ||
            review.outputBlockSize != null
        if (operands.isNotEmpty()) {
            Text(
                text = stringResource(Res.string.review_operands),
                style = MaterialTheme.typography.titleSmall
            )
            SelectionContainer {
                Text(
                    text = operands.joinToString("  "),
                    style = MaterialTheme.typography.bodyMedium,
                    fontFamily = FontFamily.Monospace
                )
            }
            if (review.allowUnverifiedBlockSizeSuffix && hasBlockSizeOperand) {
                Text(
                    text = stringResource(Res.string.review_unverified_bs_suffix_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }

        Text(
            text = stringResource(Res.string.review_conversions),
            style = MaterialTheme.typography.titleSmall
        )
        if (review.conversions.isEmpty()) {
            Text(stringResource(Res.string.review_no_conversions))
        } else {
            SelectionContainer {
                Text(
                    text = review.conversions.joinToString(", ") { it.argument },
                    style = MaterialTheme.typography.bodyMedium,
                    fontFamily = FontFamily.Monospace
                )
            }
        }

        if (review.inputFlags.isNotEmpty()) {
            Text(
                text = stringResource(Res.string.review_input_flags),
                style = MaterialTheme.typography.titleSmall
            )
            SelectionContainer {
                Text(
                    text = review.inputFlags.joinToString(", ") { it.argument },
                    style = MaterialTheme.typography.bodyMedium,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
        if (review.outputFlags.isNotEmpty()) {
            Text(
                text = stringResource(Res.string.review_output_flags),
                style = MaterialTheme.typography.titleSmall
            )
            SelectionContainer {
                Text(
                    text = review.outputFlags.joinToString(", ") { it.argument },
                    style = MaterialTheme.typography.bodyMedium,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
    }
}

@Composable
private fun ReviewPath(label: String, path: String) {
    Column {
        Text(label, style = MaterialTheme.typography.titleSmall)
        SelectionContainer {
            Text(path, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun WarningDialogPreference(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(
                value = checked,
                role = Role.Checkbox,
                onValueChange = onCheckedChange
            ),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        Text(
            text = stringResource(Res.string.show_write_warning),
            modifier = Modifier.weight(1f)
        )
    }
}
