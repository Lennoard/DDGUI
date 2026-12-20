package com.androidvip.ddgui.presentation.main

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.SoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.window.core.layout.WindowSizeClass
import com.androidvip.ddgui.domain.dd.DdConversion
import com.androidvip.ddgui.domain.dd.DdInputFlag
import com.androidvip.ddgui.domain.dd.DdOperand
import com.androidvip.ddgui.domain.dd.DdOutputFlag
import com.androidvip.ddgui.presentation.PlatformVerticalScrollbar
import com.androidvip.ddgui.shared.resources.Res
import com.androidvip.ddgui.shared.resources.advanced
import com.androidvip.ddgui.shared.resources.advanced_operands
import com.androidvip.ddgui.shared.resources.allow_unverified_bs_suffix
import com.androidvip.ddgui.shared.resources.allow_unverified_bs_suffix_note
import com.androidvip.ddgui.shared.resources.basic
import com.androidvip.ddgui.shared.resources.conversions
import com.androidvip.ddgui.shared.resources.error_invalid_block_size
import com.androidvip.ddgui.shared.resources.error_invalid_count
import com.androidvip.ddgui.shared.resources.error_invalid_seek
import com.androidvip.ddgui.shared.resources.error_invalid_skip
import com.androidvip.ddgui.shared.resources.error_unsupported_block_size_suffix
import com.androidvip.ddgui.shared.resources.error_unsupported_operand
import com.androidvip.ddgui.shared.resources.input
import com.androidvip.ddgui.shared.resources.input_flags
import com.androidvip.ddgui.shared.resources.operand_bs_hint
import com.androidvip.ddgui.shared.resources.operand_bs_label
import com.androidvip.ddgui.shared.resources.operand_count_label
import com.androidvip.ddgui.shared.resources.operand_ibs_label
import com.androidvip.ddgui.shared.resources.operand_non_negative_hint
import com.androidvip.ddgui.shared.resources.operand_obs_label
import com.androidvip.ddgui.shared.resources.operand_overridden_by_bs
import com.androidvip.ddgui.shared.resources.operand_seek_label
import com.androidvip.ddgui.shared.resources.operand_skip_label
import com.androidvip.ddgui.shared.resources.output
import com.androidvip.ddgui.shared.resources.output_flags
import com.androidvip.ddgui.shared.resources.path
import com.androidvip.ddgui.shared.resources.pick
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun MainForm(
    state: MainUiState,
    onEvent: (MainUiEvent) -> Unit
) {
    val outputFocusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val scrollState = rememberScrollState()
    val windowSizeClass = currentWindowAdaptiveInfoV2().windowSizeClass
    val expandedLayout = windowSizeClass.isWidthAtLeastBreakpoint(
        WindowSizeClass.WIDTH_DP_EXPANDED_LOWER_BOUND
    ) && windowSizeClass.isHeightAtLeastBreakpoint(
        WindowSizeClass.HEIGHT_DP_MEDIUM_LOWER_BOUND
    )
    val mediumLayout = !expandedLayout && windowSizeClass.isWidthAtLeastBreakpoint(
        WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND
    )
    val horizontalPadding = when {
        expandedLayout -> 32.dp
        mediumLayout -> 24.dp
        else -> 16.dp
    }
    val hasInputFlags = state.capabilities.supportedInputFlags.isNotEmpty()
    val hasOutputFlags = state.capabilities.supportedOutputFlags.isNotEmpty()
    val hasFlags = hasInputFlags || hasOutputFlags

    Box(Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 1200.dp)
                    .fillMaxWidth()
                    .padding(horizontal = horizontalPadding, vertical = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (state.executionReview != null && !state.showWarningDialog) {
                    ExecutionReviewCard(
                        review = state.executionReview,
                        onConfirm = { onEvent(MainUiEvent.ConfirmExecution) },
                        onCancel = { onEvent(MainUiEvent.CancelExecutionReview) }
                    )
                } else {
                    ModeSelectorRow(
                        advancedMode = state.advancedMode,
                        capabilities = state.capabilities,
                        onModeChange = { onEvent(MainUiEvent.AdvancedModeChanged(it)) }
                    )
                    when {
                        expandedLayout -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                InputPathCard(
                                    path = state.inputPath,
                                    onEvent = onEvent,
                                    outputFocusRequester = outputFocusRequester,
                                    modifier = Modifier.weight(1f)
                                )
                                OutputPathCard(
                                    path = state.outputPath,
                                    onEvent = onEvent,
                                    outputFocusRequester = outputFocusRequester,
                                    keyboardController = keyboardController,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            AnimatedVisibility(visible = state.advancedMode) {
                                AdvancedOperandsCard(
                                    state = state,
                                    onEvent = onEvent,
                                    columns = 3
                                )
                            }
                            if (state.advancedMode && hasFlags) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    ConversionCard(
                                        state = state,
                                        onEvent = onEvent,
                                        twoColumns = false,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        if (hasInputFlags) {
                                            InputFlagsCard(state = state, onEvent = onEvent)
                                        }
                                        if (hasOutputFlags) {
                                            OutputFlagsCard(state = state, onEvent = onEvent)
                                        }
                                    }
                                }
                            } else {
                                ConversionCard(
                                    state = state,
                                    onEvent = onEvent,
                                    twoColumns = true
                                )
                            }
                        }

                        mediumLayout -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                InputPathCard(
                                    path = state.inputPath,
                                    onEvent = onEvent,
                                    outputFocusRequester = outputFocusRequester,
                                    modifier = Modifier.weight(1f)
                                )
                                OutputPathCard(
                                    path = state.outputPath,
                                    onEvent = onEvent,
                                    outputFocusRequester = outputFocusRequester,
                                    keyboardController = keyboardController,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            AnimatedVisibility(visible = state.advancedMode) {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    AdvancedOperandsCard(
                                        state = state,
                                        onEvent = onEvent,
                                        columns = 2
                                    )
                                    if (hasInputFlags && hasOutputFlags) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(IntrinsicSize.Max),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            InputFlagsCard(
                                                state = state,
                                                onEvent = onEvent,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .fillMaxHeight()
                                            )
                                            OutputFlagsCard(
                                                state = state,
                                                onEvent = onEvent,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .fillMaxHeight()
                                            )
                                        }
                                    } else {
                                        if (hasInputFlags) {
                                            InputFlagsCard(state = state, onEvent = onEvent)
                                        }
                                        if (hasOutputFlags) {
                                            OutputFlagsCard(state = state, onEvent = onEvent)
                                        }
                                    }
                                }
                            }
                            ConversionCard(state = state, onEvent = onEvent, twoColumns = true)
                        }

                        else -> {
                            InputPathCard(state.inputPath, onEvent, outputFocusRequester)
                            OutputPathCard(
                                state.outputPath,
                                onEvent,
                                outputFocusRequester,
                                keyboardController
                            )
                            AnimatedVisibility(visible = state.advancedMode) {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    AdvancedOperandsCard(
                                        state = state,
                                        onEvent = onEvent,
                                        columns = 1
                                    )
                                    if (hasInputFlags) {
                                        InputFlagsCard(state = state, onEvent = onEvent)
                                    }
                                    if (hasOutputFlags) {
                                        OutputFlagsCard(state = state, onEvent = onEvent)
                                    }
                                }
                            }
                            ConversionCard(state = state, onEvent = onEvent, twoColumns = false)
                        }
                    }
                    Spacer(Modifier.height(72.dp))
                }
            }
        }
        PlatformVerticalScrollbar(
            scrollState = scrollState,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
        )
    }
}

@Composable
private fun ModeSelectorRow(
    advancedMode: Boolean,
    capabilities: DdCapabilitiesUiModel,
    onModeChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        SingleChoiceSegmentedButtonRow {
            SegmentedButton(
                selected = !advancedMode,
                onClick = { onModeChange(false) },
                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
            ) {
                Text(stringResource(Res.string.basic))
            }
            SegmentedButton(
                selected = advancedMode,
                onClick = { onModeChange(true) },
                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
            ) {
                Text(stringResource(Res.string.advanced))
            }
        }
        Surface(
            color = MaterialTheme.colorScheme.secondaryContainer,
            shape = MaterialTheme.shapes.small
        ) {
            Text(
                text = stringResource(capabilities.implementation.toLabelRes()),
                style = MaterialTheme.typography.labelMedium,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
private fun AdvancedOperandsCard(
    state: MainUiState,
    onEvent: (MainUiEvent) -> Unit,
    columns: Int,
    modifier: Modifier = Modifier
) {
    val supportedOperands = state.capabilities.supportedOperands
    val implLabel = stringResource(state.capabilities.implementation.toLabelRes())
    val suffixList = remember(state.capabilities) {
        state.capabilities.supportedBlockSizeSuffixes.joinToString(", ")
    }
    val splitBlockSizesEnabled = state.blockSize.isBlank()
    val showOverrideOption = state.allowUnverifiedBlockSizeSuffix ||
        state.blockSizeError == OperandValidationUiError.UnsupportedBlockSizeSuffix ||
        state.inputBlockSizeError == OperandValidationUiError.UnsupportedBlockSizeSuffix ||
        state.outputBlockSizeError == OperandValidationUiError.UnsupportedBlockSizeSuffix

    Card(modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(Res.string.advanced_operands),
                style = MaterialTheme.typography.titleMedium
            )

            val showBs = DdOperand.BLOCK_SIZE in supportedOperands
            val showIbs = DdOperand.INPUT_BLOCK_SIZE in supportedOperands
            val showObs = DdOperand.OUTPUT_BLOCK_SIZE in supportedOperands
            val showCount = DdOperand.COUNT in supportedOperands
            val showSkip = DdOperand.SKIP in supportedOperands
            val showSeek = DdOperand.SEEK in supportedOperands

            when {
                columns >= 3 && (showIbs || showObs) -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (showBs) {
                            BlockSizeField(
                                label = stringResource(Res.string.operand_bs_label),
                                value = state.blockSize,
                                onValueChange = { onEvent(MainUiEvent.BlockSizeChanged(it)) },
                                error = state.blockSizeError,
                                implLabel = implLabel,
                                suffixList = suffixList,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (showIbs) {
                            BlockSizeField(
                                label = stringResource(Res.string.operand_ibs_label),
                                value = state.inputBlockSize,
                                onValueChange = {
                                    onEvent(MainUiEvent.InputBlockSizeChanged(it))
                                },
                                error = state.inputBlockSizeError,
                                implLabel = implLabel,
                                suffixList = suffixList,
                                enabled = splitBlockSizesEnabled,
                                disabledHint = stringResource(Res.string.operand_overridden_by_bs),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (showObs) {
                            BlockSizeField(
                                label = stringResource(Res.string.operand_obs_label),
                                value = state.outputBlockSize,
                                onValueChange = {
                                    onEvent(MainUiEvent.OutputBlockSizeChanged(it))
                                },
                                error = state.outputBlockSizeError,
                                implLabel = implLabel,
                                suffixList = suffixList,
                                enabled = splitBlockSizesEnabled,
                                disabledHint = stringResource(Res.string.operand_overridden_by_bs),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    if (showCount || showSkip || showSeek) {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (showCount) {
                                NumericOperandField(
                                    label = stringResource(Res.string.operand_count_label),
                                    value = state.count,
                                    onValueChange = { onEvent(MainUiEvent.CountChanged(it)) },
                                    error = state.countError,
                                    invalidErrorText = stringResource(Res.string.error_invalid_count),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (showSkip) {
                                NumericOperandField(
                                    label = stringResource(Res.string.operand_skip_label),
                                    value = state.skip,
                                    onValueChange = { onEvent(MainUiEvent.SkipChanged(it)) },
                                    error = state.skipError,
                                    invalidErrorText = stringResource(Res.string.error_invalid_skip),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (showSeek) {
                                NumericOperandField(
                                    label = stringResource(Res.string.operand_seek_label),
                                    value = state.seek,
                                    onValueChange = { onEvent(MainUiEvent.SeekChanged(it)) },
                                    error = state.seekError,
                                    invalidErrorText = stringResource(Res.string.error_invalid_seek),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                columns >= 2 -> {
                    if (showBs || showCount) {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (showBs) {
                                BlockSizeField(
                                    label = stringResource(Res.string.operand_bs_label),
                                    value = state.blockSize,
                                    onValueChange = { onEvent(MainUiEvent.BlockSizeChanged(it)) },
                                    error = state.blockSizeError,
                                    implLabel = implLabel,
                                    suffixList = suffixList,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (showCount) {
                                NumericOperandField(
                                    label = stringResource(Res.string.operand_count_label),
                                    value = state.count,
                                    onValueChange = { onEvent(MainUiEvent.CountChanged(it)) },
                                    error = state.countError,
                                    invalidErrorText = stringResource(Res.string.error_invalid_count),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                    if (showIbs || showObs) {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (showIbs) {
                                BlockSizeField(
                                    label = stringResource(Res.string.operand_ibs_label),
                                    value = state.inputBlockSize,
                                    onValueChange = {
                                        onEvent(MainUiEvent.InputBlockSizeChanged(it))
                                    },
                                    error = state.inputBlockSizeError,
                                    implLabel = implLabel,
                                    suffixList = suffixList,
                                    enabled = splitBlockSizesEnabled,
                                    disabledHint = stringResource(Res.string.operand_overridden_by_bs),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (showObs) {
                                BlockSizeField(
                                    label = stringResource(Res.string.operand_obs_label),
                                    value = state.outputBlockSize,
                                    onValueChange = {
                                        onEvent(MainUiEvent.OutputBlockSizeChanged(it))
                                    },
                                    error = state.outputBlockSizeError,
                                    implLabel = implLabel,
                                    suffixList = suffixList,
                                    enabled = splitBlockSizesEnabled,
                                    disabledHint = stringResource(Res.string.operand_overridden_by_bs),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                    if (showSkip || showSeek) {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (showSkip) {
                                NumericOperandField(
                                    label = stringResource(Res.string.operand_skip_label),
                                    value = state.skip,
                                    onValueChange = { onEvent(MainUiEvent.SkipChanged(it)) },
                                    error = state.skipError,
                                    invalidErrorText = stringResource(Res.string.error_invalid_skip),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (showSeek) {
                                NumericOperandField(
                                    label = stringResource(Res.string.operand_seek_label),
                                    value = state.seek,
                                    onValueChange = { onEvent(MainUiEvent.SeekChanged(it)) },
                                    error = state.seekError,
                                    invalidErrorText = stringResource(Res.string.error_invalid_seek),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                else -> {
                    if (showBs) {
                        BlockSizeField(
                            label = stringResource(Res.string.operand_bs_label),
                            value = state.blockSize,
                            onValueChange = { onEvent(MainUiEvent.BlockSizeChanged(it)) },
                            error = state.blockSizeError,
                            implLabel = implLabel,
                            suffixList = suffixList,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (showIbs) {
                        BlockSizeField(
                            label = stringResource(Res.string.operand_ibs_label),
                            value = state.inputBlockSize,
                            onValueChange = { onEvent(MainUiEvent.InputBlockSizeChanged(it)) },
                            error = state.inputBlockSizeError,
                            implLabel = implLabel,
                            suffixList = suffixList,
                            enabled = splitBlockSizesEnabled,
                            disabledHint = stringResource(Res.string.operand_overridden_by_bs),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (showObs) {
                        BlockSizeField(
                            label = stringResource(Res.string.operand_obs_label),
                            value = state.outputBlockSize,
                            onValueChange = { onEvent(MainUiEvent.OutputBlockSizeChanged(it)) },
                            error = state.outputBlockSizeError,
                            implLabel = implLabel,
                            suffixList = suffixList,
                            enabled = splitBlockSizesEnabled,
                            disabledHint = stringResource(Res.string.operand_overridden_by_bs),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (showCount) {
                        NumericOperandField(
                            label = stringResource(Res.string.operand_count_label),
                            value = state.count,
                            onValueChange = { onEvent(MainUiEvent.CountChanged(it)) },
                            error = state.countError,
                            invalidErrorText = stringResource(Res.string.error_invalid_count),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (showSkip) {
                        NumericOperandField(
                            label = stringResource(Res.string.operand_skip_label),
                            value = state.skip,
                            onValueChange = { onEvent(MainUiEvent.SkipChanged(it)) },
                            error = state.skipError,
                            invalidErrorText = stringResource(Res.string.error_invalid_skip),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (showSeek) {
                        NumericOperandField(
                            label = stringResource(Res.string.operand_seek_label),
                            value = state.seek,
                            onValueChange = { onEvent(MainUiEvent.SeekChanged(it)) },
                            error = state.seekError,
                            invalidErrorText = stringResource(Res.string.error_invalid_seek),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            AnimatedVisibility(visible = showOverrideOption) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .toggleable(
                            value = state.allowUnverifiedBlockSizeSuffix,
                            role = Role.Checkbox,
                            onValueChange = {
                                onEvent(MainUiEvent.AllowUnverifiedBlockSizeSuffixChanged(it))
                            }
                        )
                        .padding(vertical = 4.dp)
                        .semantics(mergeDescendants = true) {},
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = state.allowUnverifiedBlockSizeSuffix,
                        onCheckedChange = null
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(Res.string.allow_unverified_bs_suffix),
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = stringResource(Res.string.allow_unverified_bs_suffix_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BlockSizeField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    error: OperandValidationUiError?,
    implLabel: String,
    suffixList: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    disabledHint: String? = null
) {
    val supportingText = if (!enabled && disabledHint != null) {
        disabledHint
    } else {
        when (error) {
            OperandValidationUiError.InvalidBlockSize ->
                stringResource(Res.string.error_invalid_block_size)

            OperandValidationUiError.UnsupportedBlockSizeSuffix ->
                stringResource(Res.string.error_unsupported_block_size_suffix, implLabel, suffixList)

            OperandValidationUiError.UnsupportedOperand ->
                stringResource(Res.string.error_unsupported_operand)

            OperandValidationUiError.InvalidNumber ->
                stringResource(Res.string.error_invalid_block_size)

            null -> stringResource(Res.string.operand_bs_hint, suffixList)
        }
    }

    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        enabled = enabled,
        label = { Text(label) },
        supportingText = { Text(supportingText) },
        isError = enabled && error != null,
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Ascii,
            imeAction = ImeAction.Next
        )
    )
}

@Composable
private fun NumericOperandField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    error: OperandValidationUiError?,
    invalidErrorText: String,
    modifier: Modifier = Modifier
) {
    val supportingText = when (error) {
        OperandValidationUiError.UnsupportedOperand ->
            stringResource(Res.string.error_unsupported_operand)

        null -> stringResource(Res.string.operand_non_negative_hint)
        else -> invalidErrorText
    }

    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        label = { Text(label) },
        supportingText = { Text(supportingText) },
        isError = error != null,
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Number,
            imeAction = ImeAction.Next
        )
    )
}

@Composable
private fun InputFlagsCard(
    state: MainUiState,
    onEvent: (MainUiEvent) -> Unit,
    modifier: Modifier = Modifier
) {
    val visibleFlags = remember(state.capabilities) {
        DdInputFlag.entries.filter { it in state.capabilities.supportedInputFlags }
    }
    Card(modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(top = 16.dp, bottom = 8.dp)) {
            Text(
                text = stringResource(Res.string.input_flags),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp)
            )
            visibleFlags.forEach { flag ->
                OptionCheckRow(
                    name = flag.argument,
                    description = stringResource(flag.toLabelRes()),
                    checked = flag in state.selectedInputFlags,
                    onCheckedChange = { onEvent(MainUiEvent.InputFlagChanged(flag, it)) }
                )
            }
        }
    }
}

@Composable
private fun OutputFlagsCard(
    state: MainUiState,
    onEvent: (MainUiEvent) -> Unit,
    modifier: Modifier = Modifier
) {
    val visibleFlags = remember(state.capabilities) {
        DdOutputFlag.entries.filter { it in state.capabilities.supportedOutputFlags }
    }
    Card(modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(top = 16.dp, bottom = 8.dp)) {
            Text(
                text = stringResource(Res.string.output_flags),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp)
            )
            visibleFlags.forEach { flag ->
                OptionCheckRow(
                    name = flag.argument,
                    description = stringResource(flag.toLabelRes()),
                    checked = flag in state.selectedOutputFlags,
                    onCheckedChange = { onEvent(MainUiEvent.OutputFlagChanged(flag, it)) }
                )
            }
        }
    }
}

@Composable
private fun InputPathCard(
    path: String,
    onEvent: (MainUiEvent) -> Unit,
    outputFocusRequester: FocusRequester,
    modifier: Modifier = Modifier
) {
    PathCard(
        title = stringResource(Res.string.input),
        value = path,
        onValueChange = { onEvent(MainUiEvent.InputChanged(it)) },
        onPick = { onEvent(MainUiEvent.OpenPicker(PickerTarget.Input)) },
        modifier = modifier,
        imeAction = ImeAction.Next,
        onImeAction = { outputFocusRequester.requestFocus() }
    )
}

@Composable
private fun OutputPathCard(
    path: String,
    onEvent: (MainUiEvent) -> Unit,
    outputFocusRequester: FocusRequester,
    keyboardController: SoftwareKeyboardController?,
    modifier: Modifier = Modifier
) {
    PathCard(
        title = stringResource(Res.string.output),
        value = path,
        onValueChange = { onEvent(MainUiEvent.OutputChanged(it)) },
        onPick = { onEvent(MainUiEvent.OpenPicker(PickerTarget.Output)) },
        modifier = modifier,
        imeAction = ImeAction.Done,
        focusRequester = outputFocusRequester,
        onImeAction = { keyboardController?.hide() }
    )
}

@Composable
private fun ConversionCard(
    state: MainUiState,
    onEvent: (MainUiEvent) -> Unit,
    twoColumns: Boolean,
    modifier: Modifier = Modifier
) {
    val visibleConversions = remember(state.capabilities) {
        DdConversion.entries.filter { it in state.capabilities.supportedConversions }
    }
    Card(modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(top = 16.dp, bottom = 8.dp)) {
            Text(
                text = stringResource(Res.string.conversions),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp)
            )
            if (twoColumns) {
                val midpoint = (visibleConversions.size + 1) / 2
                val firstColumn = visibleConversions.subList(0, midpoint)
                val secondColumn = visibleConversions.subList(midpoint, visibleConversions.size)
                Row(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.weight(1f)) {
                        firstColumn.forEach { conversion ->
                            OptionCheckRow(
                                name = conversion.argument,
                                description = stringResource(conversion.toLabelRes()),
                                checked = conversion in state.selectedConversions,
                                onCheckedChange = {
                                    onEvent(MainUiEvent.ConversionChanged(conversion, it))
                                }
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        secondColumn.forEach { conversion ->
                            OptionCheckRow(
                                name = conversion.argument,
                                description = stringResource(conversion.toLabelRes()),
                                checked = conversion in state.selectedConversions,
                                onCheckedChange = {
                                    onEvent(MainUiEvent.ConversionChanged(conversion, it))
                                }
                            )
                        }
                    }
                }
            } else {
                visibleConversions.forEach { conversion ->
                    OptionCheckRow(
                        name = conversion.argument,
                        description = stringResource(conversion.toLabelRes()),
                        checked = conversion in state.selectedConversions,
                        onCheckedChange = {
                            onEvent(MainUiEvent.ConversionChanged(conversion, it))
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun PathCard(
    title: String,
    value: String,
    onValueChange: (String) -> Unit,
    onPick: () -> Unit,
    imeAction: ImeAction,
    onImeAction: () -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null
) {
    Card(modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge
            )
            OutlinedTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        focusRequester?.let { Modifier.focusRequester(it) } ?: Modifier
                    ),
                label = { Text(stringResource(Res.string.path)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Uri,
                    imeAction = imeAction
                ),
                keyboardActions = KeyboardActions(
                    onNext = { onImeAction() },
                    onDone = { onImeAction() }
                )
            )
            Button(onClick = onPick, modifier = Modifier.align(Alignment.End)) {
                Text(stringResource(Res.string.pick))
            }
        }
    }
}

@Composable
private fun OptionCheckRow(
    name: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true
) {
    val titleColor = if (enabled) {
        MaterialTheme.colorScheme.onSurface
    } else {
        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
    }
    val descriptionColor = if (enabled) {
        MaterialTheme.colorScheme.onSurfaceVariant
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Checkbox,
                onValueChange = onCheckedChange
            )
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = checked, onCheckedChange = null, enabled = enabled)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = name,
                style = MaterialTheme.typography.titleSmall,
                fontFamily = FontFamily.Monospace,
                color = titleColor
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = descriptionColor
            )
        }
    }
}
