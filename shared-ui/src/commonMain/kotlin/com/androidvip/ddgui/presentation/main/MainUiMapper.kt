package com.androidvip.ddgui.presentation.main

import androidx.compose.runtime.Immutable
import com.androidvip.ddgui.domain.dd.DdConversion
import com.androidvip.ddgui.domain.dd.DdExecutionResult
import com.androidvip.ddgui.domain.dd.DdValidationError
import com.androidvip.ddgui.domain.dd.RootAccess
import com.androidvip.ddgui.shared.resources.Res
import com.androidvip.ddgui.shared.resources.conversionFsync
import com.androidvip.ddgui.shared.resources.conversionSwab
import com.androidvip.ddgui.shared.resources.conversion_no_error
import com.androidvip.ddgui.shared.resources.conversion_no_truncate
import com.androidvip.ddgui.shared.resources.conversion_sync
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
            DdValidationError.UNKNOWN -> ResultUiMessage.InvalidRequest
        }
    )
}

internal fun DdConversion.toLabelRes(): StringResource = when (this) {
    DdConversion.NO_TRUNCATE -> Res.string.conversion_no_truncate
    DdConversion.NO_ERROR -> Res.string.conversion_no_error
    DdConversion.SYNC -> Res.string.conversion_sync
    DdConversion.FSYNC -> Res.string.conversionFsync
    DdConversion.SWAB -> Res.string.conversionSwab
}
