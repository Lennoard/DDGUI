package com.androidvip.ddgui.data.dd

import com.topjohnwu.superuser.CallbackList
import com.topjohnwu.superuser.Shell
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.util.Collections
import kotlin.coroutines.resume

internal class LibsuRootShellDataSource(
    private val ioDispatcher: CoroutineDispatcher
) : RootShellDataSource {
    override suspend fun hasRootAccess(): Boolean = withContext(ioDispatcher) {
        Shell.getShell().isRoot
    }

    override suspend fun execute(
        command: String,
        onOutput: (String) -> Unit
    ): ShellCommandResult = suspendCancellableCoroutine { continuation ->
        val stdoutLines = Collections.synchronizedList(mutableListOf<String>())
        val stderrLines = Collections.synchronizedList(mutableListOf<String>())
        val stdout = outputCallback(stdoutLines, onOutput)
        val stderr = outputCallback(stderrLines, onOutput)

        Shell.cmd(command)
            .to(stdout, stderr)
            .submit { shellResult ->
                if (continuation.isActive) {
                    val capturedOut = synchronized(stdoutLines) { stdoutLines.toList() }
                    val capturedErr = synchronized(stderrLines) { stderrLines.toList() }
                    continuation.resume(
                        ShellCommandResult(
                            exitCode = shellResult.code,
                            stdout = capturedOut,
                            stderr = capturedErr
                        )
                    )
                }
            }
    }

    private fun outputCallback(
        backingList: MutableList<String>,
        onOutput: (String) -> Unit
    ): CallbackList<String> = object : CallbackList<String>(backingList) {
        override fun onAddElement(element: String) {
            onOutput(element)
        }
    }
}
