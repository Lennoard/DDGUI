package com.androidvip.ddgui.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import com.androidvip.ddgui.domain.settings.DestructiveOperationSettingsRepository
import com.androidvip.ddgui.domain.settings.DisclaimerRepository
import com.androidvip.ddgui.domain.settings.FilePickerSettingsRepository
import kotlinx.coroutines.flow.first

class DataStoreSettingsRepository(
    private val dataStore: DataStore<Preferences>,
    override val supportsNativePicker: Boolean = false,
    private val defaultNativePickerEnabled: Boolean = false
) : DestructiveOperationSettingsRepository,
    DisclaimerRepository,
    FilePickerSettingsRepository {

    override suspend fun isWarningDialogEnabled(): Boolean =
        dataStore.data.first()[WARNING_DIALOG_ENABLED_KEY] ?: true

    override suspend fun setWarningDialogEnabled(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[WARNING_DIALOG_ENABLED_KEY] = enabled
        }
    }

    override suspend fun isDisclaimerAccepted(): Boolean =
        dataStore.data.first()[DISCLAIMER_PASSED_KEY] ?: false

    override suspend fun setDisclaimerAccepted(accepted: Boolean) {
        dataStore.edit { preferences ->
            preferences[DISCLAIMER_PASSED_KEY] = accepted
        }
    }

    override suspend fun isNativePickerEnabled(): Boolean =
        supportsNativePicker && dataStore.data.first()[USE_NATIVE_FILE_PICKER_KEY]
                ?: defaultNativePickerEnabled

    override suspend fun setNativePickerEnabled(enabled: Boolean) {
        if (!supportsNativePicker) return
        dataStore.edit { preferences ->
            preferences[USE_NATIVE_FILE_PICKER_KEY] = enabled
        }
    }

    companion object {
        const val WARNING_DIALOG_ENABLED_KEY_NAME = "destructive_operation_warning_dialog_enabled"
        const val DISCLAIMER_PASSED_KEY_NAME = "disclaimer_pass"
        const val USE_NATIVE_FILE_PICKER_KEY_NAME = "use_native_file_picker"

        private val WARNING_DIALOG_ENABLED_KEY = booleanPreferencesKey(WARNING_DIALOG_ENABLED_KEY_NAME)
        private val DISCLAIMER_PASSED_KEY = booleanPreferencesKey(DISCLAIMER_PASSED_KEY_NAME)
        private val USE_NATIVE_FILE_PICKER_KEY = booleanPreferencesKey(USE_NATIVE_FILE_PICKER_KEY_NAME)
    }
}
