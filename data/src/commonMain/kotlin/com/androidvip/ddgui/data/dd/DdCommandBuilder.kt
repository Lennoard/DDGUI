package com.androidvip.ddgui.data.dd

import com.androidvip.ddgui.domain.dd.DdCapabilities
import com.androidvip.ddgui.domain.dd.DdRequest
import com.androidvip.ddgui.domain.dd.DdRequestValidator
import com.androidvip.ddgui.domain.dd.DdValidationError

internal class InvalidDdRequestException(
    val reason: DdValidationError,
    override val message: String
) : IllegalArgumentException(message)

internal object DdCommandBuilder {
    fun buildArguments(
        request: DdRequest,
        ddExecutable: String = "dd",
        capabilities: DdCapabilities? = null
    ): List<String> {
        validate(request, capabilities)

        return buildList {
            add(ddExecutable)
            add("if=${request.inputPath}")
            add("of=${request.outputPath}")
            request.blockSize?.trim()?.takeIf { it.isNotEmpty() }?.let { add("bs=$it") }
            request.inputBlockSize?.trim()?.takeIf { it.isNotEmpty() }?.let { add("ibs=$it") }
            request.outputBlockSize?.trim()?.takeIf { it.isNotEmpty() }?.let { add("obs=$it") }
            request.count?.trim()?.takeIf { it.isNotEmpty() }?.let { add("count=$it") }
            request.skip?.trim()?.takeIf { it.isNotEmpty() }?.let { add("skip=$it") }
            request.seek?.trim()?.takeIf { it.isNotEmpty() }?.let { add("seek=$it") }

            val conversions = request.conversions.distinct()
            if (conversions.isNotEmpty()) {
                add("conv=${conversions.joinToString(",") { it.argument }}")
            }

            val inputFlags = request.inputFlags.distinct()
            if (inputFlags.isNotEmpty()) {
                add("iflag=${inputFlags.joinToString(",") { it.argument }}")
            }

            val outputFlags = request.outputFlags.distinct()
            if (outputFlags.isNotEmpty()) {
                add("oflag=${outputFlags.joinToString(",") { it.argument }}")
            }
        }
    }

    fun build(
        request: DdRequest,
        capabilities: DdCapabilities? = null
    ): String {
        validate(request, capabilities)

        return buildString {
            append("dd if=").append(quotePath(request.inputPath))
            append(" of=").append(quotePath(request.outputPath))
            request.blockSize?.trim()?.takeIf { it.isNotEmpty() }?.let { append(" bs=").append(it) }
            request.inputBlockSize?.trim()?.takeIf { it.isNotEmpty() }?.let { append(" ibs=").append(it) }
            request.outputBlockSize?.trim()?.takeIf { it.isNotEmpty() }?.let { append(" obs=").append(it) }
            request.count?.trim()?.takeIf { it.isNotEmpty() }?.let { append(" count=").append(it) }
            request.skip?.trim()?.takeIf { it.isNotEmpty() }?.let { append(" skip=").append(it) }
            request.seek?.trim()?.takeIf { it.isNotEmpty() }?.let { append(" seek=").append(it) }

            val conversions = request.conversions.distinct()
            if (conversions.isNotEmpty()) {
                append(" conv=")
                append(conversions.joinToString(",") { it.argument })
            }

            val inputFlags = request.inputFlags.distinct()
            if (inputFlags.isNotEmpty()) {
                append(" iflag=")
                append(inputFlags.joinToString(",") { it.argument })
            }

            val outputFlags = request.outputFlags.distinct()
            if (outputFlags.isNotEmpty()) {
                append(" oflag=")
                append(outputFlags.joinToString(",") { it.argument })
            }
        }
    }

    private fun validate(request: DdRequest, capabilities: DdCapabilities?) {
        val firstIssue = DdRequestValidator.validate(request, capabilities).firstOrNull()
        if (firstIssue != null) {
            throw InvalidDdRequestException(
                reason = firstIssue.error,
                message = firstIssue.detail.ifBlank { firstIssue.error.name }
            )
        }
    }

    private fun quotePath(path: String): String = "'${path.replace("'", "'\\''")}'"
}
