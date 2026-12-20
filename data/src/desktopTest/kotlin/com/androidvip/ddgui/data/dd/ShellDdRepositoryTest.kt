package com.androidvip.ddgui.data.dd

import com.androidvip.ddgui.domain.dd.DdConversion
import com.androidvip.ddgui.domain.dd.DdExecutionResult
import com.androidvip.ddgui.domain.dd.DdImplementation
import com.androidvip.ddgui.domain.dd.DdRequest
import com.androidvip.ddgui.domain.dd.DdValidationError
import com.androidvip.ddgui.domain.dd.RootAccess
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ShellDdRepositoryTest {
    @Test
    fun `given root denied when checking and executing then denies without running command`() = runTest {
        // Given
        val shell = mockk<RootShellDataSource>()
        coEvery { shell.hasRootAccess() } returns false
        val repository = ShellDdRepository(shell)

        // When
        val access = repository.checkRootAccess()
        val result = repository.execute(request, {})

        // Then
        assertEquals(RootAccess.Denied, access)
        assertEquals(DdExecutionResult.RootDenied, result)
        coVerify(exactly = 0) { shell.execute(any(), any()) }
    }

    @Test
    fun `given root and valid request when executing then returns shell output and exit status`() = runTest {
        // Given
        val shell = mockk<RootShellDataSource>()
        val expectedCommand = "dd if='/source image.img' of='/destination.img' conv=sync"
        coEvery { shell.hasRootAccess() } returns true
        coEvery { shell.execute("LC_ALL=C dd --version 2>&1", any()) } returns
            ShellCommandResult(0, listOf("toybox 0.8.11"), emptyList())
        coEvery { shell.execute("LC_ALL=C dd --help 2>&1", any()) } returns
            ShellCommandResult(0, listOf("usage: dd bs=N count=N skip=N seek=N conv=notrunc|noerror|sync|fsync"), emptyList())
        coEvery { shell.execute(match { it.contains("__DDGUI_PROBE__:") }, any()) } returns
            ShellCommandResult(0, emptyList(), emptyList())
        coEvery { shell.execute(expectedCommand, any()) } coAnswers {
            secondArg<(String) -> Unit>().invoke("streamed line")
            ShellCommandResult(
                exitCode = 3,
                stdout = listOf("partial output"),
                stderr = listOf("write failed")
            )
        }
        val repository = ShellDdRepository(shell)
        val output = mutableListOf<String>()

        // When
        val capabilities = repository.detectCapabilities()
        val result = repository.execute(request) { output.add(it) }

        // Then
        assertEquals(DdImplementation.TOYBOX, capabilities.implementation)
        assertEquals(listOf("streamed line"), output)
        assertEquals(
            DdExecutionResult.Completed(
                exitCode = 3,
                stdout = listOf("partial output"),
                stderr = listOf("write failed")
            ),
            result
        )
        coVerify(exactly = 1) {
            shell.execute(
                expectedCommand,
                any()
            )
        }
    }

    @Test
    fun `given invalid request when executing then rejects without running dd copy`() = runTest {
        // Given
        val shell = mockk<RootShellDataSource>()
        coEvery { shell.hasRootAccess() } returns true
        coEvery { shell.execute("LC_ALL=C dd --version 2>&1", any()) } returns
            ShellCommandResult(0, listOf("toybox 0.8.11"), emptyList())
        coEvery { shell.execute("LC_ALL=C dd --help 2>&1", any()) } returns
            ShellCommandResult(0, emptyList(), emptyList())
        coEvery { shell.execute(match { it.contains("__DDGUI_PROBE__:") }, any()) } returns
            ShellCommandResult(0, emptyList(), emptyList())
        val repository = ShellDdRepository(shell)

        // When
        val result = repository.execute(request.copy(inputPath = ""), {})

        // Then
        assertTrue(result is DdExecutionResult.InvalidRequest)
        assertEquals(DdValidationError.EMPTY_INPUT, (result as DdExecutionResult.InvalidRequest).reason)
        coVerify(exactly = 0) { shell.execute(match { it.startsWith("dd if=") }, any()) }
    }

    @Test
    fun `given Toybox help listing sparse and excl when dry-run rejects them then detectCapabilities excludes them`() = runTest {
        // Given
        val shell = mockk<RootShellDataSource>()
        coEvery { shell.hasRootAccess() } returns true
        coEvery { shell.execute("LC_ALL=C dd --version 2>&1", any()) } returns
            ShellCommandResult(1, listOf("dd: Unknown option 'version'"), emptyList())
        coEvery { shell.execute("LC_ALL=C dd --help 2>&1", any()) } returns
            ShellCommandResult(
                0,
                listOf(
                    "Toybox 0.8.13-android multicall binary",
                    "conv=",
                    "  notrunc noerror sync fsync sparse excl nocreat"
                ),
                emptyList()
            )
        coEvery { shell.execute(match { it.contains("__DDGUI_PROBE__:") }, any()) } returns
            ShellCommandResult(
                0,
                listOf(
                    "__DDGUI_PROBE__:conv:notrunc",
                    "0+0 records in",
                    "__DDGUI_PROBE__:conv:sparse",
                    "dd: bad conv=sparse",
                    "__DDGUI_PROBE__:conv:excl",
                    "dd: bad conv=excl",
                    "__DDGUI_PROBE__:conv:nocreat",
                    "0+0 records in"
                ),
                emptyList()
            )
        val repository = ShellDdRepository(shell)

        // When
        val capabilities = repository.detectCapabilities()

        // Then
        assertEquals(DdImplementation.TOYBOX, capabilities.implementation)
        assertTrue(DdConversion.NO_CREAT in capabilities.supportedConversions)
        assertTrue(DdConversion.SPARSE !in capabilities.supportedConversions)
        assertTrue(DdConversion.EXCL !in capabilities.supportedConversions)
    }

    private val request = DdRequest(
        inputPath = "/source image.img",
        outputPath = "/destination.img",
        conversions = listOf(DdConversion.SYNC)
    )
}
