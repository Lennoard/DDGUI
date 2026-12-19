package com.androidvip.ddgui.presentation.main

import com.androidvip.ddgui.domain.dd.DdConversion
import com.androidvip.ddgui.domain.dd.DdExecutionResult
import com.androidvip.ddgui.domain.dd.DdRepository
import com.androidvip.ddgui.domain.dd.DdRequest
import com.androidvip.ddgui.domain.dd.RootAccess
import com.androidvip.ddgui.domain.settings.DestructiveOperationSettingsRepository
import com.androidvip.ddgui.domain.settings.FilePickerSettingsRepository
import io.mockk.Runs
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModelTest {
    private fun defaultFilePickerSettings(
        supportsNative: Boolean = false,
        nativeEnabled: Boolean = false
    ): FilePickerSettingsRepository = mockk {
        every { supportsNativePicker } returns supportsNative
        coEvery { isNativePickerEnabled() } returns nativeEnabled
        coEvery { setNativePickerEnabled(any()) } just Runs
    }

    @Test
    fun `given empty input when executing then emits validation without calling repository`() = runTest {
        // Given
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        try {
            val repository = mockk<DdRepository>()
            coEvery { repository.checkRootAccess() } returns RootAccess.Granted
            val settings = mockk<DestructiveOperationSettingsRepository>()
            coEvery { settings.isWarningDialogEnabled() } returns true
            val viewModel = MainViewModel(repository, settings, defaultFilePickerSettings())

            // When
            viewModel.uiState.first { it.rootStatus == RootUiStatus.Ready }
            viewModel.onEvent(MainUiEvent.OutputChanged("/destination.img"))
            viewModel.onEvent(MainUiEvent.Execute)
            val effect = viewModel.effects.first()

            // Then
            assertEquals(
                MainUiEffect.ShowMessage(MainUiMessage.MissingInput),
                effect
            )
            coVerify(exactly = 0) { repository.execute(any(), any()) }
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `given valid paths when execution succeeds then exposes success and output`() = runTest {
        // Given
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        try {
            val repository = mockk<DdRepository>()
            val settings = mockk<DestructiveOperationSettingsRepository>()
            coEvery { repository.checkRootAccess() } returns RootAccess.Granted
            coEvery { settings.isWarningDialogEnabled() } returns true
            coEvery { repository.execute(any(), any()) } coAnswers {
                secondArg<(String) -> Unit>().invoke("copy complete")
                DdExecutionResult.Completed(0, listOf("copy complete"), emptyList())
            }
            val viewModel = MainViewModel(repository, settings, defaultFilePickerSettings())

            // When
            viewModel.uiState.first { it.rootStatus == RootUiStatus.Ready }
            viewModel.onEvent(MainUiEvent.InputChanged("/source.img"))
            viewModel.onEvent(MainUiEvent.OutputChanged("/destination.img"))
            viewModel.onEvent(MainUiEvent.ConversionChanged(DdConversion.SYNC, true))
            viewModel.onEvent(MainUiEvent.Execute)
            val review = viewModel.uiState.first { it.executionReview != null }
            assertEquals("/source.img", review.executionReview?.inputPath)
            coVerify(exactly = 0) { repository.execute(any(), any()) }

            viewModel.onEvent(MainUiEvent.ConfirmExecution)
            val result = viewModel.uiState.first {
                it.executionStatus == ExecutionUiStatus.Succeeded
            }

            // Then
            assertEquals("copy complete", result.outputText)
            coVerify(exactly = 1) {
                repository.execute(
                    DdRequest(
                        "/source.img",
                        "/destination.img",
                        listOf(DdConversion.SYNC)
                    ),
                    any()
                )
            }
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `given warning dialog disabled when requesting execution then review still requires confirmation`() = runTest {
        // Given
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        try {
            val repository = mockk<DdRepository>()
            val settings = mockk<DestructiveOperationSettingsRepository>()
            coEvery { repository.checkRootAccess() } returns RootAccess.Granted
            coEvery {
                repository.execute(any(), any())
            } returns DdExecutionResult.Completed(0, emptyList(), emptyList())
            coEvery { settings.isWarningDialogEnabled() } returns false
            val viewModel = MainViewModel(repository, settings, defaultFilePickerSettings())

            // When
            viewModel.uiState.first { it.rootStatus == RootUiStatus.Ready }
            viewModel.onEvent(MainUiEvent.InputChanged("/source.img"))
            viewModel.onEvent(MainUiEvent.OutputChanged("/destination.img"))
            viewModel.onEvent(MainUiEvent.Execute)
            val review = viewModel.uiState.first { it.executionReview != null }

            // Then
            assertEquals(false, review.showWarningDialog)
            assertEquals("/destination.img", review.executionReview?.outputPath)
            coVerify(exactly = 0) { repository.execute(any(), any()) }

            viewModel.onEvent(MainUiEvent.ConfirmExecution)
            viewModel.uiState.first { it.executionStatus == ExecutionUiStatus.Succeeded }
            coVerify(exactly = 1) { repository.execute(any(), any()) }
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `given reviewed operation when cancelling then clears review without executing`() = runTest {
        // Given
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        try {
            val repository = mockk<DdRepository>()
            val settings = mockk<DestructiveOperationSettingsRepository>()
            coEvery { repository.checkRootAccess() } returns RootAccess.Granted
            coEvery { settings.isWarningDialogEnabled() } returns true
            val viewModel = MainViewModel(repository, settings, defaultFilePickerSettings())

            // When
            viewModel.uiState.first { it.rootStatus == RootUiStatus.Ready }
            viewModel.onEvent(MainUiEvent.InputChanged("/source.img"))
            viewModel.onEvent(MainUiEvent.OutputChanged("/destination.img"))
            viewModel.onEvent(MainUiEvent.Execute)
            viewModel.uiState.first { it.executionReview != null }
            viewModel.onEvent(MainUiEvent.CancelExecutionReview)

            // Then
            assertEquals(null, viewModel.uiState.value.executionReview)
            coVerify(exactly = 0) { repository.execute(any(), any()) }
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `given warning preference changed when saving succeeds then updates setting state`() = runTest {
        // Given
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        try {
            val repository = mockk<DdRepository>()
            val settings = mockk<DestructiveOperationSettingsRepository>()
            coEvery { repository.checkRootAccess() } returns RootAccess.Granted
            coEvery { settings.isWarningDialogEnabled() } returns true
            coEvery { settings.setWarningDialogEnabled(false) } just Runs
            val viewModel = MainViewModel(repository, settings, defaultFilePickerSettings())

            // When
            viewModel.onEvent(MainUiEvent.WarningDialogChanged(false))

            // Then
            assertEquals(false, viewModel.uiState.value.showWarningDialog)
            coVerify { settings.setWarningDialogEnabled(false) }
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `given native file picker supported when toggled then persists preference`() = runTest {
        // Given
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        try {
            val repository = mockk<DdRepository>()
            val settings = mockk<DestructiveOperationSettingsRepository>()
            val pickerSettings = defaultFilePickerSettings(supportsNative = true, nativeEnabled = true)
            coEvery { repository.checkRootAccess() } returns RootAccess.OnDemand
            coEvery { settings.isWarningDialogEnabled() } returns true
            val viewModel = MainViewModel(repository, settings, pickerSettings)

            // When
            viewModel.uiState.first { it.rootStatus == RootUiStatus.Ready }
            viewModel.onEvent(MainUiEvent.NativeFilePickerChanged(false))

            // Then
            assertEquals(true, viewModel.uiState.value.supportsNativeFilePicker)
            assertEquals(false, viewModel.uiState.value.useNativeFilePicker)
            coVerify { pickerSettings.setNativePickerEnabled(false) }
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `given settings action when opened then emits navigation effect`() = runTest {
        // Given
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        try {
            val repository = mockk<DdRepository>()
            val settings = mockk<DestructiveOperationSettingsRepository>()
            coEvery { repository.checkRootAccess() } returns RootAccess.Granted
            coEvery { settings.isWarningDialogEnabled() } returns true
            val viewModel = MainViewModel(repository, settings, defaultFilePickerSettings())

            // When
            viewModel.onEvent(MainUiEvent.OpenSettings)
            val effect = viewModel.effects.first()

            // Then
            assertEquals(MainUiEffect.NavigateToSettings, effect)
        } finally {
            Dispatchers.resetMain()
        }
    }
}
