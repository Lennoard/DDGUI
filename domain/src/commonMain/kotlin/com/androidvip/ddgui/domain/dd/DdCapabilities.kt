package com.androidvip.ddgui.domain.dd

enum class DdImplementation {
    GNU,
    TOYBOX,
    BUSYBOX,
    UNKNOWN
}

enum class DdOperand(val token: String) {
    BLOCK_SIZE("bs"),
    INPUT_BLOCK_SIZE("ibs"),
    OUTPUT_BLOCK_SIZE("obs"),
    COUNT("count"),
    SKIP("skip"),
    SEEK("seek")
}

data class DdCapabilities(
    val implementation: DdImplementation,
    val supportedOperands: Set<DdOperand>,
    val supportedConversions: Set<DdConversion>,
    val supportedInputFlags: Set<DdInputFlag> = emptySet(),
    val supportedOutputFlags: Set<DdOutputFlag> = emptySet(),
    val supportedBlockSizeSuffixes: Set<String>
) {
    companion object {
        val ALL_OPERANDS: Set<DdOperand> = DdOperand.entries.toSet()

        val GNU_BLOCK_SIZE_SUFFIXES: Set<String> = linkedSetOf(
            "c", "w", "b",
            "kB", "K", "KiB",
            "MB", "M", "MiB",
            "GB", "G", "GiB",
            "TB", "T", "TiB",
            "PB", "P", "PiB"
        )

        val TOYBOX_BLOCK_SIZE_SUFFIXES: Set<String> = linkedSetOf(
            "c", "w", "b",
            "k", "K", "kD", "KD",
            "m", "M", "mD", "MD",
            "g", "G", "gD", "GD",
            "t", "T", "tD", "TD",
            "p", "P", "pD", "PD"
        )

        val BUSYBOX_BLOCK_SIZE_SUFFIXES: Set<String> = linkedSetOf(
            "c", "w", "b",
            "k", "K", "kB",
            "M", "MB",
            "G", "GB",
            "T", "TB"
        )

        val CONSERVATIVE_BLOCK_SIZE_SUFFIXES: Set<String> = linkedSetOf("b", "k")

        val GNU_DEFAULT = DdCapabilities(
            implementation = DdImplementation.GNU,
            supportedOperands = ALL_OPERANDS,
            supportedConversions = DdConversion.entries.toSet(),
            supportedInputFlags = DdInputFlag.entries.toSet(),
            supportedOutputFlags = DdOutputFlag.entries.toSet(),
            supportedBlockSizeSuffixes = GNU_BLOCK_SIZE_SUFFIXES
        )

        val TOYBOX_DEFAULT = DdCapabilities(
            implementation = DdImplementation.TOYBOX,
            supportedOperands = ALL_OPERANDS,
            supportedConversions = setOf(
                DdConversion.NO_TRUNCATE,
                DdConversion.NO_ERROR,
                DdConversion.SYNC,
                DdConversion.FSYNC,
                DdConversion.NO_CREAT
            ),
            supportedInputFlags = setOf(
                DdInputFlag.DIRECT,
                DdInputFlag.COUNT_BYTES,
                DdInputFlag.SKIP_BYTES
            ),
            supportedOutputFlags = setOf(
                DdOutputFlag.DIRECT,
                DdOutputFlag.APPEND,
                DdOutputFlag.SEEK_BYTES
            ),
            supportedBlockSizeSuffixes = TOYBOX_BLOCK_SIZE_SUFFIXES
        )

        val BUSYBOX_DEFAULT = DdCapabilities(
            implementation = DdImplementation.BUSYBOX,
            supportedOperands = ALL_OPERANDS,
            supportedConversions = setOf(
                DdConversion.NO_TRUNCATE,
                DdConversion.NO_ERROR,
                DdConversion.SYNC,
                DdConversion.FSYNC,
                DdConversion.SWAB
            ),
            supportedInputFlags = emptySet(),
            supportedOutputFlags = emptySet(),
            supportedBlockSizeSuffixes = BUSYBOX_BLOCK_SIZE_SUFFIXES
        )

        val CONSERVATIVE_UNKNOWN = DdCapabilities(
            implementation = DdImplementation.UNKNOWN,
            supportedOperands = ALL_OPERANDS,
            supportedConversions = setOf(
                DdConversion.NO_TRUNCATE,
                DdConversion.NO_ERROR,
                DdConversion.SYNC,
                DdConversion.SWAB
            ),
            supportedInputFlags = emptySet(),
            supportedOutputFlags = emptySet(),
            supportedBlockSizeSuffixes = CONSERVATIVE_BLOCK_SIZE_SUFFIXES
        )
    }
}
