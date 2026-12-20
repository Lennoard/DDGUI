package com.androidvip.ddgui.domain.dd

data class DdValidationIssue(
    val error: DdValidationError,
    val operand: DdOperand? = null,
    val detail: String = ""
)

object DdRequestValidator {
    private val blockSizeRegex = Regex("^([0-9]+)([A-Za-z]*)$")
    private val nonNegativeIntRegex = Regex("^[0-9]+$")

    fun validate(
        request: DdRequest,
        capabilities: DdCapabilities? = null
    ): List<DdValidationIssue> = buildList {
        if (request.inputPath.isEmpty()) {
            add(DdValidationIssue(DdValidationError.EMPTY_INPUT, detail = "Input path must not be empty"))
        } else if ('\u0000' in request.inputPath) {
            add(
                DdValidationIssue(
                    DdValidationError.NULL_CHARACTER_IN_INPUT,
                    detail = "Input path contains a null character"
                )
            )
        }

        if (request.outputPath.isEmpty()) {
            add(DdValidationIssue(DdValidationError.EMPTY_OUTPUT, detail = "Output path must not be empty"))
        } else if ('\u0000' in request.outputPath) {
            add(
                DdValidationIssue(
                    DdValidationError.NULL_CHARACTER_IN_OUTPUT,
                    detail = "Output path contains a null character"
                )
            )
        }

        validateBlockSize(
            raw = request.blockSize,
            capabilities = capabilities,
            allowUnverifiedSuffix = request.allowUnverifiedBlockSizeSuffix,
            operand = DdOperand.BLOCK_SIZE
        )?.let(::add)
        validateBlockSize(
            raw = request.inputBlockSize,
            capabilities = capabilities,
            allowUnverifiedSuffix = request.allowUnverifiedBlockSizeSuffix,
            operand = DdOperand.INPUT_BLOCK_SIZE
        )?.let(::add)
        validateBlockSize(
            raw = request.outputBlockSize,
            capabilities = capabilities,
            allowUnverifiedSuffix = request.allowUnverifiedBlockSizeSuffix,
            operand = DdOperand.OUTPUT_BLOCK_SIZE
        )?.let(::add)
        validateNonNegativeOperand(
            raw = request.count,
            operand = DdOperand.COUNT,
            invalidError = DdValidationError.INVALID_COUNT,
            capabilities = capabilities
        )?.let(::add)
        validateNonNegativeOperand(
            raw = request.skip,
            operand = DdOperand.SKIP,
            invalidError = DdValidationError.INVALID_SKIP,
            capabilities = capabilities
        )?.let(::add)
        validateNonNegativeOperand(
            raw = request.seek,
            operand = DdOperand.SEEK,
            invalidError = DdValidationError.INVALID_SEEK,
            capabilities = capabilities
        )?.let(::add)

        if (capabilities != null) {
            request.conversions.firstOrNull { it !in capabilities.supportedConversions }
                ?.let { unsupported ->
                    add(
                        DdValidationIssue(
                            error = DdValidationError.UNSUPPORTED_CONVERSION,
                            detail = unsupported.argument
                        )
                    )
                }
            request.inputFlags.firstOrNull { it !in capabilities.supportedInputFlags }
                ?.let { unsupported ->
                    add(
                        DdValidationIssue(
                            error = DdValidationError.UNSUPPORTED_INPUT_FLAG,
                            detail = unsupported.argument
                        )
                    )
                }
            request.outputFlags.firstOrNull { it !in capabilities.supportedOutputFlags }
                ?.let { unsupported ->
                    add(
                        DdValidationIssue(
                            error = DdValidationError.UNSUPPORTED_OUTPUT_FLAG,
                            detail = unsupported.argument
                        )
                    )
                }
        }
    }

    fun validateBlockSize(
        raw: String?,
        capabilities: DdCapabilities? = null,
        allowUnverifiedSuffix: Boolean = false,
        operand: DdOperand = DdOperand.BLOCK_SIZE
    ): DdValidationIssue? {
        val value = raw?.trim().orEmpty()
        if (value.isEmpty()) return null

        if (capabilities != null && operand !in capabilities.supportedOperands) {
            return DdValidationIssue(
                error = DdValidationError.UNSUPPORTED_OPERAND,
                operand = operand,
                detail = operand.token
            )
        }

        val match = blockSizeRegex.matchEntire(value)
            ?: return DdValidationIssue(
                error = DdValidationError.INVALID_BLOCK_SIZE,
                operand = operand,
                detail = value
            )

        val number = match.groupValues[1].toLongOrNull()
        if (number == null || number <= 0L) {
            return DdValidationIssue(
                error = DdValidationError.INVALID_BLOCK_SIZE,
                operand = operand,
                detail = value
            )
        }

        val suffix = match.groupValues[2]
        if (suffix.isNotEmpty() && !allowUnverifiedSuffix) {
            val allowedSuffixes = capabilities?.supportedBlockSizeSuffixes
                ?: DdCapabilities.CONSERVATIVE_BLOCK_SIZE_SUFFIXES
            if (suffix !in allowedSuffixes) {
                return DdValidationIssue(
                    error = DdValidationError.UNSUPPORTED_BLOCK_SIZE_SUFFIX,
                    operand = operand,
                    detail = suffix
                )
            }
        }

        return null
    }

    fun validateNonNegativeOperand(
        raw: String?,
        operand: DdOperand,
        invalidError: DdValidationError,
        capabilities: DdCapabilities? = null
    ): DdValidationIssue? {
        val value = raw?.trim().orEmpty()
        if (value.isEmpty()) return null

        if (capabilities != null && operand !in capabilities.supportedOperands) {
            return DdValidationIssue(
                error = DdValidationError.UNSUPPORTED_OPERAND,
                operand = operand,
                detail = operand.token
            )
        }

        if (!nonNegativeIntRegex.matches(value) || value.toLongOrNull() == null) {
            return DdValidationIssue(
                error = invalidError,
                operand = operand,
                detail = value
            )
        }

        return null
    }
}
