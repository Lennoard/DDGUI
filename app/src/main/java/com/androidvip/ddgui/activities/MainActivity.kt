package com.androidvip.ddgui.activities

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.androidvip.ddgui.presentation.DDGuiAppRoot

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            DDGuiAppRoot(
                onExit = {
                    moveTaskToBack(true)
                    finish()
                }
            )
        }
    }
}
