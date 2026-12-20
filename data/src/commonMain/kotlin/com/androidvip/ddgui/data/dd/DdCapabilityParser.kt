package com.androidvip.ddgui.data.dd

import com.androidvip.ddgui.domain.dd.DdCapabilities
import com.androidvip.ddgui.domain.dd.DdConversion
import com.androidvip.ddgui.domain.dd.DdImplementation
import com.androidvip.ddgui.domain.dd.DdInputFlag
import com.androidvip.ddgui.domain.dd.DdOperand
import com.androidvip.ddgui.domain.dd.DdOutputFlag

internal object DdCapabilityParser {
    fun parse(versionOutput: String, helpOutput: String): DdCapabilities {
        val combined = "$versionOutput\n$helpOutput"
        val implementation = detectImplementation(combined)
        val baseline = when (implementation) {
            DdImplementation.GNU -> DdCapabilities.GNU_DEFAULT
            DdImplementation.TOYBOX -> DdCapabilities.TOYBOX_DEFAULT
            DdImplementation.BUSYBOX -> DdCapabilities.BUSYBOX_DEFAULT
            DdImplementation.UNKNOWN -> DdCapabilities.CONSERVATIVE_UNKNOWN
        }

        val parsedOperands = parseOperands(helpOutput)
        val parsedConversions = parseConversions(helpOutput)
        val parsedInputFlags = parseInputFlags(helpOutput, implementation)
        val parsedOutputFlags = parseOutputFlags(helpOutput, implementation)

        return baseline.copy(
            supportedOperands = parsedOperands ?: baseline.supportedOperands,
            supportedConversions = parsedConversions ?: baseline.supportedConversions,
            supportedInputFlags = parsedInputFlags ?: baseline.supportedInputFlags,
            supportedOutputFlags = parsedOutputFlags ?: baseline.supportedOutputFlags
        )
    }

    fun isOptionRejected(output: String): Boolean {
        return output.isNotBlank() && OPTION_REJECTION_PATTERNS.any { it.containsMatchIn(output) }
    }

    fun buildShellOptionProbeScript(capabilities: DdCapabilities): String? {
        val parts = buildList {
            if (capabilities.supportedConversions.isNotEmpty()) {
                val args = capabilities.supportedConversions.joinToString(" ") { it.argument }
                add(
                    "for c in $args; do echo \"${PROBE_PREFIX}conv:\$c\"; " +
                        "LC_ALL=C dd if=/dev/null of=/dev/null count=0 \"conv=\$c\" 2>&1; done"
                )
            }
            if (capabilities.supportedInputFlags.isNotEmpty()) {
                val args = capabilities.supportedInputFlags.joinToString(" ") { it.argument }
                add(
                    "for f in $args; do echo \"${PROBE_PREFIX}iflag:\$f\"; " +
                        "LC_ALL=C dd if=/dev/null of=/dev/null count=0 \"iflag=\$f\" 2>&1; done"
                )
            }
            if (capabilities.supportedOutputFlags.isNotEmpty()) {
                val args = capabilities.supportedOutputFlags.joinToString(" ") { it.argument }
                add(
                    "for f in $args; do echo \"${PROBE_PREFIX}oflag:\$f\"; " +
                        "LC_ALL=C dd if=/dev/null of=/dev/null count=0 \"oflag=\$f\" 2>&1; done"
                )
            }
        }
        return parts.takeIf { it.isNotEmpty() }?.joinToString("; ")
    }

    fun applyShellOptionProbe(capabilities: DdCapabilities, probeOutput: String): DdCapabilities {
        if (!probeOutput.contains(PROBE_PREFIX)) return capabilities

        val rejectedConvs = mutableSetOf<String>()
        val rejectedInputFlags = mutableSetOf<String>()
        val rejectedOutputFlags = mutableSetOf<String>()

        var currentKind: String? = null
        var currentArg: String? = null
        val buffer = StringBuilder()

        fun flush() {
            val kind = currentKind ?: return
            val arg = currentArg ?: return
            if (isOptionRejected(buffer.toString())) {
                when (kind) {
                    "conv" -> rejectedConvs.add(arg)
                    "iflag" -> rejectedInputFlags.add(arg)
                    "oflag" -> rejectedOutputFlags.add(arg)
                }
            }
            buffer.clear()
        }

        probeOutput.lineSequence().forEach { line ->
            if (line.startsWith(PROBE_PREFIX)) {
                flush()
                val descriptor = line.removePrefix(PROBE_PREFIX)
                val sep = descriptor.indexOf(':')
                if (sep > 0) {
                    currentKind = descriptor.substring(0, sep)
                    currentArg = descriptor.substring(sep + 1).trim()
                } else {
                    currentKind = null
                    currentArg = null
                }
            } else if (currentKind != null) {
                buffer.appendLine(line)
            }
        }
        flush()

        return capabilities.copy(
            supportedConversions = capabilities.supportedConversions
                .filterNotTo(linkedSetOf()) { it.argument in rejectedConvs },
            supportedInputFlags = capabilities.supportedInputFlags
                .filterNotTo(linkedSetOf()) { it.argument in rejectedInputFlags },
            supportedOutputFlags = capabilities.supportedOutputFlags
                .filterNotTo(linkedSetOf()) { it.argument in rejectedOutputFlags }
        )
    }

    private const val PROBE_PREFIX = "__DDGUI_PROBE__:"

    private val OPTION_REJECTION_PATTERNS = listOf(
        Regex("""bad\s+(conv|iflag|oflag)=""", RegexOption.IGNORE_CASE),
        Regex("""invalid\s+(conversion|input flag|output flag)""", RegexOption.IGNORE_CASE),
        Regex("""invalid\s+argument\b.*\b(conv|iflag|oflag)\b""", RegexOption.IGNORE_CASE),
        Regex("""(unrecognized|unknown)\s+(operand|conversion|flag)""", RegexOption.IGNORE_CASE)
    )

    private fun detectImplementation(text: String): DdImplementation = when {
        text.contains("coreutils", ignoreCase = true) ||
            text.contains("Free Software Foundation", ignoreCase = true) ||
            text.contains("GNU GPL", ignoreCase = true) -> DdImplementation.GNU

        text.contains("toybox", ignoreCase = true) -> DdImplementation.TOYBOX
        text.contains("BusyBox", ignoreCase = true) -> DdImplementation.BUSYBOX
        else -> DdImplementation.UNKNOWN
    }

    private fun parseOperands(helpOutput: String): Set<DdOperand>? {
        if (helpOutput.isBlank()) return null
        val found = DdOperand.entries.filter { operand ->
            Regex("""(?<![A-Za-z0-9_])${operand.token}=""").containsMatchIn(helpOutput)
        }.toSet()
        return found.takeIf { it.isNotEmpty() }
    }

    private fun parseConversions(helpOutput: String): Set<DdConversion>? {
        if (helpOutput.isBlank() || !helpOutput.contains("conv", ignoreCase = true)) return null
        val section = extractSection(
            helpOutput = helpOutput,
            startMarkers = listOf("Each CONV symbol may be:", "conv="),
            stopMarkers = listOf("Each FLAG symbol may be:", "iflag=", "oflag=", "status=", "Options are:")
        ) ?: helpOutput

        val found = DdConversion.entries.filter { conversion ->
            containsWord(section, conversion.argument)
        }.toSet()
        return found.takeIf { it.isNotEmpty() }
    }

    private fun parseInputFlags(
        helpOutput: String,
        implementation: DdImplementation
    ): Set<DdInputFlag>? {
        if (helpOutput.isBlank()) return null
        if (!helpOutput.contains("iflag", ignoreCase = true)) {
            return emptySet()
        }

        val dedicatedSection = extractSection(
            helpOutput = helpOutput,
            startMarkers = listOf("iflag="),
            stopMarkers = listOf("oflag=", "status=", "conv=", "Options are:")
        )
        val gnuFlagSection = extractSection(
            helpOutput = helpOutput,
            startMarkers = listOf("Each FLAG symbol may be:"),
            stopMarkers = listOf("Sending a USR1", "Options are:")
        )
        val section = gnuFlagSection ?: dedicatedSection ?: return null

        val found = DdInputFlag.entries.filterTo(linkedSetOf()) { flag ->
            containsWord(section, flag.argument)
        }
        // GNU coreutils 9.x supports count_bytes and skip_bytes even when omitted from --help.
        if (implementation == DdImplementation.GNU && found.isNotEmpty()) {
            found.add(DdInputFlag.COUNT_BYTES)
            found.add(DdInputFlag.SKIP_BYTES)
        }
        return found
    }

    private fun parseOutputFlags(
        helpOutput: String,
        implementation: DdImplementation
    ): Set<DdOutputFlag>? {
        if (helpOutput.isBlank()) return null
        if (!helpOutput.contains("oflag", ignoreCase = true)) {
            return emptySet()
        }

        val dedicatedSection = extractSection(
            helpOutput = helpOutput,
            startMarkers = listOf("oflag="),
            stopMarkers = listOf("status=", "conv=", "iflag=", "Options are:")
        )
        val gnuFlagSection = extractSection(
            helpOutput = helpOutput,
            startMarkers = listOf("Each FLAG symbol may be:"),
            stopMarkers = listOf("Sending a USR1", "Options are:")
        )
        val section = gnuFlagSection ?: dedicatedSection ?: return null

        val found = DdOutputFlag.entries.filterTo(linkedSetOf()) { flag ->
            containsWord(section, flag.argument)
        }
        // GNU coreutils 9.x supports seek_bytes even when omitted from --help.
        if (implementation == DdImplementation.GNU && found.isNotEmpty()) {
            found.add(DdOutputFlag.SEEK_BYTES)
        }
        return found
    }

    private fun extractSection(
        helpOutput: String,
        startMarkers: List<String>,
        stopMarkers: List<String>
    ): String? {
        val lines = helpOutput.lines()
        val startIndex = lines.indexOfFirst { line ->
            val trimmed = line.trimStart()
            startMarkers.any { marker -> trimmed.startsWith(marker, ignoreCase = true) }
        }
        if (startIndex < 0) return null

        val collected = mutableListOf(lines[startIndex])
        for (i in (startIndex + 1) until lines.size) {
            val trimmed = lines[i].trimStart()
            if (stopMarkers.any { marker -> trimmed.startsWith(marker, ignoreCase = true) }) {
                break
            }
            collected.add(lines[i])
        }
        return collected.joinToString("\n")
    }

    private fun containsWord(text: String, word: String): Boolean =
        Regex("""(?<![A-Za-z0-9_])${Regex.escape(word)}(?![A-Za-z0-9_])""")
            .containsMatchIn(text)
}
