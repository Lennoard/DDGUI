package com.androidvip.ddgui.data.dd

import com.androidvip.ddgui.domain.dd.DdConversion
import com.androidvip.ddgui.domain.dd.DdImplementation
import com.androidvip.ddgui.domain.dd.DdInputFlag
import com.androidvip.ddgui.domain.dd.DdOperand
import com.androidvip.ddgui.domain.dd.DdOutputFlag
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DdCapabilityParserTest {
    @Test
    fun `given GNU coreutils output when parsing then detects GNU operands convs flags and suffixes`() {
        // Given
        val version = "dd (coreutils) 9.12\nCopyright (C) 2026 Free Software Foundation, Inc."
        val help = """
            Usage: dd [OPERAND]...
              bs=BYTES
              ibs=BYTES
              obs=BYTES
              count=N
              iflag=FLAGS
              oflag=FLAGS
              seek=N
              skip=N
              conv=CONVS
            Each CONV symbol may be:
              sparse
              swab
              sync
              excl
              nocreat
              notrunc
              noerror
              fdatasync
              fsync
            Each FLAG symbol may be:
              append
              direct
              dsync
              sync
              fullblock
            Options are:
        """.trimIndent()

        // When
        val capabilities = DdCapabilityParser.parse(version, help)

        // Then
        assertEquals(DdImplementation.GNU, capabilities.implementation)
        assertEquals(DdOperand.entries.toSet(), capabilities.supportedOperands)
        assertEquals(DdConversion.entries.toSet(), capabilities.supportedConversions)
        assertEquals(DdInputFlag.entries.toSet(), capabilities.supportedInputFlags)
        assertEquals(DdOutputFlag.entries.toSet(), capabilities.supportedOutputFlags)
        assertTrue("M" in capabilities.supportedBlockSizeSuffixes)
        assertTrue("MiB" in capabilities.supportedBlockSizeSuffixes)
        assertFalse("m" in capabilities.supportedBlockSizeSuffixes)
    }

    @Test
    fun `given Android Toybox 0_8_13 dd help output when parsing then detects exact Toybox operands convs and flags`() {
        // Given
        val version = "dd: Unknown option 'version' (see \"dd --help\")"
        val help = """
            Toybox 0.8.13-android multicall binary (see toybox --help)

            usage: dd [if|of=FILE] [ibs|obs|bs|count|seek|skip=N] [conv|status|iflag|oflag=FLAG[,FLAG...]]

            Copy/convert blocks of data from input to output, with the following
            keyword=value modifiers (and their default values):

            if=FILE Read FILE (stdin)     of=FILE Write to FILE (stdout)
              bs=N  Block size in bytes (512) count=N Stop after copying N blocks (all)
              ibs=N Input block size (bs=)    obs=N Output block size (bs=)
              skip=N Skip N input blocks (0)  seek=N Skip N output blocks (0)

            iflag=
              count_bytes count=N is in bytes  direct  Skip caches
              skip_bytes  skip=N is in bytes
            oflag=
              append      Append to file       direct  Skip caches
              seek_bytes  seek=N is in bytes
            status=noxfer,none                 don't show transfer rate, no summary info
            conv=
              notrunc Don't truncate output   noerror Continue after read errors
              sync    Zero pad short reads    fsync   Flush output to disk at end
              sparse  Seek past zeroed output excl    Fail if output file exists
              nocreat Fail if of=FILE missing
        """.trimIndent()

        // When
        val capabilities = DdCapabilityParser.parse(version, help)

        // Then
        assertEquals(DdImplementation.TOYBOX, capabilities.implementation)
        assertEquals(DdOperand.entries.toSet(), capabilities.supportedOperands)
        assertEquals(
            setOf(
                DdConversion.NO_TRUNCATE,
                DdConversion.NO_ERROR,
                DdConversion.SYNC,
                DdConversion.FSYNC,
                DdConversion.SPARSE,
                DdConversion.EXCL,
                DdConversion.NO_CREAT
            ),
            capabilities.supportedConversions
        )
        assertEquals(
            setOf(DdInputFlag.DIRECT, DdInputFlag.COUNT_BYTES, DdInputFlag.SKIP_BYTES),
            capabilities.supportedInputFlags
        )
        assertEquals(
            setOf(DdOutputFlag.DIRECT, DdOutputFlag.APPEND, DdOutputFlag.SEEK_BYTES),
            capabilities.supportedOutputFlags
        )
        assertTrue("M" in capabilities.supportedBlockSizeSuffixes)
        assertTrue("m" in capabilities.supportedBlockSizeSuffixes)
    }

    @Test
    fun `given BusyBox minimal help without iflag or oflag when parsing then omits flags and undocumented conversions`() {
        // Given
        val version = "BusyBox v1.36.1 (2025-01-01)"
        val help = """
            BusyBox v1.36.1 multi-call binary.
            Usage: dd [if=FILE] [of=FILE] [bs=N] [count=N] [skip=N] [seek=N]
                   [conv=notrunc|noerror|sync]
        """.trimIndent()

        // When
        val capabilities = DdCapabilityParser.parse(version, help)

        // Then
        assertEquals(DdImplementation.BUSYBOX, capabilities.implementation)
        assertEquals(
            setOf(DdOperand.BLOCK_SIZE, DdOperand.COUNT, DdOperand.SKIP, DdOperand.SEEK),
            capabilities.supportedOperands
        )
        assertEquals(
            setOf(DdConversion.NO_TRUNCATE, DdConversion.NO_ERROR, DdConversion.SYNC),
            capabilities.supportedConversions
        )
        assertEquals(emptySet<DdInputFlag>(), capabilities.supportedInputFlags)
        assertEquals(emptySet<DdOutputFlag>(), capabilities.supportedOutputFlags)
        assertTrue("M" in capabilities.supportedBlockSizeSuffixes)
        assertFalse("m" in capabilities.supportedBlockSizeSuffixes)
    }

    @Test
    fun `given unknown output when parsing then falls back to conservative baseline`() {
        // Given / When
        val capabilities = DdCapabilityParser.parse("dd: unrecognized option", "")

        // Then
        assertEquals(DdImplementation.UNKNOWN, capabilities.implementation)
        assertEquals(setOf("b", "k"), capabilities.supportedBlockSizeSuffixes)
        assertEquals(emptySet<DdInputFlag>(), capabilities.supportedInputFlags)
        assertEquals(emptySet<DdOutputFlag>(), capabilities.supportedOutputFlags)
    }

    @Test
    fun `given Toybox 0_8_13 dry-run probe rejecting sparse and excl when applied then filters broken options while preserving valid ones`() {
        // Given
        val parsed = DdCapabilityParser.parse(
            versionOutput = "dd: Unknown option 'version'",
            helpOutput = """
                Toybox 0.8.13-android multicall binary
                iflag=
                  count_bytes count=N is in bytes  direct  Skip caches
                  skip_bytes  skip=N is in bytes
                oflag=
                  append      Append to file       direct  Skip caches
                  seek_bytes  seek=N is in bytes
                conv=
                  notrunc Don't truncate output   noerror Continue after read errors
                  sync    Zero pad short reads    fsync   Flush output to disk at end
                  sparse  Seek past zeroed output excl    Fail if output file exists
                  nocreat Fail if of=FILE missing
            """.trimIndent()
        )
        val probeOutput = """
            __DDGUI_PROBE__:conv:notrunc
            0+0 records in
            __DDGUI_PROBE__:conv:noerror
            0+0 records in
            __DDGUI_PROBE__:conv:sync
            0+0 records in
            __DDGUI_PROBE__:conv:fsync
            dd: /dev/null: fsync: Invalid argument
            __DDGUI_PROBE__:conv:sparse
            dd: bad conv=sparse
            __DDGUI_PROBE__:conv:excl
            dd: bad conv=excl
            __DDGUI_PROBE__:conv:nocreat
            0+0 records in
            __DDGUI_PROBE__:iflag:direct
            dd: /dev/null: Invalid argument
            __DDGUI_PROBE__:iflag:count_bytes
            0+0 records in
            __DDGUI_PROBE__:iflag:skip_bytes
            0+0 records in
            __DDGUI_PROBE__:oflag:direct
            dd: /dev/null: Invalid argument
            __DDGUI_PROBE__:oflag:append
            0+0 records in
            __DDGUI_PROBE__:oflag:seek_bytes
            0+0 records in
        """.trimIndent()

        // When
        val verified = DdCapabilityParser.applyShellOptionProbe(parsed, probeOutput)

        // Then
        assertEquals(
            setOf(
                DdConversion.NO_TRUNCATE,
                DdConversion.NO_ERROR,
                DdConversion.SYNC,
                DdConversion.FSYNC,
                DdConversion.NO_CREAT
            ),
            verified.supportedConversions
        )
        assertEquals(
            setOf(DdInputFlag.DIRECT, DdInputFlag.COUNT_BYTES, DdInputFlag.SKIP_BYTES),
            verified.supportedInputFlags
        )
        assertEquals(
            setOf(DdOutputFlag.DIRECT, DdOutputFlag.APPEND, DdOutputFlag.SEEK_BYTES),
            verified.supportedOutputFlags
        )
    }

    @Test
    fun `given GNU dd dry-run output for excl and direct on dev null then does not treat IO error as option rejection`() {
        assertFalse(DdCapabilityParser.isOptionRejected("dd: failed to open '/dev/null': File exists"))
        assertFalse(DdCapabilityParser.isOptionRejected("dd: failed to open '/dev/null': Invalid argument"))
        assertFalse(DdCapabilityParser.isOptionRejected("dd: fsync failed for '/dev/null': Invalid argument"))
        assertTrue(DdCapabilityParser.isOptionRejected("dd: invalid conversion: 'bogus'"))
        assertTrue(DdCapabilityParser.isOptionRejected("dd: invalid input flag: 'bogus'"))
        assertTrue(DdCapabilityParser.isOptionRejected("dd: invalid output flag: 'bogus'"))
        assertTrue(DdCapabilityParser.isOptionRejected("dd: bad conv=sparse"))
        assertTrue(DdCapabilityParser.isOptionRejected("dd: invalid argument 'foo' to 'conv'"))
    }
}
