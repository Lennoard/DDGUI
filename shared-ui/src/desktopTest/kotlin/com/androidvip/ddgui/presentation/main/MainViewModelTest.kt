package com.androidvip.ddgui.presentation.main

import com.androidvip.ddgui.domain.dd.DdCapabilities
import com.androidvip.ddgui.domain.dd.DdConversion
import com.androidvip.ddgui.domain.dd.DdExecutionResult
import com.androidvip.ddgui.domain.dd.DdImplementation
import com.androidvip.ddgui.domain.dd.DdInputFlag
import com.androidvip.ddgui.domain.dd.DdOutputFlag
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
import org.junit.Assert.assertNull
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

    private fun stubRepository(
        rootAccess: RootAccess = RootAccess.Granted,
        capabilities: DdCapabilities = DdCapabilities.GNU_DEFAULT
    ): DdRepository = mockk {
        coEvery { checkRootAccess() } returns rootAccess
        coEvery { detectCapabilities() } returns capabilities
    }

    @Test
    fun `given empty input when executing then emits validation without calling repository`() = runTest {
        // Given
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        try {
            val repository = stubRepository()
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
            val repository = stubRepository()
            val settings = mockk<DestructiveOperationSettingsRepository>()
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
    fun `given advanced mode with valid GNU operands when executing then reviews and submits typed operands`() = runTest {
        // Given
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        try {
            val repository = stubRepository(capabilities = DdCapabilities.GNU_DEFAULT)
            val settings = mockk<DestructiveOperationSettingsRepository>()
            coEvery { settings.isWarningDialogEnabled() } returns true
            coEvery { repository.execute(any(), any()) } returns
                DdExecutionResult.Completed(0, emptyList(), emptyList())
            val viewModel = MainViewModel(repository, settings, defaultFilePickerSettings())

            // When
            viewModel.uiState.first {
                it.rootStatus == RootUiStatus.Ready &&
                    it.capabilities.implementation == DdImplementation.GNU
            }
            viewModel.onEvent(MainUiEvent.InputChanged("/source.img"))
            viewModel.onEvent(MainUiEvent.OutputChanged("/destination.img"))
            viewModel.onEvent(MainUiEvent.AdvancedModeChanged(true))
            viewModel.onEvent(MainUiEvent.BlockSizeChanged("4M"))
            viewModel.onEvent(MainUiEvent.CountChanged("10"))
            viewModel.onEvent(MainUiEvent.SkipChanged("1"))
            viewModel.onEvent(MainUiEvent.SeekChanged("2"))
            viewModel.onEvent(MainUiEvent.Execute)
            val reviewState = viewModel.uiState.first { it.executionReview != null }

            // Then
            assertEquals("4M", reviewState.executionReview?.blockSize)
            assertEquals("10", reviewState.executionReview?.count)
            assertEquals("1", reviewState.executionReview?.skip)
            assertEquals("2", reviewState.executionReview?.seek)

            viewModel.onEvent(MainUiEvent.ConfirmExecution)
            viewModel.uiState.first { it.executionStatus == ExecutionUiStatus.Succeeded }
            coVerify(exactly = 1) {
                repository.execute(
                    DdRequest(
                        inputPath = "/source.img",
                        outputPath = "/destination.img",
                        conversions = emptyList(),
                        blockSize = "4M",
                        count = "10",
                        skip = "1",
                        seek = "2"
                    ),
                    any()
                )
            }
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `given unsupported lowercase suffix on GNU dd when executing then preserves input flags error and blocks review`() = runTest {
        // Given
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        try {
            val repository = stubRepository(capabilities = DdCapabilities.GNU_DEFAULT)
            val settings = mockk<DestructiveOperationSettingsRepository>()
            coEvery { settings.isWarningDialogEnabled() } returns true
            val viewModel = MainViewModel(repository, settings, defaultFilePickerSettings())

            // When
            viewModel.uiState.first {
                it.rootStatus == RootUiStatus.Ready &&
                    it.capabilities.implementation == DdImplementation.GNU
            }
            viewModel.onEvent(MainUiEvent.InputChanged("/source.img"))
            viewModel.onEvent(MainUiEvent.OutputChanged("/destination.img"))
            viewModel.onEvent(MainUiEvent.AdvancedModeChanged(true))
            viewModel.onEvent(MainUiEvent.BlockSizeChanged("4m"))
            viewModel.onEvent(MainUiEvent.Execute)

            // Then
            val state = viewModel.uiState.value
            assertEquals("4m", state.blockSize)
            assertEquals(OperandValidationUiError.UnsupportedBlockSizeSuffix, state.blockSizeError)
            assertNull(state.executionReview)
            coVerify(exactly = 0) { repository.execute(any(), any()) }
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `given unverified bs suffix when allow anyway is checked then unblocks review and resets on edit`() = runTest {
        // Given
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        try {
            val repository = stubRepository(capabilities = DdCapabilities.CONSERVATIVE_UNKNOWN)
            val settings = mockk<DestructiveOperationSettingsRepository>()
            coEvery { settings.isWarningDialogEnabled() } returns true
            val viewModel = MainViewModel(repository, settings, defaultFilePickerSettings())

            // When
            viewModel.uiState.first { it.rootStatus == RootUiStatus.Ready }
            viewModel.onEvent(MainUiEvent.InputChanged("/source.img"))
            viewModel.onEvent(MainUiEvent.OutputChanged("/destination.img"))
            viewModel.onEvent(MainUiEvent.AdvancedModeChanged(true))
            viewModel.onEvent(MainUiEvent.BlockSizeChanged("4M"))
            assertEquals(
                OperandValidationUiError.UnsupportedBlockSizeSuffix,
                viewModel.uiState.value.blockSizeError
            )

            viewModel.onEvent(MainUiEvent.AllowUnverifiedBlockSizeSuffixChanged(true))
            viewModel.onEvent(MainUiEvent.Execute)

            // Then
            val reviewed = viewModel.uiState.first { it.executionReview != null }
            assertNull(reviewed.blockSizeError)
            assertEquals("4M", reviewed.executionReview?.blockSize)
            assertEquals(true, reviewed.executionReview?.allowUnverifiedBlockSizeSuffix)

            // Editing bs again clears the override
            viewModel.onEvent(MainUiEvent.CancelExecutionReview)
            viewModel.onEvent(MainUiEvent.BlockSizeChanged("8M"))
            assertEquals(false, viewModel.uiState.value.allowUnverifiedBlockSizeSuffix)
            assertEquals(
                OperandValidationUiError.UnsupportedBlockSizeSuffix,
                viewModel.uiState.value.blockSizeError
            )
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `given Toybox dd without swab when toggling swab then keeps swab disabled`() = runTest {
        // Given
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        try {
            val repository = stubRepository(capabilities = DdCapabilities.TOYBOX_DEFAULT)
            val settings = mockk<DestructiveOperationSettingsRepository>()
            coEvery { settings.isWarningDialogEnabled() } returns true
            val viewModel = MainViewModel(repository, settings, defaultFilePickerSettings())

            // When
            viewModel.uiState.first {
                it.rootStatus == RootUiStatus.Ready &&
                    it.capabilities.implementation == DdImplementation.TOYBOX
            }
            viewModel.onEvent(MainUiEvent.ConversionChanged(DdConversion.SWAB, true))

            // Then
            assertEquals(false, DdConversion.SWAB in viewModel.uiState.value.selectedConversions)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `given Toybox dd when toggling supported convs flags and ibs obs then submits them and ignores unsupported flags`() = runTest {
        // Given
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        try {
            val repository = stubRepository(capabilities = DdCapabilities.TOYBOX_DEFAULT)
            val settings = mockk<DestructiveOperationSettingsRepository>()
            coEvery { settings.isWarningDialogEnabled() } returns true
            coEvery { repository.execute(any(), any()) } returns
                DdExecutionResult.Completed(0, emptyList(), emptyList())
            val viewModel = MainViewModel(repository, settings, defaultFilePickerSettings())

            // When
            viewModel.uiState.first {
                it.rootStatus == RootUiStatus.Ready &&
                    it.capabilities.implementation == DdImplementation.TOYBOX
            }
            viewModel.onEvent(MainUiEvent.InputChanged("/source.img"))
            viewModel.onEvent(MainUiEvent.OutputChanged("/destination.img"))
            viewModel.onEvent(MainUiEvent.AdvancedModeChanged(true))
            viewModel.onEvent(MainUiEvent.InputBlockSizeChanged("4k"))
            viewModel.onEvent(MainUiEvent.OutputBlockSizeChanged("1M"))
            viewModel.onEvent(MainUiEvent.ConversionChanged(DdConversion.NO_CREAT, true))
            viewModel.onEvent(MainUiEvent.ConversionChanged(DdConversion.SPARSE, true)) // unsupported on Toybox 0.8.13
            viewModel.onEvent(MainUiEvent.ConversionChanged(DdConversion.FDATASYNC, true)) // unsupported on Toybox
            viewModel.onEvent(MainUiEvent.InputFlagChanged(DdInputFlag.DIRECT, true))
            viewModel.onEvent(MainUiEvent.InputFlagChanged(DdInputFlag.FULLBLOCK, true)) // unsupported on Toybox
            viewModel.onEvent(MainUiEvent.OutputFlagChanged(DdOutputFlag.APPEND, true))
            viewModel.onEvent(MainUiEvent.OutputFlagChanged(DdOutputFlag.DSYNC, true)) // unsupported on Toybox
            viewModel.onEvent(MainUiEvent.Execute)

            val reviewState = viewModel.uiState.first { it.executionReview != null }

            // Then
            assertEquals("4k", reviewState.executionReview?.inputBlockSize)
            assertEquals("1M", reviewState.executionReview?.outputBlockSize)
            assertEquals(listOf(DdConversion.NO_CREAT), reviewState.executionReview?.conversions)
            assertEquals(listOf(DdInputFlag.DIRECT), reviewState.executionReview?.inputFlags)
            assertEquals(listOf(DdOutputFlag.APPEND), reviewState.executionReview?.outputFlags)

            viewModel.onEvent(MainUiEvent.ConfirmExecution)
            viewModel.uiState.first { it.executionStatus == ExecutionUiStatus.Succeeded }
            coVerify(exactly = 1) {
                repository.execute(
                    DdRequest(
                        inputPath = "/source.img",
                        outputPath = "/destination.img",
                        conversions = listOf(DdConversion.NO_CREAT),
                        inputBlockSize = "4k",
                        outputBlockSize = "1M",
                        inputFlags = listOf(DdInputFlag.DIRECT),
                        outputFlags = listOf(DdOutputFlag.APPEND)
                    ),
                    any()
                )
            }
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `given ibs obs set when bs is also set then bs overrides ibs and obs in request`() = runTest {
        // Given
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        try {
            val repository = stubRepository(capabilities = DdCapabilities.GNU_DEFAULT)
            val settings = mockk<DestructiveOperationSettingsRepository>()
            coEvery { settings.isWarningDialogEnabled() } returns true
            val viewModel = MainViewModel(repository, settings, defaultFilePickerSettings())

            // When
            viewModel.uiState.first { it.rootStatus == RootUiStatus.Ready }
            viewModel.onEvent(MainUiEvent.InputChanged("/source.img"))
            viewModel.onEvent(MainUiEvent.OutputChanged("/destination.img"))
            viewModel.onEvent(MainUiEvent.AdvancedModeChanged(true))
            viewModel.onEvent(MainUiEvent.InputBlockSizeChanged("bad"))
            assertEquals(OperandValidationUiError.InvalidBlockSize, viewModel.uiState.value.inputBlockSizeError)
            viewModel.onEvent(MainUiEvent.BlockSizeChanged("4M"))
            viewModel.onEvent(MainUiEvent.Execute)

            // Then
            val reviewed = viewModel.uiState.first { it.executionReview != null }
            assertNull(reviewed.inputBlockSizeError)
            assertEquals("4M", reviewed.executionReview?.blockSize)
            assertNull(reviewed.executionReview?.inputBlockSize)
            assertNull(reviewed.executionReview?.outputBlockSize)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `given warning dialog disabled when requesting execution then review still requires confirmation`() = runTest {
        // Given
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        try {
            val repository = stubRepository()
            val settings = mockk<DestructiveOperationSettingsRepository>()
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
            val repository = stubRepository()
            val settings = mockk<DestructiveOperationSettingsRepository>()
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
            val repository = stubRepository()
            val settings = mockk<DestructiveOperationSettingsRepository>()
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
            val repository = stubRepository(rootAccess = RootAccess.OnDemand)
            val settings = mockk<DestructiveOperationSettingsRepository>()
            val pickerSettings = defaultFilePickerSettings(supportsNative = true, nativeEnabled = true)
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
            val repository = stubRepository()
            val settings = mockk<DestructiveOperationSettingsRepository>()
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
