package com.androidvip.ddgui.data.dd

import com.androidvip.ddgui.domain.dd.DdExecutionResult
import com.androidvip.ddgui.domain.dd.DdRepository
import com.androidvip.ddgui.domain.dd.DdRequest
import com.androidvip.ddgui.domain.dd.RootAccess
import java.nio.file.Files
import java.nio.file.Path

internal fun interface ElevationDecider {
    fun requiresElevation(request: DdRequest): Boolean
}

internal object DefaultLinuxElevationDecider : ElevationDecider {
    override fun requiresElevation(request: DdRequest): Boolean {
        val input = runCatching { Path.of(request.inputPath) }.getOrNull() ?: return true
        val output = runCatching { Path.of(request.outputPath) }.getOrNull() ?: return true

        val inputNeedsRoot = !Files.isRegularFile(input) || !Files.isReadable(input)
        val outputNeedsRoot = when {
            Files.exists(output) -> !Files.isRegularFile(output) || !Files.isWritable(output)
            else -> {
                val parent = output.toAbsolutePath().parent
                parent == null || !Files.isWritable(parent)
            }
        }
        return inputNeedsRoot || outputNeedsRoot
    }
}

class LinuxDdRepository internal constructor(
    private val processRunner: LinuxProcessRunner,
    private val elevationDecider: ElevationDecider = DefaultLinuxElevationDecider
) : DdRepository {

    override suspend fun checkRootAccess(): RootAccess = RootAccess.OnDemand

    override suspend fun execute(
        request: DdRequest,
        onOutput: (String) -> Unit
    ): DdExecutionResult {
        val ddBinary = processRunner.findExecutable("dd") ?: "/bin/dd"
        val ddArgs = try {
            DdCommandBuilder.buildArguments(request, ddExecutable = ddBinary)
        } catch (exception: InvalidDdRequestException) {
            return DdExecutionResult.InvalidRequest(
                reason = exception.reason,
                message = exception.message
            )
        } catch (exception: IllegalArgumentException) {
            return DdExecutionResult.InvalidRequest(
                message = exception.message.orEmpty()
            )
        }

        val needsElevation = elevationDecider.requiresElevation(request)
        val command = if (needsElevation) {
            val pkexec = processRunner.findExecutable("pkexec")
                ?: return DdExecutionResult.RootDenied
            listOf(pkexec) + ddArgs
        } else {
            ddArgs
        }

        val result = processRunner.run(command, onOutput)
        if (needsElevation && (result.exitCode == PKEXEC_DISMISSED_CODE || result.exitCode == PKEXEC_NOT_AUTHORIZED_CODE)) {
            return DdExecutionResult.ElevationCancelled
        }

        return DdExecutionResult.Completed(
            exitCode = result.exitCode,
            stdout = result.stdout,
            stderr = result.stderr
        )
    }

    private companion object {
        const val PKEXEC_DISMISSED_CODE = 126
        const val PKEXEC_NOT_AUTHORIZED_CODE = 127
    }
}
