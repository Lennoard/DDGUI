package com.androidvip.ddgui.presentation.main

import androidx.compose.runtime.Immutable
import com.androidvip.ddgui.domain.dd.DdCapabilities
import com.androidvip.ddgui.domain.dd.DdConversion
import com.androidvip.ddgui.domain.dd.DdImplementation
import com.androidvip.ddgui.domain.dd.DdInputFlag
import com.androidvip.ddgui.domain.dd.DdOperand
import com.androidvip.ddgui.domain.dd.DdOutputFlag
import com.androidvip.ddgui.domain.dd.DdRequest
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.collections.immutable.toPersistentSet

@Immutable
data class DdCapabilitiesUiModel(
    val implementation: DdImplementation = DdImplementation.UNKNOWN,
    val supportedOperands: ImmutableSet<DdOperand> = DdOperand.entries.toPersistentSet(),
    val supportedConversions: ImmutableSet<DdConversion> = DdCapabilities.CONSERVATIVE_UNKNOWN
        .supportedConversions.toPersistentSet(),
    val supportedInputFlags: ImmutableSet<DdInputFlag> = persistentSetOf(),
    val supportedOutputFlags: ImmutableSet<DdOutputFlag> = persistentSetOf(),
    val supportedBlockSizeSuffixes: ImmutableList<String> = persistentListOf("b", "k")
)

enum class OperandValidationUiError {
    InvalidBlockSize,
    UnsupportedBlockSizeSuffix,
    InvalidNumber,
    UnsupportedOperand
}

@Immutable
data class MainUiState(
    val rootStatus: RootUiStatus = RootUiStatus.Checking,
    val rootErrorMessage: String? = null,
    val inputPath: String = "",
    val outputPath: String = "",
    val advancedMode: Boolean = false,
    val blockSize: String = "",
    val inputBlockSize: String = "",
    val outputBlockSize: String = "",
    val count: String = "",
    val skip: String = "",
    val seek: String = "",
    val allowUnverifiedBlockSizeSuffix: Boolean = false,
    val blockSizeError: OperandValidationUiError? = null,
    val inputBlockSizeError: OperandValidationUiError? = null,
    val outputBlockSizeError: OperandValidationUiError? = null,
    val countError: OperandValidationUiError? = null,
    val skipError: OperandValidationUiError? = null,
    val seekError: OperandValidationUiError? = null,
    val capabilities: DdCapabilitiesUiModel = DdCapabilitiesUiModel(),
    val selectedConversions: ImmutableSet<DdConversion> = persistentSetOf(),
    val selectedInputFlags: ImmutableSet<DdInputFlag> = persistentSetOf(),
    val selectedOutputFlags: ImmutableSet<DdOutputFlag> = persistentSetOf(),
    val executionStatus: ExecutionUiStatus = ExecutionUiStatus.Idle,
    val resultMessage: ResultUiMessage? = null,
    val outputText: String = "",
    val pickerTarget: PickerTarget? = null,
    val executionReview: ExecutionReviewUiModel? = null,
    val showWarningDialog: Boolean = true,
    val supportsNativeFilePicker: Boolean = false,
    val useNativeFilePicker: Boolean = false
)

@Immutable
data class ExecutionReviewUiModel(
    val inputPath: String,
    val outputPath: String,
    val conversions: ImmutableList<DdConversion>,
    val blockSize: String? = null,
    val inputBlockSize: String? = null,
    val outputBlockSize: String? = null,
    val count: String? = null,
    val skip: String? = null,
    val seek: String? = null,
    val inputFlags: ImmutableList<DdInputFlag> = persistentListOf(),
    val outputFlags: ImmutableList<DdOutputFlag> = persistentListOf(),
    val allowUnverifiedBlockSizeSuffix: Boolean = false
)

enum class RootUiStatus {
    Checking,
    Ready,
    Denied,
    Failed
}

enum class ExecutionUiStatus {
    Idle,
    Running,
    Succeeded,
    Failed
}

enum class ResultUiMessage {
    RootDenied,
    ElevationCancelled,
    EmptyInput,
    EmptyOutput,
    InvalidInputNullChar,
    InvalidOutputNullChar,
    InvalidBlockSize,
    UnsupportedBlockSizeSuffix,
    InvalidCount,
    InvalidSkip,
    InvalidSeek,
    UnsupportedOperand,
    UnsupportedConversion,
    UnsupportedInputFlag,
    UnsupportedOutputFlag,
    InvalidRequest,
    UnexpectedFailure
}

enum class PickerTarget {
    Input,
    Output
}

enum class MainUiMessage {
    MissingInput,
    MissingOutput,
    SettingsUnavailable
}

@Immutable
sealed interface MainUiEffect {
    data class ShowMessage(val message: MainUiMessage) : MainUiEffect
    data object NavigateToSettings : MainUiEffect
}

@Immutable
sealed interface MainUiEvent {
    data class InputChanged(val path: String) : MainUiEvent
    data class OutputChanged(val path: String) : MainUiEvent
    data class AdvancedModeChanged(val enabled: Boolean) : MainUiEvent
    data class BlockSizeChanged(val value: String) : MainUiEvent
    data class InputBlockSizeChanged(val value: String) : MainUiEvent
    data class OutputBlockSizeChanged(val value: String) : MainUiEvent
    data class AllowUnverifiedBlockSizeSuffixChanged(val allowed: Boolean) : MainUiEvent
    data class CountChanged(val value: String) : MainUiEvent
    data class SkipChanged(val value: String) : MainUiEvent
    data class SeekChanged(val value: String) : MainUiEvent
    data class ConversionChanged(
        val conversion: DdConversion,
        val enabled: Boolean
    ) : MainUiEvent

    data class InputFlagChanged(
        val flag: DdInputFlag,
        val enabled: Boolean
    ) : MainUiEvent

    data class OutputFlagChanged(
        val flag: DdOutputFlag,
        val enabled: Boolean
    ) : MainUiEvent

    data class OpenPicker(val target: PickerTarget) : MainUiEvent
    data object DismissPicker : MainUiEvent
    data class FileSelected(val path: String) : MainUiEvent
    data object Execute : MainUiEvent
    data object ConfirmExecution : MainUiEvent
    data object CancelExecutionReview : MainUiEvent
    data object OpenSettings : MainUiEvent
    data class WarningDialogChanged(val enabled: Boolean) : MainUiEvent
    data class NativeFilePickerChanged(val enabled: Boolean) : MainUiEvent
    data object ResetAfterExecution : MainUiEvent
    data object CheckRootAccess : MainUiEvent
}

fun DdCapabilities.toUiModel(): DdCapabilitiesUiModel = DdCapabilitiesUiModel(
    implementation = implementation,
    supportedOperands = supportedOperands.toPersistentSet(),
    supportedConversions = supportedConversions.toPersistentSet(),
    supportedInputFlags = supportedInputFlags.toPersistentSet(),
    supportedOutputFlags = supportedOutputFlags.toPersistentSet(),
    supportedBlockSizeSuffixes = supportedBlockSizeSuffixes.toPersistentList()
)

fun MainUiState.toDdRequest(): DdRequest {
    val effectiveBlockSize = if (advancedMode) blockSize.trim().takeIf { it.isNotEmpty() } else null
    val includeSplitBlockSizes = advancedMode && effectiveBlockSize == null
    return DdRequest(
        inputPath = inputPath.trim(),
        outputPath = outputPath.trim(),
        conversions = DdConversion.entries.filter { it in selectedConversions },
        blockSize = effectiveBlockSize,
        inputBlockSize = if (includeSplitBlockSizes) {
            inputBlockSize.trim().takeIf { it.isNotEmpty() }
        } else {
            null
        },
        outputBlockSize = if (includeSplitBlockSizes) {
            outputBlockSize.trim().takeIf { it.isNotEmpty() }
        } else {
            null
        },
        count = if (advancedMode) count.trim().takeIf { it.isNotEmpty() } else null,
        skip = if (advancedMode) skip.trim().takeIf { it.isNotEmpty() } else null,
        seek = if (advancedMode) seek.trim().takeIf { it.isNotEmpty() } else null,
        inputFlags = if (advancedMode) {
            DdInputFlag.entries.filter { it in selectedInputFlags }
        } else {
            emptyList()
        },
        outputFlags = if (advancedMode) {
            DdOutputFlag.entries.filter { it in selectedOutputFlags }
        } else {
            emptyList()
        },
        allowUnverifiedBlockSizeSuffix = advancedMode && allowUnverifiedBlockSizeSuffix
    )
}

fun DdRequest.toExecutionReviewUiModel(): ExecutionReviewUiModel =
    ExecutionReviewUiModel(
        inputPath = inputPath,
        outputPath = outputPath,
        conversions = conversions.toPersistentList(),
        blockSize = blockSize,
        inputBlockSize = inputBlockSize,
        outputBlockSize = outputBlockSize,
        count = count,
        skip = skip,
        seek = seek,
        inputFlags = inputFlags.toPersistentList(),
        outputFlags = outputFlags.toPersistentList(),
        allowUnverifiedBlockSizeSuffix = allowUnverifiedBlockSizeSuffix
    )
