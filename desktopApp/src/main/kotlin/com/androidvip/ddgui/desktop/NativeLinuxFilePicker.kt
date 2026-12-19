package com.androidvip.ddgui.desktop

import com.androidvip.ddgui.presentation.main.PickerTarget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.awt.FileDialog
import java.awt.Frame
import java.io.File

internal suspend fun pickNativeLinuxFile(
    target: PickerTarget,
    title: String,
    parentWindow: Frame?
): String? = withContext(Dispatchers.IO) {
    val preferKde = System.getenv("XDG_CURRENT_DESKTOP")
        .orEmpty()
        .contains("KDE", ignoreCase = true)

    val portalResult = if (preferKde) {
        tryKdialog(target, title) ?: tryZenity(target, title)
    } else {
        tryZenity(target, title) ?: tryKdialog(target, title)
    }

    if (portalResult != null) {
        return@withContext portalResult.selectedPath
    }

    withContext(Dispatchers.Main) {
        pickWithAwtDialog(target, title, parentWindow)
    }
}

private data class NativeDialogOutcome(val selectedPath: String?)

private fun tryZenity(target: PickerTarget, title: String): NativeDialogOutcome? {
    val zenity = findBinary("zenity") ?: return null
    val command = buildList {
        add(zenity)
        add("--file-selection")
        add("--title=$title")
        if (target == PickerTarget.Output) {
            add("--save")
            add("--confirm-overwrite")
        }
    }
    return runDialogCommand(command)
}

private fun tryKdialog(target: PickerTarget, title: String): NativeDialogOutcome? {
    val kdialog = findBinary("kdialog") ?: return null
    val startDir = System.getProperty("user.home")?.takeIf { it.isNotBlank() } ?: "/"
    val command = listOf(
        kdialog,
        if (target == PickerTarget.Output) "--getsavefilename" else "--getopenfilename",
        startDir,
        "--title",
        title
    )
    return runDialogCommand(command)
}

private fun runDialogCommand(command: List<String>): NativeDialogOutcome? = try {
    val process = ProcessBuilder(command).start()
    val output = process.inputStream.bufferedReader().use { it.readText().trim() }
    val exitCode = process.waitFor()
    if (exitCode == 0 && output.isNotBlank()) {
        NativeDialogOutcome(output)
    } else {
        NativeDialogOutcome(null)
    }
} catch (_: Exception) {
    null
}

private fun pickWithAwtDialog(
    target: PickerTarget,
    title: String,
    parentWindow: Frame?
): String? {
    val mode = if (target == PickerTarget.Output) FileDialog.SAVE else FileDialog.LOAD
    val dialog = FileDialog(parentWindow, title, mode)
    dialog.isVisible = true
    val directory = dialog.directory
    val file = dialog.file
    dialog.dispose()
    return if (directory != null && file != null) {
        File(directory, file).absolutePath
    } else {
        null
    }
}

private fun findBinary(name: String): String? {
    val pathEnv = System.getenv("PATH").orEmpty()
    return pathEnv.split(File.pathSeparatorChar)
        .asSequence()
        .filter(String::isNotBlank)
        .map { File(it, name) }
        .firstOrNull { it.isFile && it.canExecute() }
        ?.absolutePath
}
