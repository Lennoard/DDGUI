package com.androidvip.ddgui.presentation.files

import com.androidvip.ddgui.domain.files.DirectoryListingResult
import com.androidvip.ddgui.domain.files.FileSizeResult
import com.androidvip.ddgui.domain.files.PlatformPaths
import com.androidvip.ddgui.domain.files.RootFileEntry
import com.androidvip.ddgui.domain.files.RootFileRepository
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class FilePickerViewModelTest {
    private val testPaths = object : PlatformPaths {
        override val rootPath: String = "/"
        override val homePath: String = "/home/user"
        override fun parentPath(path: String): String {
            val normalized = path.trimEnd('/')
            if (normalized.isEmpty()) return "/"
            val separator = normalized.lastIndexOf('/')
            return if (separator <= 0) "/" else normalized.substring(0, separator)
        }
    }
    @Test
    fun `given a visible file and nested directory when size loads and breadcrumb navigates then state stays consistent`() = runTest {
        // Given
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        try {
            val repository = mockk<RootFileRepository>()
            coEvery { repository.list("/") } returns DirectoryListingResult.Success(
                listOf(
                    RootFileEntry(
                        path = "/folder",
                        name = "folder",
                        isDirectory = true,
                        isFile = false
                    ),
                    RootFileEntry(
                        path = "/image.img",
                        name = "image.img",
                        isDirectory = false,
                        isFile = true
                    ),
                    RootFileEntry(
                        path = "/other",
                        name = "other",
                        isDirectory = true,
                        isFile = false
                    )
                )
            )
            coEvery { repository.list("/folder") } returns DirectoryListingResult.Success(emptyList())
            coEvery { repository.list("/other") } returns DirectoryListingResult.Success(emptyList())
            coEvery { repository.fileSize("/image.img") } returns FileSizeResult.Success(2048L)
            val viewModel = FilePickerViewModel(repository, testPaths)

            // When
            viewModel.onEvent(FilePickerEvent.Open)
            val rootState = viewModel.uiState.first { !it.isLoading && it.entries.size == 3 }
            viewModel.onEvent(FilePickerEvent.LoadFileSize("/image.img"))
            val sizedState = viewModel.uiState.first {
                it.fileSizes["/image.img"] is FileSizeUiState.Available
            }
            viewModel.onEvent(FilePickerEvent.Select(rootState.entries.first()))
            val folderState = viewModel.uiState.first {
                it.currentPath == "/folder" && !it.isLoading
            }
            viewModel.onEvent(
                FilePickerEvent.Select(rootState.entries.first { it.path == "/other" })
            )
            val otherState = viewModel.uiState.first {
                it.currentPath == "/other" && !it.isLoading
            }
            viewModel.onEvent(FilePickerEvent.NavigateToPath("/"))
            val navigatedState = viewModel.uiState.first {
                it.currentPath == "/" && !it.isLoading
            }

            // Then
            assertEquals(FileSizeUiState.Available(2048L), sizedState.fileSizes["/image.img"])
            assertEquals(listOf("/", "/folder"), folderState.directoryHistory)
            assertEquals(listOf("/", "/other"), otherState.directoryHistory)
            assertEquals(listOf("/"), navigatedState.directoryHistory)
            viewModel.onEvent(FilePickerEvent.Close)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `given listed file when selected then emits its path`() = runTest {
        // Given
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        try {
            val repository = mockk<RootFileRepository>()
            coEvery { repository.list("/") } returns DirectoryListingResult.Success(
                listOf(
                    RootFileEntry(
                        path = "/backup.img",
                        name = "backup.img",
                        isDirectory = false,
                        isFile = true
                    )
                )
            )
            val viewModel = FilePickerViewModel(repository, testPaths)

            // When
            viewModel.onEvent(FilePickerEvent.Open)
            val loaded = viewModel.uiState.first { !it.isLoading && it.entries.isNotEmpty() }
            viewModel.onEvent(FilePickerEvent.Select(loaded.entries.single()))
            val effect = viewModel.effects.first()

            // Then
            assertEquals(FilePickerEffect.FileSelected("/backup.img"), effect)
            viewModel.onEvent(FilePickerEvent.Close)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `given an unrecognized entry when confirmed then emits its path`() = runTest {
        // Given
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        try {
            val specialEntry = RootFileEntry(
                path = "/dev/block/by-name/boot",
                name = "boot",
                isDirectory = false,
                isFile = false
            )
            val repository = mockk<RootFileRepository>()
            coEvery { repository.list("/") } returns DirectoryListingResult.Success(
                listOf(specialEntry)
            )
            val viewModel = FilePickerViewModel(repository, testPaths)

            // When
            viewModel.onEvent(FilePickerEvent.Open)
            val loaded = viewModel.uiState.first { !it.isLoading && it.entries.isNotEmpty() }
            viewModel.onEvent(FilePickerEvent.Select(loaded.entries.single()))

            // Then
            assertEquals(loaded.entries.single(), viewModel.uiState.value.pendingSpecialEntry)

            // When
            viewModel.onEvent(FilePickerEvent.ConfirmSelectSpecialEntry)
            val effect = viewModel.effects.first()

            // Then
            assertEquals(FilePickerEffect.FileSelected(specialEntry.path), effect)
            assertEquals(null, viewModel.uiState.value.pendingSpecialEntry)
            viewModel.onEvent(FilePickerEvent.Close)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `given an unrecognized entry when canceled then does not select it`() = runTest {
        // Given
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        try {
            val repository = mockk<RootFileRepository>()
            coEvery { repository.list("/") } returns DirectoryListingResult.Success(
                listOf(
                    RootFileEntry(
                        path = "/dev/block/by-name/boot",
                        name = "boot",
                        isDirectory = false,
                        isFile = false
                    ),
                    RootFileEntry(
                        path = "/backup.img",
                        name = "backup.img",
                        isDirectory = false,
                        isFile = true
                    )
                )
            )
            val viewModel = FilePickerViewModel(repository, testPaths)

            // When
            viewModel.onEvent(FilePickerEvent.Open)
            val loaded = viewModel.uiState.first { !it.isLoading && it.entries.size == 2 }
            viewModel.onEvent(
                FilePickerEvent.Select(loaded.entries.single { it.path.endsWith("/boot") })
            )
            viewModel.onEvent(FilePickerEvent.CancelSelectSpecialEntry)

            // Then
            assertEquals(null, viewModel.uiState.value.pendingSpecialEntry)

            // When
            viewModel.onEvent(
                FilePickerEvent.Select(loaded.entries.single { it.path == "/backup.img" })
            )
            val effect = viewModel.effects.first()

            // Then
            assertEquals(FilePickerEffect.FileSelected("/backup.img"), effect)
            viewModel.onEvent(FilePickerEvent.Close)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `given a newer directory request when older request completes then keeps newer entries`() = runTest {
        // Given
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        try {
            val rootResult = CompletableDeferred<DirectoryListingResult>()
            val childResult = CompletableDeferred<DirectoryListingResult>()
            val repository = mockk<RootFileRepository>()
            coEvery { repository.list("/") } coAnswers { rootResult.await() }
            coEvery { repository.list("/child") } coAnswers { childResult.await() }
            val viewModel = FilePickerViewModel(repository, testPaths)

            // When
            viewModel.onEvent(FilePickerEvent.Open)
            viewModel.onEvent(
                FilePickerEvent.Select(
                    FileEntryUiModel(
                    path = "/child",
                    name = "child",
                    isDirectory = true,
                    isFile = false
                    )
                )
            )
            childResult.complete(
                DirectoryListingResult.Success(
                    listOf(
                        RootFileEntry(
                            path = "/child/current.img",
                            name = "current.img",
                            isDirectory = false,
                            isFile = true
                        )
                    )
                )
            )
            viewModel.uiState.first { it.entries.any { entry -> entry.name == "current.img" } }
            rootResult.complete(
                DirectoryListingResult.Success(
                    listOf(
                        RootFileEntry(
                            path = "/stale.img",
                            name = "stale.img",
                            isDirectory = false,
                            isFile = true
                        )
                    )
                )
            )

            // Then
            val finalState = viewModel.uiState.value
            assertEquals("/child", finalState.currentPath)
            assertEquals(listOf("current.img"), finalState.entries.map { it.name })
            viewModel.onEvent(FilePickerEvent.Close)
        } finally {
            Dispatchers.resetMain()
        }
    }
}
