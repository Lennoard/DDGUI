package com.androidvip.ddgui.data.dd

import com.androidvip.ddgui.domain.dd.DdRequest
import com.androidvip.ddgui.domain.dd.DdValidationError

internal class InvalidDdRequestException(
    val reason: DdValidationError,
    override val message: String
) : IllegalArgumentException(message)

internal object DdCommandBuilder {
    fun buildArguments(request: DdRequest, ddExecutable: String = "dd"): List<String> {
        validate(request)

        return buildList {
            add(ddExecutable)
            add("if=${request.inputPath}")
            add("of=${request.outputPath}")

            val conversions = request.conversions.distinct()
            if (conversions.isNotEmpty()) {
                add("conv=${conversions.joinToString(",") { it.argument }}")
            }
        }
    }

    fun build(request: DdRequest): String {
        validate(request)

        return buildString {
            append("dd if=").append(quotePath(request.inputPath))
            append(" of=").append(quotePath(request.outputPath))

            val conversions = request.conversions.distinct()
            if (conversions.isNotEmpty()) {
                append(" conv=")
                append(conversions.joinToString(",") { it.argument })
            }
        }
    }

    private fun validate(request: DdRequest) {
        if (request.inputPath.isEmpty()) {
            throw InvalidDdRequestException(
                DdValidationError.EMPTY_INPUT,
                "Input path must not be empty"
            )
        }
        if (request.outputPath.isEmpty()) {
            throw InvalidDdRequestException(
                DdValidationError.EMPTY_OUTPUT,
                "Output path must not be empty"
            )
        }
        if ('\u0000' in request.inputPath) {
            throw InvalidDdRequestException(
                DdValidationError.NULL_CHARACTER_IN_INPUT,
                "Input path contains a null character"
            )
        }
        if ('\u0000' in request.outputPath) {
            throw InvalidDdRequestException(
                DdValidationError.NULL_CHARACTER_IN_OUTPUT,
                "Output path contains a null character"
            )
        }
    }

    private fun quotePath(path: String): String = "'${path.replace("'", "'\\''")}'"
}
