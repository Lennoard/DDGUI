package com.androidvip.ddgui.data.dd

import com.androidvip.ddgui.domain.dd.DdConversion
import com.androidvip.ddgui.domain.dd.DdExecutionResult
import com.androidvip.ddgui.domain.dd.DdImplementation
import com.androidvip.ddgui.domain.dd.DdRequest
import com.androidvip.ddgui.domain.dd.DdValidationError
import com.androidvip.ddgui.domain.dd.RootAccess
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.nio.charset.StandardCharsets

class LinuxDdRepositoryTest {
    private fun stubGnuProbes(runner: LinuxProcessRunner) {
        every { runner.findExecutable("dd") } returns "/usr/bin/dd"
        coEvery {
            runner.run(listOf("/usr/bin/dd", "--version"), mapOf("LC_ALL" to "C"), any())
        } returns ShellCommandResult(0, listOf("dd (coreutils) 9.12"), emptyList())
        coEvery {
            runner.run(listOf("/usr/bin/dd", "--help"), mapOf("LC_ALL" to "C"), any())
        } returns ShellCommandResult(
            0,
            listOf("bs=BYTES count=N skip=N seek=N conv=CONVS notrunc noerror sync fsync swab"),
            emptyList()
        )
        coEvery {
            runner.run(
                match { it.size == 5 && it[1] == "if=/dev/null" && it[2] == "of=/dev/null" },
                mapOf("LC_ALL" to "C"),
                any()
            )
        } returns ShellCommandResult(0, emptyList(), emptyList())
    }

    @Test
    fun `given linux environment when checking root access then reports on-demand elevation`() = runTest {
        // Given
        val runner = mockk<LinuxProcessRunner>()
        val repository = LinuxDdRepository(runner)

        // When
        val access = repository.checkRootAccess()

        // Then
        assertEquals(RootAccess.OnDemand, access)
    }

    @Test
    fun `given GNU dd when detecting capabilities then parses GNU implementation`() = runTest {
        // Given
        val runner = mockk<LinuxProcessRunner>()
        stubGnuProbes(runner)
        val repository = LinuxDdRepository(runner)

        // When
        val capabilities = repository.detectCapabilities()

        // Then
        assertEquals(DdImplementation.GNU, capabilities.implementation)
        assertTrue("MiB" in capabilities.supportedBlockSizeSuffixes)
    }

    @Test
    fun `given user-accessible regular files when executing then runs dd directly without pkexec`() = runTest {
        // Given
        val runner = mockk<LinuxProcessRunner>()
        stubGnuProbes(runner)
        coEvery {
            runner.run(
                listOf(
                    "/usr/bin/dd",
                    "if=/home/user/source.img",
                    "of=/home/user/dest.img",
                    "bs=4M",
                    "conv=fsync"
                ),
                emptyMap(),
                any()
            )
        } coAnswers {
            thirdArg<(String) -> Unit>().invoke("1+0 records out")
            ShellCommandResult(exitCode = 0, stdout = emptyList(), stderr = listOf("1+0 records out"))
        }
        val repository = LinuxDdRepository(
            processRunner = runner,
            elevationDecider = { false }
        )
        val output = mutableListOf<String>()

        // When
        val result = repository.execute(
            DdRequest(
                inputPath = "/home/user/source.img",
                outputPath = "/home/user/dest.img",
                conversions = listOf(DdConversion.FSYNC),
                blockSize = "4M"
            )
        ) { output.add(it) }

        // Then
        assertEquals(listOf("1+0 records out"), output)
        assertEquals(
            DdExecutionResult.Completed(0, emptyList(), listOf("1+0 records out")),
            result
        )
    }

    @Test
    fun `given privileged target when executing then wraps dd argv with pkexec`() = runTest {
        // Given
        val runner = mockk<LinuxProcessRunner>()
        stubGnuProbes(runner)
        every { runner.findExecutable("pkexec") } returns "/usr/bin/pkexec"
        coEvery {
            runner.run(
                listOf(
                    "/usr/bin/pkexec",
                    "/usr/bin/dd",
                    "if=/home/user/ubuntu.iso",
                    "of=/dev/sdb",
                    "conv=fsync"
                ),
                emptyMap(),
                any()
            )
        } returns ShellCommandResult(0, emptyList(), emptyList())
        val repository = LinuxDdRepository(
            processRunner = runner,
            elevationDecider = { true }
        )

        // When
        val result = repository.execute(
            DdRequest("/home/user/ubuntu.iso", "/dev/sdb", listOf(DdConversion.FSYNC)),
            {}
        )

        // Then
        assertEquals(DdExecutionResult.Completed(0, emptyList(), emptyList()), result)
    }

    @Test
    fun `given pkexec prompt dismissed when executing then returns ElevationCancelled`() = runTest {
        // Given
        val runner = mockk<LinuxProcessRunner>()
        stubGnuProbes(runner)
        every { runner.findExecutable("pkexec") } returns "/usr/bin/pkexec"
        coEvery {
            runner.run(
                match { it.firstOrNull() == "/usr/bin/pkexec" },
                emptyMap(),
                any()
            )
        } returns ShellCommandResult(126, emptyList(), emptyList())
        val repository = LinuxDdRepository(
            processRunner = runner,
            elevationDecider = { true }
        )

        // When
        val result = repository.execute(
            DdRequest("/home/user/ubuntu.iso", "/dev/sdb", emptyList()),
            {}
        )

        // Then
        assertEquals(DdExecutionResult.ElevationCancelled, result)
    }

    @Test
    fun `given pkexec missing when elevation is required then returns RootDenied`() = runTest {
        // Given
        val runner = mockk<LinuxProcessRunner>()
        stubGnuProbes(runner)
        every { runner.findExecutable("pkexec") } returns null
        val repository = LinuxDdRepository(
            processRunner = runner,
            elevationDecider = { true }
        )

        // When
        val result = repository.execute(
            DdRequest("/home/user/ubuntu.iso", "/dev/sdb", emptyList()),
            {}
        )

        // Then
        assertEquals(DdExecutionResult.RootDenied, result)
        coVerify(exactly = 0) {
            runner.run(match { it.any { arg -> arg == "if=/home/user/ubuntu.iso" } }, any(), any())
        }
    }

    @Test
    fun `given unsupported lowercase block size suffix on GNU dd when executing then rejects without running copy`() = runTest {
        // Given
        val runner = mockk<LinuxProcessRunner>()
        stubGnuProbes(runner)
        val repository = LinuxDdRepository(runner, elevationDecider = { false })

        // When
        val result = repository.execute(
            DdRequest("/home/user/in.img", "/home/user/out.img", blockSize = "4m"),
            {}
        )

        // Then
        assertTrue(result is DdExecutionResult.InvalidRequest)
        assertEquals(
            DdValidationError.UNSUPPORTED_BLOCK_SIZE_SUFFIX,
            (result as DdExecutionResult.InvalidRequest).reason
        )
        coVerify(exactly = 0) {
            runner.run(match { it.any { arg -> arg == "if=/home/user/in.img" } }, any(), any())
        }
    }

    @Test
    fun `given carriage-return progress output when reading stream then emits each update`() {
        // Given
        val raw = "1024 bytes copied\r2048 bytes copied\n2+0 records out\n"
        val stream = ByteArrayInputStream(raw.toByteArray(StandardCharsets.UTF_8))
        val streamed = mutableListOf<String>()

        // When
        val lines = readStreamLines(stream) { streamed.add(it) }

        // Then
        assertEquals(
            listOf("1024 bytes copied", "2048 bytes copied", "2+0 records out"),
            lines
        )
        assertEquals(lines, streamed)
    }
}
