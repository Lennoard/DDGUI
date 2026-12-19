package com.androidvip.ddgui.presentation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.androidvip.ddgui.domain.settings.DisclaimerRepository
import com.androidvip.ddgui.presentation.disclaimer.DisclaimerRoute
import com.androidvip.ddgui.presentation.main.MainRoute
import com.androidvip.ddgui.presentation.main.PickerTarget
import com.androidvip.ddgui.presentation.theme.DDGuiTheme
import com.androidvip.ddgui.shared.resources.Res
import com.androidvip.ddgui.shared.resources.app_name
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

@Composable
fun ddGuiAppName(): String = stringResource(Res.string.app_name)

@Composable
fun DDGuiAppRoot(
    onExit: () -> Unit,
    onNativeFilePick: (suspend (PickerTarget, String) -> String?)? = null,
    exitRequestTrigger: Int = 0,
    disclaimerRepository: DisclaimerRepository = koinInject()
) {
    val coroutineScope = rememberCoroutineScope()
    var disclaimerChecked by rememberSaveable { mutableStateOf(false) }
    var showDisclaimer by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(disclaimerChecked) {
        if (!disclaimerChecked) {
            val accepted = runCatching { disclaimerRepository.isDisclaimerAccepted() }
                .getOrDefault(false)
            showDisclaimer = !accepted
            disclaimerChecked = true
        }
    }

    LaunchedEffect(exitRequestTrigger, onExit) {
        if (exitRequestTrigger > 0 && (!disclaimerChecked || showDisclaimer)) {
            onExit()
        }
    }

    DDGuiTheme {
        when {
            !disclaimerChecked -> {
                Surface(modifier = Modifier.fillMaxSize()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
            }

            showDisclaimer -> {
                DisclaimerRoute(
                    onContinue = { showDisclaimer = false }
                )
            }

            else -> {
                MainRoute(
                    onExit = onExit,
                    onDisclaimer = {
                        coroutineScope.launch {
                            runCatching { disclaimerRepository.setDisclaimerAccepted(false) }
                            showDisclaimer = true
                        }
                    },
                    onNativeFilePick = onNativeFilePick,
                    exitRequestTrigger = exitRequestTrigger
                )
            }
        }
    }
}
