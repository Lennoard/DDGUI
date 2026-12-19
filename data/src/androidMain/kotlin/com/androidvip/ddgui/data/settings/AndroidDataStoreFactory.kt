package com.androidvip.ddgui.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.SharedPreferencesMigration
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile

internal const val SETTINGS_DATASTORE_NAME = "ddgui_settings"

internal fun createAndroidSettingsDataStore(context: Context): DataStore<Preferences> =
    PreferenceDataStoreFactory.create(
        migrations = listOf(
            SharedPreferencesMigration(
                context = context,
                sharedPreferencesName = "${context.packageName}_preferences",
                keysToMigrate = setOf(
                    DataStoreSettingsRepository.DISCLAIMER_PASSED_KEY_NAME,
                    DataStoreSettingsRepository.WARNING_DIALOG_ENABLED_KEY_NAME
                )
            )
        ),
        produceFile = { context.preferencesDataStoreFile(SETTINGS_DATASTORE_NAME) }
    )
