package com.androidvip.ddgui.presentation.disclaimer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.androidvip.ddgui.presentation.PlatformVerticalScrollbar
import com.androidvip.ddgui.shared.resources.Res
import com.androidvip.ddgui.shared.resources.disclaimer
import com.androidvip.ddgui.shared.resources.disclaimer1
import com.androidvip.ddgui.shared.resources.disclaimer2
import com.androidvip.ddgui.shared.resources.disclaimer_accept
import com.androidvip.ddgui.shared.resources.disclaimer_headline
import com.androidvip.ddgui.shared.resources.ic_error
import com.androidvip.ddgui.shared.resources.next
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
internal fun DisclaimerRoute(
    onContinue: () -> Unit,
    viewModel: DisclaimerViewModel = koinViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(viewModel) {
        viewModel.onEvent(DisclaimerUiEvent.Reset)
    }

    LaunchedEffect(viewModel, lifecycleOwner, onContinue) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            viewModel.effects.collect { effect ->
                when (effect) {
                    DisclaimerUiEffect.ContinueToApp -> onContinue()
                }
            }
        }
    }

    DisclaimerScreen(
        state = state,
        onEvent = viewModel::onEvent
    )
}

@Composable
private fun DisclaimerScreen(
    state: DisclaimerUiState,
    onEvent: (DisclaimerUiEvent) -> Unit
) {
    val scrollState = rememberScrollState()
    Scaffold { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(scrollState),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 760.dp)
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            painter = painterResource(Res.drawable.ic_error),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error
                        )
                        Text(
                            text = stringResource(Res.string.disclaimer),
                            style = MaterialTheme.typography.headlineMedium,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = stringResource(Res.string.disclaimer_headline),
                            style = MaterialTheme.typography.titleLarge,
                            textAlign = TextAlign.Center
                        )
                        HorizontalDivider()
                        Text(
                            text = stringResource(Res.string.disclaimer1),
                            style = MaterialTheme.typography.bodyLarge,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            text = stringResource(Res.string.disclaimer2),
                            style = MaterialTheme.typography.bodyLarge,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .toggleable(
                                    value = state.accepted,
                                    role = Role.Checkbox,
                                    onValueChange = {
                                        onEvent(DisclaimerUiEvent.AcceptanceChanged(it))
                                    }
                                )
                                .padding(top = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = state.accepted,
                                onCheckedChange = null
                            )
                            Text(
                                text = stringResource(Res.string.disclaimer_accept),
                                modifier = Modifier.weight(1f),
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }
                PlatformVerticalScrollbar(
                    scrollState = scrollState,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .fillMaxHeight()
                )
            }
            HorizontalDivider()
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = Modifier
                        .widthIn(max = 760.dp)
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 16.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    Button(
                        onClick = { onEvent(DisclaimerUiEvent.Continue) },
                        enabled = state.accepted
                    ) {
                        Text(stringResource(Res.string.next))
                    }
                }
            }
        }
    }
}
