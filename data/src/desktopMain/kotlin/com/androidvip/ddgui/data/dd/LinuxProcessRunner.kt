package com.androidvip.ddgui.data.dd

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream
import java.nio.charset.StandardCharsets

internal interface LinuxProcessRunner {
    suspend fun run(
        command: List<String>,
        environment: Map<String, String> = emptyMap(),
        onOutput: (String) -> Unit
    ): ShellCommandResult

    fun findExecutable(name: String): String?
}

internal class ProcessBuilderLinuxProcessRunner(
    private val ioDispatcher: CoroutineDispatcher
) : LinuxProcessRunner {

    override suspend fun run(
        command: List<String>,
        environment: Map<String, String>,
        onOutput: (String) -> Unit
    ): ShellCommandResult = withContext(ioDispatcher) {
        val process = ProcessBuilder(command).apply {
            if (environment.isNotEmpty()) {
                environment().putAll(environment)
            }
        }.start()
        try {
            coroutineScope {
                val stdoutJob = async(ioDispatcher) {
                    readStreamLines(process.inputStream, onOutput)
                }
                val stderrJob = async(ioDispatcher) {
                    readStreamLines(process.errorStream, onOutput)
                }
                val exitCode = process.waitFor()
                ShellCommandResult(
                    exitCode = exitCode,
                    stdout = stdoutJob.await(),
                    stderr = stderrJob.await()
                )
            }
        } catch (cancellation: CancellationException) {
            process.destroy()
            if (process.isAlive) {
                process.destroyForcibly()
            }
            throw cancellation
        }
    }

    override fun findExecutable(name: String): String? {
        val standardPaths = listOf("/usr/bin/$name", "/bin/$name", "/usr/sbin/$name", "/sbin/$name")
        standardPaths.firstOrNull { isExecutable(File(it)) }?.let { return it }

        val pathEnv = System.getenv("PATH").orEmpty()
        return pathEnv.split(File.pathSeparatorChar)
            .asSequence()
            .filter(String::isNotBlank)
            .map { File(it, name) }
            .firstOrNull(::isExecutable)
            ?.absolutePath
    }

    private fun isExecutable(file: File): Boolean = file.isFile && file.canExecute()
}

internal fun readStreamLines(
    inputStream: InputStream,
    onLine: (String) -> Unit
): List<String> {
    val lines = mutableListOf<String>()
    val buffer = StringBuilder()
    inputStream.bufferedReader(StandardCharsets.UTF_8).use { reader ->
        var ch = reader.read()
        while (ch != -1) {
            val c = ch.toChar()
            if (c == '\n' || c == '\r') {
                if (buffer.isNotEmpty()) {
                    val line = buffer.toString()
                    buffer.setLength(0)
                    lines.add(line)
                    onLine(line)
                }
            } else {
                buffer.append(c)
            }
            ch = reader.read()
        }
        if (buffer.isNotEmpty()) {
            val line = buffer.toString()
            lines.add(line)
            onLine(line)
        }
    }
    return lines
}
