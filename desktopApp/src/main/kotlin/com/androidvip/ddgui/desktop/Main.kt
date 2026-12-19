package com.androidvip.ddgui.desktop

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.decodeToImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.androidvip.ddgui.data.di.dataModule
import com.androidvip.ddgui.presentation.DDGuiAppRoot
import com.androidvip.ddgui.presentation.ddGuiAppName
import com.androidvip.ddgui.presentation.di.presentationModule
import org.koin.core.context.GlobalContext
import org.koin.core.context.startKoin

fun main() {
    if (GlobalContext.getOrNull() == null) {
        startKoin {
            modules(dataModule, presentationModule)
        }
    }

    application {
        val windowState = rememberWindowState(width = 1040.dp, height = 720.dp)
        val appIcon = remember { loadAppIcon() }
        var exitRequestTrigger by remember { mutableIntStateOf(0) }

        Window(
            onCloseRequest = { exitRequestTrigger++ },
            state = windowState,
            title = ddGuiAppName(),
            icon = appIcon
        ) {
            DDGuiAppRoot(
                onExit = ::exitApplication,
                onNativeFilePick = { target, title ->
                    pickNativeLinuxFile(target, title, window)
                },
                exitRequestTrigger = exitRequestTrigger
            )
        }
    }
}

private fun loadAppIcon(): BitmapPainter? = runCatching {
    val stream = Thread.currentThread().contextClassLoader?.getResourceAsStream("icon.png")
        ?: return null
    stream.use { input ->
        BitmapPainter(input.readAllBytes().decodeToImageBitmap())
    }
}.getOrNull()
