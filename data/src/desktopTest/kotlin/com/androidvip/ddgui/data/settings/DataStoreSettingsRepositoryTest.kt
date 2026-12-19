package com.androidvip.ddgui.data.settings

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class DataStoreSettingsRepositoryTest {
    @Test
    fun `given empty datastore when reading preferences then returns safe defaults`() = runTest {
        // Given
        val tempDir = Files.createTempDirectory("ddgui-datastore-defaults").toFile()
        try {
            val dataStore = PreferenceDataStoreFactory.create(
                scope = backgroundScope,
                produceFile = { File(tempDir, "settings.preferences_pb") }
            )
            val repository = DataStoreSettingsRepository(
                dataStore = dataStore,
                supportsNativePicker = true,
                defaultNativePickerEnabled = true
            )

            // When / Then
            assertTrue(repository.isWarningDialogEnabled())
            assertFalse(repository.isDisclaimerAccepted())
            assertTrue(repository.isNativePickerEnabled())
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun `given updated preferences when saving then persists warning disclaimer and native picker flags`() = runTest {
        // Given
        val tempDir = Files.createTempDirectory("ddgui-datastore-save").toFile()
        try {
            val dataStore = PreferenceDataStoreFactory.create(
                scope = backgroundScope,
                produceFile = { File(tempDir, "settings.preferences_pb") }
            )
            val repository = DataStoreSettingsRepository(
                dataStore = dataStore,
                supportsNativePicker = true,
                defaultNativePickerEnabled = true
            )

            // When
            repository.setWarningDialogEnabled(false)
            repository.setDisclaimerAccepted(true)
            repository.setNativePickerEnabled(false)

            // Then
            assertFalse(repository.isWarningDialogEnabled())
            assertTrue(repository.isDisclaimerAccepted())
            assertFalse(repository.isNativePickerEnabled())
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun `given native picker unsupported when reading or saving then always remains disabled`() = runTest {
        // Given
        val tempDir = Files.createTempDirectory("ddgui-datastore-no-native").toFile()
        try {
            val dataStore = PreferenceDataStoreFactory.create(
                scope = backgroundScope,
                produceFile = { File(tempDir, "settings.preferences_pb") }
            )
            val repository = DataStoreSettingsRepository(
                dataStore = dataStore,
                supportsNativePicker = false,
                defaultNativePickerEnabled = true
            )

            // When
            repository.setNativePickerEnabled(true)

            // Then
            assertFalse(repository.isNativePickerEnabled())
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
