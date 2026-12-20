package com.androidvip.ddgui.data.dd

import com.androidvip.ddgui.domain.dd.DdCapabilities
import com.androidvip.ddgui.domain.dd.DdConversion
import com.androidvip.ddgui.domain.dd.DdInputFlag
import com.androidvip.ddgui.domain.dd.DdOutputFlag
import com.androidvip.ddgui.domain.dd.DdRequest
import com.androidvip.ddgui.domain.dd.DdValidationError
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class DdCommandBuilderTest {
    @Test
    fun `given paths and conversions when building command then quotes paths and adds conversions`() {
        // Given
        val request = DdRequest(
            inputPath = "/sdcard/backup image.img",
            outputPath = "/dev/block/by-name/boot",
            conversions = listOf(DdConversion.NO_TRUNCATE, DdConversion.SYNC)
        )

        // When
        val command = DdCommandBuilder.build(request)

        // Then
        assertEquals(
            "dd if='/sdcard/backup image.img' of='/dev/block/by-name/boot' conv=notrunc,sync",
            command
        )
    }

    @Test
    fun `given shell metacharacters when building command then escapes them inside quoted paths`() {
        // Given
        val request = DdRequest(
            inputPath = "/sdcard/it's; still a path.img",
            outputPath = "/tmp/out.img",
            conversions = emptyList()
        )

        // When
        val command = DdCommandBuilder.build(request)

        // Then
        assertEquals(
            "dd if='/sdcard/it'\\''s; still a path.img' of='/tmp/out.img'",
            command
        )
    }

    @Test
    fun `given no conversions when building command then omits conv argument`() {
        // Given
        val request = DdRequest("/input.img", "/output.img", emptyList())

        // When
        val command = DdCommandBuilder.build(request)

        // Then
        assertEquals(
            "dd if='/input.img' of='/output.img'",
            command
        )
    }

    @Test
    fun `given duplicate conversions when building command then keeps unique order`() {
        // Given
        val request = DdRequest(
            "/input.img",
            "/output.img",
            listOf(DdConversion.SWAB, DdConversion.SWAB, DdConversion.FSYNC)
        )

        // When
        val command = DdCommandBuilder.build(request)

        // Then
        assertEquals(
            "dd if='/input.img' of='/output.img' conv=swab,fsync",
            command
        )
    }

    @Test
    fun `given empty input or output when building command then rejects the request`() {
        // Given
        val emptyInput = DdRequest("", "/output.img", emptyList())
        val emptyOutput = DdRequest("/input.img", "", emptyList())

        // When
        val inputError = assertThrows(IllegalArgumentException::class.java) {
            DdCommandBuilder.build(emptyInput)
        }
        val outputError = assertThrows(IllegalArgumentException::class.java) {
            DdCommandBuilder.build(emptyOutput)
        }

        // Then
        assertEquals("Input path must not be empty", inputError.message)
        assertEquals("Output path must not be empty", outputError.message)
    }

    @Test
    fun `given null character in path when building command then rejects the request`() {
        // Given
        val request = DdRequest("/input\u0000.img", "/output.img", emptyList())

        // When
        val error = assertThrows(IllegalArgumentException::class.java) {
            DdCommandBuilder.build(request)
        }

        // Then
        assertEquals("Input path contains a null character", error.message)
    }

    @Test
    fun `given paths with spaces when building arguments then returns unquoted argv tokens`() {
        // Given
        val request = DdRequest(
            inputPath = "/home/user/my disk.img",
            outputPath = "/dev/sdb",
            conversions = listOf(DdConversion.FSYNC, DdConversion.NO_ERROR)
        )

        // When
        val args = DdCommandBuilder.buildArguments(request, ddExecutable = "/bin/dd")

        // Then
        assertEquals(
            listOf(
                "/bin/dd",
                "if=/home/user/my disk.img",
                "of=/dev/sdb",
                "conv=fsync,noerror"
            ),
            args
        )
    }

    @Test
    fun `given valid advanced operands for GNU dd when building then emits bs count skip and seek`() {
        // Given
        val request = DdRequest(
            inputPath = "/home/user/source.iso",
            outputPath = "/dev/sdb",
            conversions = listOf(DdConversion.FSYNC),
            blockSize = "4M",
            count = "100",
            skip = "2",
            seek = "4"
        )

        // When
        val args = DdCommandBuilder.buildArguments(
            request = request,
            ddExecutable = "/usr/bin/dd",
            capabilities = DdCapabilities.GNU_DEFAULT
        )
        val shell = DdCommandBuilder.build(
            request = request,
            capabilities = DdCapabilities.GNU_DEFAULT
        )

        // Then
        assertEquals(
            listOf(
                "/usr/bin/dd",
                "if=/home/user/source.iso",
                "of=/dev/sdb",
                "bs=4M",
                "count=100",
                "skip=2",
                "seek=4",
                "conv=fsync"
            ),
            args
        )
        assertEquals(
            "dd if='/home/user/source.iso' of='/dev/sdb' bs=4M count=100 skip=2 seek=4 conv=fsync",
            shell
        )
    }

    @Test
    fun `given lowercase M suffix on GNU dd when building then rejects without rewriting`() {
        // Given
        val request = DdRequest(
            inputPath = "/input.img",
            outputPath = "/output.img",
            blockSize = "4m"
        )

        // When
        val error = assertThrows(InvalidDdRequestException::class.java) {
            DdCommandBuilder.buildArguments(request, capabilities = DdCapabilities.GNU_DEFAULT)
        }

        // Then
        assertEquals(DdValidationError.UNSUPPORTED_BLOCK_SIZE_SUFFIX, error.reason)
    }

    @Test
    fun `given allowUnverifiedBlockSizeSuffix enabled when building then allows unverified suffix but still rejects unsafe syntax`() {
        // Given
        val allowed = DdRequest(
            inputPath = "/input.img",
            outputPath = "/output.img",
            blockSize = "4M",
            allowUnverifiedBlockSizeSuffix = true
        )
        val unsafe = DdRequest(
            inputPath = "/input.img",
            outputPath = "/output.img",
            blockSize = "4M;rm",
            allowUnverifiedBlockSizeSuffix = true
        )

        // When
        val command = DdCommandBuilder.build(
            allowed,
            capabilities = DdCapabilities.CONSERVATIVE_UNKNOWN
        )
        val error = assertThrows(InvalidDdRequestException::class.java) {
            DdCommandBuilder.build(
                unsafe,
                capabilities = DdCapabilities.CONSERVATIVE_UNKNOWN
            )
        }

        // Then
        assertEquals("dd if='/input.img' of='/output.img' bs=4M", command)
        assertEquals(DdValidationError.INVALID_BLOCK_SIZE, error.reason)
    }

    @Test
    fun `given lowercase m suffix on Toybox dd when building then accepts it`() {
        // Given
        val request = DdRequest(
            inputPath = "/input.img",
            outputPath = "/output.img",
            blockSize = "4m"
        )

        // When
        val command = DdCommandBuilder.build(request, capabilities = DdCapabilities.TOYBOX_DEFAULT)

        // Then
        assertEquals("dd if='/input.img' of='/output.img' bs=4m", command)
    }

    @Test
    fun `given zero block size or non-numeric count when building then rejects request`() {
        // Given
        val zeroBs = DdRequest("/input.img", "/output.img", blockSize = "0")
        val badCount = DdRequest("/input.img", "/output.img", count = "10;rm")
        val negativeSkip = DdRequest("/input.img", "/output.img", skip = "-1")

        // When
        val bsError = assertThrows(InvalidDdRequestException::class.java) {
            DdCommandBuilder.build(zeroBs, capabilities = DdCapabilities.GNU_DEFAULT)
        }
        val countError = assertThrows(InvalidDdRequestException::class.java) {
            DdCommandBuilder.build(badCount, capabilities = DdCapabilities.GNU_DEFAULT)
        }
        val skipError = assertThrows(InvalidDdRequestException::class.java) {
            DdCommandBuilder.build(negativeSkip, capabilities = DdCapabilities.GNU_DEFAULT)
        }

        // Then
        assertEquals(DdValidationError.INVALID_BLOCK_SIZE, bsError.reason)
        assertEquals(DdValidationError.INVALID_COUNT, countError.reason)
        assertEquals(DdValidationError.INVALID_SKIP, skipError.reason)
    }

    @Test
    fun `given ibs obs iflag and oflag when building for Toybox then emits them and rejects unsupported flags`() {
        // Given
        val validRequest = DdRequest(
            inputPath = "/data/in.img",
            outputPath = "/dev/block/boot",
            conversions = listOf(DdConversion.NO_CREAT, DdConversion.FSYNC),
            inputBlockSize = "4k",
            outputBlockSize = "1M",
            inputFlags = listOf(DdInputFlag.DIRECT, DdInputFlag.COUNT_BYTES),
            outputFlags = listOf(DdOutputFlag.DIRECT, DdOutputFlag.SEEK_BYTES)
        )
        val unsupportedFlagRequest = validRequest.copy(
            outputFlags = listOf(DdOutputFlag.DSYNC)
        )

        // When
        val command = DdCommandBuilder.build(validRequest, capabilities = DdCapabilities.TOYBOX_DEFAULT)
        val error = assertThrows(InvalidDdRequestException::class.java) {
            DdCommandBuilder.build(unsupportedFlagRequest, capabilities = DdCapabilities.TOYBOX_DEFAULT)
        }

        // Then
        assertEquals(
            "dd if='/data/in.img' of='/dev/block/boot' ibs=4k obs=1M conv=nocreat,fsync iflag=direct,count_bytes oflag=direct,seek_bytes",
            command
        )
        assertEquals(DdValidationError.UNSUPPORTED_OUTPUT_FLAG, error.reason)
    }
}
