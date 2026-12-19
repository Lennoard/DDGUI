package com.androidvip.ddgui.data.dd

import com.androidvip.ddgui.domain.dd.DdConversion
import com.androidvip.ddgui.domain.dd.DdExecutionResult
import com.androidvip.ddgui.domain.dd.DdRequest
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
    fun `given user-accessible regular files when executing then runs dd directly without pkexec`() = runTest {
        // Given
        val runner = mockk<LinuxProcessRunner>()
        every { runner.findExecutable("dd") } returns "/usr/bin/dd"
        coEvery { runner.run(any(), any()) } coAnswers {
            secondArg<(String) -> Unit>().invoke("1+0 records out")
            ShellCommandResult(exitCode = 0, stdout = emptyList(), stderr = listOf("1+0 records out"))
        }
        val repository = LinuxDdRepository(
            processRunner = runner,
            elevationDecider = { false }
        )
        val output = mutableListOf<String>()

        // When
        val result = repository.execute(
            DdRequest("/home/user/source.img", "/home/user/dest.img", listOf(DdConversion.FSYNC))
        ) { output.add(it) }

        // Then
        assertEquals(listOf("1+0 records out"), output)
        assertEquals(
            DdExecutionResult.Completed(0, emptyList(), listOf("1+0 records out")),
            result
        )
        coVerify(exactly = 1) {
            runner.run(
                listOf(
                    "/usr/bin/dd",
                    "if=/home/user/source.img",
                    "of=/home/user/dest.img",
                    "conv=fsync"
                ),
                any()
            )
        }
    }

    @Test
    fun `given privileged target when executing then wraps dd argv with pkexec`() = runTest {
        // Given
        val runner = mockk<LinuxProcessRunner>()
        every { runner.findExecutable("dd") } returns "/usr/bin/dd"
        every { runner.findExecutable("pkexec") } returns "/usr/bin/pkexec"
        coEvery { runner.run(any(), any()) } returns ShellCommandResult(0, emptyList(), emptyList())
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
        coVerify(exactly = 1) {
            runner.run(
                listOf(
                    "/usr/bin/pkexec",
                    "/usr/bin/dd",
                    "if=/home/user/ubuntu.iso",
                    "of=/dev/sdb",
                    "conv=fsync"
                ),
                any()
            )
        }
    }

    @Test
    fun `given pkexec prompt dismissed when executing then returns ElevationCancelled`() = runTest {
        // Given
        val runner = mockk<LinuxProcessRunner>()
        every { runner.findExecutable("dd") } returns "/usr/bin/dd"
        every { runner.findExecutable("pkexec") } returns "/usr/bin/pkexec"
        coEvery { runner.run(any(), any()) } returns ShellCommandResult(126, emptyList(), emptyList())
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
        every { runner.findExecutable("dd") } returns "/usr/bin/dd"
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
        coVerify(exactly = 0) { runner.run(any(), any()) }
    }

    @Test
    fun `given empty path when executing then rejects without running process`() = runTest {
        // Given
        val runner = mockk<LinuxProcessRunner>()
        every { runner.findExecutable("dd") } returns "/usr/bin/dd"
        val repository = LinuxDdRepository(runner, elevationDecider = { false })

        // When
        val result = repository.execute(DdRequest("", "/tmp/out.img", emptyList()), {})

        // Then
        assertTrue(result is DdExecutionResult.InvalidRequest)
        coVerify(exactly = 0) { runner.run(any(), any()) }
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
