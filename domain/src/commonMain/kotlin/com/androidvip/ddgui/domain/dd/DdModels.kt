package com.androidvip.ddgui.domain.dd

enum class DdConversion(val argument: String) {
    NO_TRUNCATE("notrunc"),
    NO_ERROR("noerror"),
    SYNC("sync"),
    FSYNC("fsync"),
    FDATASYNC("fdatasync"),
    SWAB("swab"),
    SPARSE("sparse"),
    EXCL("excl"),
    NO_CREAT("nocreat")
}

enum class DdInputFlag(val argument: String) {
    DIRECT("direct"),
    COUNT_BYTES("count_bytes"),
    SKIP_BYTES("skip_bytes"),
    FULLBLOCK("fullblock")
}

enum class DdOutputFlag(val argument: String) {
    DIRECT("direct"),
    APPEND("append"),
    SEEK_BYTES("seek_bytes"),
    DSYNC("dsync"),
    SYNC("sync")
}

data class DdRequest(
    val inputPath: String,
    val outputPath: String,
    val conversions: List<DdConversion> = emptyList(),
    val blockSize: String? = null,
    val inputBlockSize: String? = null,
    val outputBlockSize: String? = null,
    val count: String? = null,
    val skip: String? = null,
    val seek: String? = null,
    val inputFlags: List<DdInputFlag> = emptyList(),
    val outputFlags: List<DdOutputFlag> = emptyList(),
    val allowUnverifiedBlockSizeSuffix: Boolean = false
)

sealed interface RootAccess {
    data object Granted : RootAccess
    data object OnDemand : RootAccess
    data object Denied : RootAccess
}

enum class DdValidationError {
    EMPTY_INPUT,
    EMPTY_OUTPUT,
    NULL_CHARACTER_IN_INPUT,
    NULL_CHARACTER_IN_OUTPUT,
    INVALID_BLOCK_SIZE,
    UNSUPPORTED_BLOCK_SIZE_SUFFIX,
    INVALID_COUNT,
    INVALID_SKIP,
    INVALID_SEEK,
    UNSUPPORTED_OPERAND,
    UNSUPPORTED_CONVERSION,
    UNSUPPORTED_INPUT_FLAG,
    UNSUPPORTED_OUTPUT_FLAG,
    UNKNOWN
}

sealed interface DdExecutionResult {
    data class Completed(
        val exitCode: Int,
        val stdout: List<String>,
        val stderr: List<String>
    ) : DdExecutionResult

    data object RootDenied : DdExecutionResult
    data object ElevationCancelled : DdExecutionResult
    data class InvalidRequest(
        val reason: DdValidationError = DdValidationError.UNKNOWN,
        val message: String = ""
    ) : DdExecutionResult
}

interface DdRepository {
    suspend fun checkRootAccess(): RootAccess

    suspend fun detectCapabilities(): DdCapabilities

    suspend fun execute(
        request: DdRequest,
        onOutput: (String) -> Unit
    ): DdExecutionResult
}
