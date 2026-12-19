package com.androidvip.ddgui.presentation.disclaimer

import com.androidvip.ddgui.domain.settings.DisclaimerRepository
import io.mockk.Runs
import io.mockk.coEvery
import io.mockk.coVerify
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
class DisclaimerViewModelTest {
    @Test
    fun `given accepted disclaimer when continuing then saves acceptance and emits effect`() = runTest {
        // Given
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        try {
            val repository = mockk<DisclaimerRepository> {
                coEvery { setDisclaimerAccepted(true) } just Runs
            }
            val viewModel = DisclaimerViewModel(repository)
            viewModel.onEvent(DisclaimerUiEvent.AcceptanceChanged(true))

            // When
            viewModel.onEvent(DisclaimerUiEvent.Continue)
            val effect = viewModel.effects.first()

            // Then
            assertEquals(DisclaimerUiEffect.ContinueToApp, effect)
            coVerify(exactly = 1) { repository.setDisclaimerAccepted(true) }
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `given unaccepted disclaimer when continuing then does not emit effect`() = runTest {
        // Given
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        try {
            val repository = mockk<DisclaimerRepository>(relaxed = true)
            val viewModel = DisclaimerViewModel(repository)

            // When
            viewModel.onEvent(DisclaimerUiEvent.Continue)

            // Then
            assertEquals(false, viewModel.uiState.value.accepted)
            coVerify(exactly = 0) { repository.setDisclaimerAccepted(any()) }
        } finally {
            Dispatchers.resetMain()
        }
    }
}
