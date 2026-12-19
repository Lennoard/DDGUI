package com.androidvip.ddgui.data.dd

internal data class ShellCommandResult(
    val exitCode: Int,
    val stdout: List<String>,
    val stderr: List<String>
)

internal interface RootShellDataSource {
    suspend fun hasRootAccess(): Boolean
    suspend fun execute(command: String, onOutput: (String) -> Unit): ShellCommandResult
}
