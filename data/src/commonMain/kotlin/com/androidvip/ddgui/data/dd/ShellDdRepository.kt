package com.androidvip.ddgui.data.dd

import com.androidvip.ddgui.domain.dd.DdCapabilities
import com.androidvip.ddgui.domain.dd.DdExecutionResult
import com.androidvip.ddgui.domain.dd.DdRepository
import com.androidvip.ddgui.domain.dd.DdRequest
import com.androidvip.ddgui.domain.dd.RootAccess

class ShellDdRepository internal constructor(
    private val shell: RootShellDataSource
) : DdRepository {
    private var cachedCapabilities: DdCapabilities? = null

    override suspend fun checkRootAccess(): RootAccess =
        if (shell.hasRootAccess()) RootAccess.Granted else RootAccess.Denied

    override suspend fun detectCapabilities(): DdCapabilities {
        cachedCapabilities?.let { return it }
        if (!shell.hasRootAccess()) return DdCapabilities.CONSERVATIVE_UNKNOWN

        val versionText = runProbe("LC_ALL=C dd --version 2>&1")
        val helpText = runProbe("LC_ALL=C dd --help 2>&1")
        val parsed = DdCapabilityParser.parse(versionText, helpText)
        val probeScript = DdCapabilityParser.buildShellOptionProbeScript(parsed)
        val detected = if (probeScript != null) {
            DdCapabilityParser.applyShellOptionProbe(parsed, runProbe(probeScript))
        } else {
            parsed
        }
        cachedCapabilities = detected
        return detected
    }

    override suspend fun execute(
        request: DdRequest,
        onOutput: (String) -> Unit
    ): DdExecutionResult {
        if (!shell.hasRootAccess()) return DdExecutionResult.RootDenied

        val capabilities = detectCapabilities()
        val command = try {
            DdCommandBuilder.build(request, capabilities = capabilities)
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

        val result = shell.execute(command, onOutput)
        return DdExecutionResult.Completed(
            exitCode = result.exitCode,
            stdout = result.stdout,
            stderr = result.stderr
        )
    }

    private suspend fun runProbe(command: String): String = try {
        val result = shell.execute(command) {}
        (result.stdout + result.stderr).joinToString("\n")
    } catch (_: Exception) {
        ""
    }
}
