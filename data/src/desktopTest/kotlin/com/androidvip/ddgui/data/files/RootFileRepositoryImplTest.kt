package com.androidvip.ddgui.data.files

import com.androidvip.ddgui.domain.files.DirectoryListingResult
import com.androidvip.ddgui.domain.files.FileBrowserFailure
import com.androidvip.ddgui.domain.files.FileSizeResult
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RootFileRepositoryImplTest {
    @Test
    fun `given entries when listing directory then sorts directories before files`() = runTest {
        // Given
        val directory = RawFileEntry(
            path = "/root/z-directory",
            name = "z-directory",
            exists = true,
            isDirectory = true,
            isFile = false
        )
        val anotherDirectory = RawFileEntry(
            path = "/root/a-directory",
            name = "a-directory",
            exists = true,
            isDirectory = true,
            isFile = false
        )
        val file = RawFileEntry(
            path = "/root/a-file",
            name = "a-file",
            exists = true,
            isDirectory = false,
            isFile = true
        )
        val source = mockk<RootFileDataSource>()
        every { source.list("/root") } returns
            RootFileSourceResult.Success(listOf(file, directory, anotherDirectory))
        val repository = RootFileRepositoryImpl(
            source,
            StandardTestDispatcher(testScheduler)
        )

        // When
        val result = repository.list("/root")

        // Then
        assertTrue(result is DirectoryListingResult.Success)
        assertEquals(
            listOf("a-directory", "z-directory", "a-file"),
            (result as DirectoryListingResult.Success).entries.map { it.name }
        )
    }

    @Test
    fun `given empty and failed listings when listing paths then keeps outcomes distinct`() = runTest {
        // Given
        val source = mockk<RootFileDataSource>()
        every { source.list("/empty") } returns RootFileSourceResult.Success(emptyList())
        every { source.list("/inaccessible") } returns RootFileSourceResult.Failure
        val repository = RootFileRepositoryImpl(
            source,
            StandardTestDispatcher(testScheduler)
        )

        // When
        val emptyResult = repository.list("/empty")
        val failedResult = repository.list("/inaccessible")

        // Then
        assertEquals(DirectoryListingResult.Success(emptyList()), emptyResult)
        assertEquals(
            DirectoryListingResult.Failure(FileBrowserFailure.ACCESS_DENIED_OR_NOT_DIRECTORY),
            failedResult
        )
    }

    @Test
    fun `given a file size when requested then returns its byte count`() = runTest {
        // Given
        val source = mockk<RootFileDataSource>()
        every { source.fileSize("/image.img") } returns RootFileSourceResult.Success(1024L)
        val repository = RootFileRepositoryImpl(
            source,
            StandardTestDispatcher(testScheduler)
        )

        // When
        val result = repository.fileSize("/image.img")

        // Then
        assertEquals(FileSizeResult.Success(1024L), result)
    }

    @Test
    fun `given an inaccessible file when size is requested then returns failure`() = runTest {
        // Given
        val source = mockk<RootFileDataSource>()
        every { source.fileSize("/inaccessible.img") } returns RootFileSourceResult.Failure
        val repository = RootFileRepositoryImpl(
            source,
            StandardTestDispatcher(testScheduler)
        )

        // When
        val result = repository.fileSize("/inaccessible.img")

        // Then
        assertEquals(FileSizeResult.Failure, result)
    }
}
