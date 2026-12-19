package com.androidvip.ddgui.domain.settings

interface DestructiveOperationSettingsRepository {
    suspend fun isWarningDialogEnabled(): Boolean
    suspend fun setWarningDialogEnabled(enabled: Boolean)
}

interface DisclaimerRepository {
    suspend fun isDisclaimerAccepted(): Boolean
    suspend fun setDisclaimerAccepted(accepted: Boolean)
}

interface FilePickerSettingsRepository {
    val supportsNativePicker: Boolean
    suspend fun isNativePickerEnabled(): Boolean
    suspend fun setNativePickerEnabled(enabled: Boolean)
}
