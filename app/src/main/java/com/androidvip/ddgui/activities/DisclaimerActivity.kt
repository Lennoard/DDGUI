package com.androidvip.ddgui.activities

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.lifecycleScope
import com.androidvip.ddgui.domain.settings.DisclaimerRepository
import com.androidvip.ddgui.presentation.disclaimer.DisclaimerRoute
import com.androidvip.ddgui.presentation.disclaimer.DisclaimerViewModel
import com.androidvip.ddgui.presentation.theme.DDGuiTheme
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject
import org.koin.androidx.viewmodel.ext.android.viewModel

class DisclaimerActivity : ComponentActivity() {
    private val disclaimerRepository: DisclaimerRepository by inject()
    private val disclaimerViewModel: DisclaimerViewModel by viewModel()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        lifecycleScope.launch {
            val accepted = runCatching { disclaimerRepository.isDisclaimerAccepted() }
                .getOrDefault(false)
            if (accepted) {
                startMainActivity()
            } else {
                setContent {
                    DDGuiTheme {
                        DisclaimerRoute(
                            viewModel = disclaimerViewModel,
                            onContinue = ::startMainActivity
                        )
                    }
                }
            }
        }
    }

    private fun startMainActivity() {
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }
}
