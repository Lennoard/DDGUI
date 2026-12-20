package com.androidvip.ddgui.data.dd

import com.androidvip.ddgui.domain.dd.DdCapabilities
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
    private var cachedCapabilities: DdCapabilities? = null

    override suspend fun checkRootAccess(): RootAccess = RootAccess.OnDemand

    override suspend fun detectCapabilities(): DdCapabilities {
        cachedCapabilities?.let { return it }

        val ddBinary = processRunner.findExecutable("dd") ?: "/bin/dd"
        val versionText = runProbe(listOf(ddBinary, "--version"))
        val helpText = runProbe(listOf(ddBinary, "--help"))
        val parsed = DdCapabilityParser.parse(versionText, helpText)
        val detected = verifySupportedOptions(ddBinary, parsed)
        cachedCapabilities = detected
        return detected
    }

    private suspend fun verifySupportedOptions(
        ddBinary: String,
        capabilities: DdCapabilities
    ): DdCapabilities {
        val verifiedConversions = capabilities.supportedConversions.filterTo(linkedSetOf()) { conv ->
            val output = runProbe(
                listOf(ddBinary, "if=/dev/null", "of=/dev/null", "count=0", "conv=${conv.argument}")
            )
            !DdCapabilityParser.isOptionRejected(output)
        }
        val verifiedInputFlags = capabilities.supportedInputFlags.filterTo(linkedSetOf()) { flag ->
            val output = runProbe(
                listOf(ddBinary, "if=/dev/null", "of=/dev/null", "count=0", "iflag=${flag.argument}")
            )
            !DdCapabilityParser.isOptionRejected(output)
        }
        val verifiedOutputFlags = capabilities.supportedOutputFlags.filterTo(linkedSetOf()) { flag ->
            val output = runProbe(
                listOf(ddBinary, "if=/dev/null", "of=/dev/null", "count=0", "oflag=${flag.argument}")
            )
            !DdCapabilityParser.isOptionRejected(output)
        }
        return capabilities.copy(
            supportedConversions = verifiedConversions,
            supportedInputFlags = verifiedInputFlags,
            supportedOutputFlags = verifiedOutputFlags
        )
    }

    override suspend fun execute(
        request: DdRequest,
        onOutput: (String) -> Unit
    ): DdExecutionResult {
        val ddBinary = processRunner.findExecutable("dd") ?: "/bin/dd"
        val capabilities = detectCapabilities()
        val ddArgs = try {
            DdCommandBuilder.buildArguments(
                request = request,
                ddExecutable = ddBinary,
                capabilities = capabilities
            )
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

        val result = processRunner.run(command = command, onOutput = onOutput)
        if (needsElevation &&
            (result.exitCode == PKEXEC_DISMISSED_CODE || result.exitCode == PKEXEC_NOT_AUTHORIZED_CODE)
        ) {
            return DdExecutionResult.ElevationCancelled
        }

        return DdExecutionResult.Completed(
            exitCode = result.exitCode,
            stdout = result.stdout,
            stderr = result.stderr
        )
    }

    private suspend fun runProbe(command: List<String>): String = try {
        val result = processRunner.run(
            command = command,
            environment = mapOf("LC_ALL" to "C"),
            onOutput = {}
        )
        (result.stdout + result.stderr).joinToString("\n")
    } catch (_: Exception) {
        ""
    }

    private companion object {
        const val PKEXEC_DISMISSED_CODE = 126
        const val PKEXEC_NOT_AUTHORIZED_CODE = 127
    }
}
