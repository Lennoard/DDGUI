package com.androidvip.ddgui.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import java.io.File

internal const val DESKTOP_SETTINGS_FILE_NAME = "ddgui_settings.preferences_pb"

internal fun resolveDesktopConfigDirectory(
    xdgConfigHome: String? = System.getenv("XDG_CONFIG_HOME"),
    userHome: String? = System.getProperty("user.home")
): File {
    val base = xdgConfigHome?.takeIf { it.isNotBlank() }
        ?: File(userHome?.takeIf { it.isNotBlank() } ?: ".", ".config").path
    return File(base, "ddgui")
}

internal fun createDesktopSettingsDataStore(
    configDirectory: File = resolveDesktopConfigDirectory()
): DataStore<Preferences> {
    configDirectory.mkdirs()
    return PreferenceDataStoreFactory.create(
        produceFile = { File(configDirectory, DESKTOP_SETTINGS_FILE_NAME) }
    )
}
