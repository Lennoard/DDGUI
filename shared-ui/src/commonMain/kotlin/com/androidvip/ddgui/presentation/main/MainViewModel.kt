package com.androidvip.ddgui.presentation.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.androidvip.ddgui.domain.dd.DdCapabilities
import com.androidvip.ddgui.domain.dd.DdConversion
import com.androidvip.ddgui.domain.dd.DdInputFlag
import com.androidvip.ddgui.domain.dd.DdOperand
import com.androidvip.ddgui.domain.dd.DdOutputFlag
import com.androidvip.ddgui.domain.dd.DdRepository
import com.androidvip.ddgui.domain.dd.DdRequest
import com.androidvip.ddgui.domain.dd.DdRequestValidator
import com.androidvip.ddgui.domain.dd.DdValidationError
import com.androidvip.ddgui.domain.settings.DestructiveOperationSettingsRepository
import com.androidvip.ddgui.domain.settings.FilePickerSettingsRepository
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toPersistentSet
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class MainViewModel(
    private val ddRepository: DdRepository,
    private val settingsRepository: DestructiveOperationSettingsRepository,
    private val filePickerSettingsRepository: FilePickerSettingsRepository
) : ViewModel() {
    private var detectedCapabilities: DdCapabilities = DdCapabilities.CONSERVATIVE_UNKNOWN

    private val _uiState = MutableStateFlow(
        MainUiState(
            supportsNativeFilePicker = filePickerSettingsRepository.supportsNativePicker,
            capabilities = detectedCapabilities.toUiModel()
        )
    )
    val uiState = _uiState.asStateFlow()

    private val effectChannel = Channel<MainUiEffect>(Channel.BUFFERED)
    val effects = effectChannel.receiveAsFlow()

    private var pendingRequest: DdRequest? = null

    init {
        loadSettings()
        onEvent(MainUiEvent.CheckRootAccess)
    }

    fun onEvent(event: MainUiEvent) {
        when (event) {
            is MainUiEvent.InputChanged ->
                _uiState.update { it.copy(inputPath = event.path) }

            is MainUiEvent.OutputChanged ->
                _uiState.update { it.copy(outputPath = event.path) }

            is MainUiEvent.AdvancedModeChanged -> setAdvancedMode(event.enabled)
            is MainUiEvent.BlockSizeChanged -> updateBlockSize(event.value)
            is MainUiEvent.InputBlockSizeChanged -> updateInputBlockSize(event.value)
            is MainUiEvent.OutputBlockSizeChanged -> updateOutputBlockSize(event.value)
            is MainUiEvent.AllowUnverifiedBlockSizeSuffixChanged ->
                setAllowUnverifiedBlockSizeSuffix(event.allowed)

            is MainUiEvent.CountChanged -> updateCount(event.value)
            is MainUiEvent.SkipChanged -> updateSkip(event.value)
            is MainUiEvent.SeekChanged -> updateSeek(event.value)
            is MainUiEvent.ConversionChanged -> setConversion(event.conversion, event.enabled)
            is MainUiEvent.InputFlagChanged -> setInputFlag(event.flag, event.enabled)
            is MainUiEvent.OutputFlagChanged -> setOutputFlag(event.flag, event.enabled)
            is MainUiEvent.OpenPicker ->
                _uiState.update { it.copy(pickerTarget = event.target) }

            MainUiEvent.DismissPicker ->
                _uiState.update { it.copy(pickerTarget = null) }

            is MainUiEvent.FileSelected -> onFileSelected(event.path)
            MainUiEvent.Execute -> requestExecution()
            MainUiEvent.ConfirmExecution -> confirmExecution()
            MainUiEvent.CancelExecutionReview -> cancelExecutionReview()
            MainUiEvent.OpenSettings ->
                effectChannel.trySend(MainUiEffect.NavigateToSettings)

            is MainUiEvent.WarningDialogChanged -> setWarningDialog(event.enabled)
            is MainUiEvent.NativeFilePickerChanged -> setNativeFilePicker(event.enabled)
            MainUiEvent.ResetAfterExecution -> resetAfterExecution()
            MainUiEvent.CheckRootAccess -> checkRootAccess()
        }
    }

    private fun loadSettings() {
        viewModelScope.launch {
            try {
                val showWarningDialog = settingsRepository.isWarningDialogEnabled()
                val useNativePicker = filePickerSettingsRepository.isNativePickerEnabled()
                _uiState.update {
                    it.copy(
                        showWarningDialog = showWarningDialog,
                        supportsNativeFilePicker = filePickerSettingsRepository.supportsNativePicker,
                        useNativeFilePicker = useNativePicker
                    )
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: Exception) {
                _uiState.update { it.copy(showWarningDialog = true) }
                emit(MainUiMessage.SettingsUnavailable)
            }
        }
    }

    private fun setWarningDialog(enabled: Boolean) {
        viewModelScope.launch {
            try {
                settingsRepository.setWarningDialogEnabled(enabled)
                _uiState.update { it.copy(showWarningDialog = enabled) }
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: Exception) {
                emit(MainUiMessage.SettingsUnavailable)
            }
        }
    }

    private fun setNativeFilePicker(enabled: Boolean) {
        if (!filePickerSettingsRepository.supportsNativePicker) return
        viewModelScope.launch {
            try {
                filePickerSettingsRepository.setNativePickerEnabled(enabled)
                _uiState.update { it.copy(useNativeFilePicker = enabled) }
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: Exception) {
                emit(MainUiMessage.SettingsUnavailable)
            }
        }
    }

    private fun checkRootAccess() {
        _uiState.update { it.copy(rootStatus = RootUiStatus.Checking) }
        viewModelScope.launch {
            try {
                val status = ddRepository.checkRootAccess().toUiStatus()
                if (status == RootUiStatus.Ready) {
                    val capabilities = try {
                        ddRepository.detectCapabilities()
                    } catch (exception: CancellationException) {
                        throw exception
                    } catch (_: Exception) {
                        DdCapabilities.CONSERVATIVE_UNKNOWN
                    }
                    detectedCapabilities = capabilities
                    applyCapabilities(capabilities, status)
                } else {
                    _uiState.update {
                        it.copy(
                            rootStatus = status,
                            rootErrorMessage = null
                        )
                    }
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                _uiState.update {
                    it.copy(
                        rootStatus = RootUiStatus.Failed,
                        rootErrorMessage = exception.message
                    )
                }
            }
        }
    }

    private fun applyCapabilities(capabilities: DdCapabilities, status: RootUiStatus) {
        _uiState.update { state ->
            val updated = state.copy(
                rootStatus = status,
                rootErrorMessage = null,
                capabilities = capabilities.toUiModel(),
                selectedConversions = state.selectedConversions
                    .filter { it in capabilities.supportedConversions }
                    .toPersistentSet(),
                selectedInputFlags = state.selectedInputFlags
                    .filter { it in capabilities.supportedInputFlags }
                    .toPersistentSet(),
                selectedOutputFlags = state.selectedOutputFlags
                    .filter { it in capabilities.supportedOutputFlags }
                    .toPersistentSet()
            )
            if (updated.advancedMode) {
                validateAdvancedOperands(updated, capabilities)
            } else {
                updated
            }
        }
    }

    private fun setAdvancedMode(enabled: Boolean) {
        _uiState.update { state ->
            if (enabled) {
                validateAdvancedOperands(
                    state.copy(advancedMode = true),
                    detectedCapabilities
                )
            } else {
                state.copy(
                    advancedMode = false,
                    allowUnverifiedBlockSizeSuffix = false,
                    blockSizeError = null,
                    inputBlockSizeError = null,
                    outputBlockSizeError = null,
                    countError = null,
                    skipError = null,
                    seekError = null
                )
            }
        }
    }

    private fun updateBlockSize(value: String) {
        _uiState.update { state ->
            val updated = state.copy(
                blockSize = value,
                allowUnverifiedBlockSizeSuffix = false
            )
            validateBlockSizes(updated, detectedCapabilities)
        }
    }

    private fun updateInputBlockSize(value: String) {
        _uiState.update { state ->
            val updated = state.copy(
                inputBlockSize = value,
                allowUnverifiedBlockSizeSuffix = false
            )
            validateBlockSizes(updated, detectedCapabilities)
        }
    }

    private fun updateOutputBlockSize(value: String) {
        _uiState.update { state ->
            val updated = state.copy(
                outputBlockSize = value,
                allowUnverifiedBlockSizeSuffix = false
            )
            validateBlockSizes(updated, detectedCapabilities)
        }
    }

    private fun setAllowUnverifiedBlockSizeSuffix(allowed: Boolean) {
        _uiState.update { state ->
            val updated = state.copy(allowUnverifiedBlockSizeSuffix = allowed)
            validateBlockSizes(updated, detectedCapabilities)
        }
    }

    private fun validateAdvancedOperands(
        state: MainUiState,
        capabilities: DdCapabilities
    ): MainUiState = validateBlockSizes(state, capabilities).copy(
        countError = DdRequestValidator.validateNonNegativeOperand(
            state.count,
            DdOperand.COUNT,
            DdValidationError.INVALID_COUNT,
            capabilities
        )?.error?.toOperandUiError(),
        skipError = DdRequestValidator.validateNonNegativeOperand(
            state.skip,
            DdOperand.SKIP,
            DdValidationError.INVALID_SKIP,
            capabilities
        )?.error?.toOperandUiError(),
        seekError = DdRequestValidator.validateNonNegativeOperand(
            state.seek,
            DdOperand.SEEK,
            DdValidationError.INVALID_SEEK,
            capabilities
        )?.error?.toOperandUiError()
    )

    private fun validateBlockSizes(
        state: MainUiState,
        capabilities: DdCapabilities
    ): MainUiState {
        val bsActive = state.blockSize.isNotBlank()
        val allowOverride = state.allowUnverifiedBlockSizeSuffix
        return state.copy(
            blockSizeError = DdRequestValidator.validateBlockSize(
                raw = state.blockSize,
                capabilities = capabilities,
                allowUnverifiedSuffix = allowOverride,
                operand = DdOperand.BLOCK_SIZE
            )?.error?.toOperandUiError(),
            inputBlockSizeError = if (bsActive) {
                null
            } else {
                DdRequestValidator.validateBlockSize(
                    raw = state.inputBlockSize,
                    capabilities = capabilities,
                    allowUnverifiedSuffix = allowOverride,
                    operand = DdOperand.INPUT_BLOCK_SIZE
                )?.error?.toOperandUiError()
            },
            outputBlockSizeError = if (bsActive) {
                null
            } else {
                DdRequestValidator.validateBlockSize(
                    raw = state.outputBlockSize,
                    capabilities = capabilities,
                    allowUnverifiedSuffix = allowOverride,
                    operand = DdOperand.OUTPUT_BLOCK_SIZE
                )?.error?.toOperandUiError()
            }
        )
    }

    private fun updateCount(value: String) {
        val error = DdRequestValidator.validateNonNegativeOperand(
            value,
            DdOperand.COUNT,
            DdValidationError.INVALID_COUNT,
            detectedCapabilities
        )?.error?.toOperandUiError()
        _uiState.update { it.copy(count = value, countError = error) }
    }

    private fun updateSkip(value: String) {
        val error = DdRequestValidator.validateNonNegativeOperand(
            value,
            DdOperand.SKIP,
            DdValidationError.INVALID_SKIP,
            detectedCapabilities
        )?.error?.toOperandUiError()
        _uiState.update { it.copy(skip = value, skipError = error) }
    }

    private fun updateSeek(value: String) {
        val error = DdRequestValidator.validateNonNegativeOperand(
            value,
            DdOperand.SEEK,
            DdValidationError.INVALID_SEEK,
            detectedCapabilities
        )?.error?.toOperandUiError()
        _uiState.update { it.copy(seek = value, seekError = error) }
    }

    private fun setConversion(conversion: DdConversion, enabled: Boolean) {
        if (enabled && conversion !in detectedCapabilities.supportedConversions) return
        _uiState.update { state ->
            val updated = if (enabled) {
                state.selectedConversions + conversion
            } else {
                state.selectedConversions - conversion
            }
            state.copy(selectedConversions = updated.toPersistentSet())
        }
    }

    private fun setInputFlag(flag: DdInputFlag, enabled: Boolean) {
        if (enabled && flag !in detectedCapabilities.supportedInputFlags) return
        _uiState.update { state ->
            val updated = if (enabled) {
                state.selectedInputFlags + flag
            } else {
                state.selectedInputFlags - flag
            }
            state.copy(selectedInputFlags = updated.toPersistentSet())
        }
    }

    private fun setOutputFlag(flag: DdOutputFlag, enabled: Boolean) {
        if (enabled && flag !in detectedCapabilities.supportedOutputFlags) return
        _uiState.update { state ->
            val updated = if (enabled) {
                state.selectedOutputFlags + flag
            } else {
                state.selectedOutputFlags - flag
            }
            state.copy(selectedOutputFlags = updated.toPersistentSet())
        }
    }

    private fun onFileSelected(path: String) {
        _uiState.update { state ->
            when (state.pickerTarget) {
                PickerTarget.Input -> state.copy(inputPath = path, pickerTarget = null)
                PickerTarget.Output -> state.copy(outputPath = path, pickerTarget = null)
                null -> state
            }
        }
    }

    private fun requestExecution() {
        val current = _uiState.value
        when {
            current.inputPath.isBlank() -> emit(MainUiMessage.MissingInput)
            current.outputPath.isBlank() -> emit(MainUiMessage.MissingOutput)
            current.rootStatus != RootUiStatus.Ready -> return
            current.executionStatus == ExecutionUiStatus.Running -> return
            current.executionReview != null -> return
            else -> {
                val request = current.toDdRequest()
                val issues = DdRequestValidator.validate(request, detectedCapabilities)
                if (issues.isNotEmpty()) {
                    _uiState.update { state ->
                        state.copy(
                            blockSizeError = issues.firstOrNull { it.operand == DdOperand.BLOCK_SIZE }
                                ?.error?.toOperandUiError() ?: state.blockSizeError,
                            inputBlockSizeError = issues
                                .firstOrNull { it.operand == DdOperand.INPUT_BLOCK_SIZE }
                                ?.error?.toOperandUiError() ?: state.inputBlockSizeError,
                            outputBlockSizeError = issues
                                .firstOrNull { it.operand == DdOperand.OUTPUT_BLOCK_SIZE }
                                ?.error?.toOperandUiError() ?: state.outputBlockSizeError,
                            countError = issues.firstOrNull { it.operand == DdOperand.COUNT }
                                ?.error?.toOperandUiError() ?: state.countError,
                            skipError = issues.firstOrNull { it.operand == DdOperand.SKIP }
                                ?.error?.toOperandUiError() ?: state.skipError,
                            seekError = issues.firstOrNull { it.operand == DdOperand.SEEK }
                                ?.error?.toOperandUiError() ?: state.seekError
                        )
                    }
                    return
                }
                pendingRequest = request
                _uiState.update {
                    it.copy(executionReview = request.toExecutionReviewUiModel())
                }
            }
        }
    }

    private fun confirmExecution() {
        val request = pendingRequest ?: return
        val state = _uiState.value
        if (state.rootStatus != RootUiStatus.Ready ||
            state.executionStatus != ExecutionUiStatus.Idle ||
            state.executionReview == null
        ) {
            cancelExecutionReview()
            return
        }
        pendingRequest = null
        _uiState.update { it.copy(executionReview = null) }
        execute(request)
    }

    private fun cancelExecutionReview() {
        pendingRequest = null
        _uiState.update { it.copy(executionReview = null) }
    }

    private fun resetAfterExecution() {
        _uiState.update { state ->
            if (state.executionStatus == ExecutionUiStatus.Running) {
                state
            } else {
                state.copy(
                    blockSize = "",
                    inputBlockSize = "",
                    outputBlockSize = "",
                    count = "",
                    skip = "",
                    seek = "",
                    allowUnverifiedBlockSizeSuffix = false,
                    blockSizeError = null,
                    inputBlockSizeError = null,
                    outputBlockSizeError = null,
                    countError = null,
                    skipError = null,
                    seekError = null,
                    selectedConversions = persistentSetOf(),
                    selectedInputFlags = persistentSetOf(),
                    selectedOutputFlags = persistentSetOf(),
                    executionReview = null,
                    executionStatus = ExecutionUiStatus.Idle,
                    resultMessage = null,
                    outputText = ""
                )
            }
        }
    }

    private fun execute(request: DdRequest) {
        _uiState.update {
            it.copy(
                executionStatus = ExecutionUiStatus.Running,
                resultMessage = null,
                outputText = ""
            )
        }
        viewModelScope.launch {
            try {
                val result = ddRepository.execute(request) { line ->
                    _uiState.update { state ->
                        state.copy(outputText = appendLine(state.outputText, line))
                    }
                }.toUiModel()
                _uiState.update { state ->
                    state.copy(
                        executionStatus = result.status,
                        resultMessage = result.message,
                        outputText = result.errorText ?: state.outputText
                    )
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                _uiState.update {
                    it.copy(
                        executionStatus = ExecutionUiStatus.Failed,
                        resultMessage = ResultUiMessage.UnexpectedFailure,
                        outputText = exception.message.orEmpty()
                    )
                }
            }
        }
    }

    private fun emit(message: MainUiMessage) {
        viewModelScope.launch {
            effectChannel.send(MainUiEffect.ShowMessage(message))
        }
    }

    private fun appendLine(existing: String, line: String): String =
        if (existing.isEmpty()) line else "$existing\n$line"
}
