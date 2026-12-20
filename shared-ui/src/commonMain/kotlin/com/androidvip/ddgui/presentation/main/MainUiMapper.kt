package com.androidvip.ddgui.presentation.main

import androidx.compose.runtime.Immutable
import com.androidvip.ddgui.domain.dd.DdConversion
import com.androidvip.ddgui.domain.dd.DdExecutionResult
import com.androidvip.ddgui.domain.dd.DdImplementation
import com.androidvip.ddgui.domain.dd.DdInputFlag
import com.androidvip.ddgui.domain.dd.DdOutputFlag
import com.androidvip.ddgui.domain.dd.DdValidationError
import com.androidvip.ddgui.domain.dd.RootAccess
import com.androidvip.ddgui.shared.resources.Res
import com.androidvip.ddgui.shared.resources.conversionFsync
import com.androidvip.ddgui.shared.resources.conversionSwab
import com.androidvip.ddgui.shared.resources.conversion_excl
import com.androidvip.ddgui.shared.resources.conversion_fdatasync
import com.androidvip.ddgui.shared.resources.conversion_no_error
import com.androidvip.ddgui.shared.resources.conversion_no_truncate
import com.androidvip.ddgui.shared.resources.conversion_nocreat
import com.androidvip.ddgui.shared.resources.conversion_sparse
import com.androidvip.ddgui.shared.resources.conversion_sync
import com.androidvip.ddgui.shared.resources.dd_impl_busybox
import com.androidvip.ddgui.shared.resources.dd_impl_gnu
import com.androidvip.ddgui.shared.resources.dd_impl_toybox
import com.androidvip.ddgui.shared.resources.dd_impl_unknown
import com.androidvip.ddgui.shared.resources.iflag_count_bytes
import com.androidvip.ddgui.shared.resources.iflag_direct
import com.androidvip.ddgui.shared.resources.iflag_fullblock
import com.androidvip.ddgui.shared.resources.iflag_skip_bytes
import com.androidvip.ddgui.shared.resources.oflag_append
import com.androidvip.ddgui.shared.resources.oflag_direct
import com.androidvip.ddgui.shared.resources.oflag_dsync
import com.androidvip.ddgui.shared.resources.oflag_seek_bytes
import com.androidvip.ddgui.shared.resources.oflag_sync
import org.jetbrains.compose.resources.StringResource

@Immutable
data class ExecutionResultUiModel(
    val status: ExecutionUiStatus,
    val message: ResultUiMessage? = null,
    val errorText: String? = null
)

fun RootAccess.toUiStatus(): RootUiStatus = when (this) {
    RootAccess.Granted,
    RootAccess.OnDemand -> RootUiStatus.Ready
    RootAccess.Denied -> RootUiStatus.Denied
}

fun DdExecutionResult.toUiModel(): ExecutionResultUiModel = when (this) {
    is DdExecutionResult.Completed -> ExecutionResultUiModel(
        status = if (exitCode == 0) ExecutionUiStatus.Succeeded else ExecutionUiStatus.Failed
    )

    DdExecutionResult.RootDenied -> ExecutionResultUiModel(
        status = ExecutionUiStatus.Failed,
        message = ResultUiMessage.RootDenied
    )

    DdExecutionResult.ElevationCancelled -> ExecutionResultUiModel(
        status = ExecutionUiStatus.Failed,
        message = ResultUiMessage.ElevationCancelled
    )

    is DdExecutionResult.InvalidRequest -> ExecutionResultUiModel(
        status = ExecutionUiStatus.Failed,
        message = when (reason) {
            DdValidationError.EMPTY_INPUT -> ResultUiMessage.EmptyInput
            DdValidationError.EMPTY_OUTPUT -> ResultUiMessage.EmptyOutput
            DdValidationError.NULL_CHARACTER_IN_INPUT -> ResultUiMessage.InvalidInputNullChar
            DdValidationError.NULL_CHARACTER_IN_OUTPUT -> ResultUiMessage.InvalidOutputNullChar
            DdValidationError.INVALID_BLOCK_SIZE -> ResultUiMessage.InvalidBlockSize
            DdValidationError.UNSUPPORTED_BLOCK_SIZE_SUFFIX ->
                ResultUiMessage.UnsupportedBlockSizeSuffix

            DdValidationError.INVALID_COUNT -> ResultUiMessage.InvalidCount
            DdValidationError.INVALID_SKIP -> ResultUiMessage.InvalidSkip
            DdValidationError.INVALID_SEEK -> ResultUiMessage.InvalidSeek
            DdValidationError.UNSUPPORTED_OPERAND -> ResultUiMessage.UnsupportedOperand
            DdValidationError.UNSUPPORTED_CONVERSION -> ResultUiMessage.UnsupportedConversion
            DdValidationError.UNSUPPORTED_INPUT_FLAG -> ResultUiMessage.UnsupportedInputFlag
            DdValidationError.UNSUPPORTED_OUTPUT_FLAG -> ResultUiMessage.UnsupportedOutputFlag
            DdValidationError.UNKNOWN -> ResultUiMessage.InvalidRequest
        }
    )
}

internal fun DdValidationError.toOperandUiError(): OperandValidationUiError? = when (this) {
    DdValidationError.INVALID_BLOCK_SIZE -> OperandValidationUiError.InvalidBlockSize
    DdValidationError.UNSUPPORTED_BLOCK_SIZE_SUFFIX ->
        OperandValidationUiError.UnsupportedBlockSizeSuffix

    DdValidationError.INVALID_COUNT,
    DdValidationError.INVALID_SKIP,
    DdValidationError.INVALID_SEEK -> OperandValidationUiError.InvalidNumber

    DdValidationError.UNSUPPORTED_OPERAND -> OperandValidationUiError.UnsupportedOperand
    else -> null
}

internal fun DdConversion.toLabelRes(): StringResource = when (this) {
    DdConversion.NO_TRUNCATE -> Res.string.conversion_no_truncate
    DdConversion.NO_ERROR -> Res.string.conversion_no_error
    DdConversion.SYNC -> Res.string.conversion_sync
    DdConversion.FSYNC -> Res.string.conversionFsync
    DdConversion.FDATASYNC -> Res.string.conversion_fdatasync
    DdConversion.SWAB -> Res.string.conversionSwab
    DdConversion.SPARSE -> Res.string.conversion_sparse
    DdConversion.EXCL -> Res.string.conversion_excl
    DdConversion.NO_CREAT -> Res.string.conversion_nocreat
}

internal fun DdInputFlag.toLabelRes(): StringResource = when (this) {
    DdInputFlag.DIRECT -> Res.string.iflag_direct
    DdInputFlag.COUNT_BYTES -> Res.string.iflag_count_bytes
    DdInputFlag.SKIP_BYTES -> Res.string.iflag_skip_bytes
    DdInputFlag.FULLBLOCK -> Res.string.iflag_fullblock
}

internal fun DdOutputFlag.toLabelRes(): StringResource = when (this) {
    DdOutputFlag.DIRECT -> Res.string.oflag_direct
    DdOutputFlag.APPEND -> Res.string.oflag_append
    DdOutputFlag.SEEK_BYTES -> Res.string.oflag_seek_bytes
    DdOutputFlag.DSYNC -> Res.string.oflag_dsync
    DdOutputFlag.SYNC -> Res.string.oflag_sync
}

internal fun DdImplementation.toLabelRes(): StringResource = when (this) {
    DdImplementation.GNU -> Res.string.dd_impl_gnu
    DdImplementation.TOYBOX -> Res.string.dd_impl_toybox
    DdImplementation.BUSYBOX -> Res.string.dd_impl_busybox
    DdImplementation.UNKNOWN -> Res.string.dd_impl_unknown
}
