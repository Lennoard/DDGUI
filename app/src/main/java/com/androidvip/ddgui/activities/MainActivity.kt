package com.androidvip.ddgui.activities

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.lifecycleScope
import com.androidvip.ddgui.domain.settings.DisclaimerRepository
import com.androidvip.ddgui.presentation.files.FilePickerViewModel
import com.androidvip.ddgui.presentation.main.MainRoute
import com.androidvip.ddgui.presentation.main.MainViewModel
import com.androidvip.ddgui.presentation.theme.DDGuiTheme
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject
import org.koin.androidx.viewmodel.ext.android.viewModel

class MainActivity : ComponentActivity() {
    private val disclaimerRepository: DisclaimerRepository by inject()
    private val mainViewModel: MainViewModel by viewModel()
    private val filePickerViewModel: FilePickerViewModel by viewModel()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            DDGuiTheme {
                MainRoute(
                    mainViewModel = mainViewModel,
                    filePickerViewModel = filePickerViewModel,
                    onExit = {
                        moveTaskToBack(true)
                        finish()
                    },
                    onDisclaimer = {
                        lifecycleScope.launch {
                            runCatching { disclaimerRepository.setDisclaimerAccepted(false) }
                            startActivity(Intent(this@MainActivity, DisclaimerActivity::class.java))
                            finish()
                        }
                    }
                )
            }
        }
    }
}
