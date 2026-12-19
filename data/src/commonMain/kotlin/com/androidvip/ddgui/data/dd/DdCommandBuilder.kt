package com.androidvip.ddgui.data.dd

import com.androidvip.ddgui.domain.dd.DdRequest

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
        require(request.inputPath.isNotEmpty()) { "Input path must not be empty" }
        require(request.outputPath.isNotEmpty()) { "Output path must not be empty" }
        require('\u0000' !in request.inputPath) { "Input path contains a null character" }
        require('\u0000' !in request.outputPath) { "Output path contains a null character" }
    }

    private fun quotePath(path: String): String = "'${path.replace("'", "'\\''")}'"
}
