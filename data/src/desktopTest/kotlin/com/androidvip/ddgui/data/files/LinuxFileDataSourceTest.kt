package com.androidvip.ddgui.data.files

import com.androidvip.ddgui.data.settings.resolveDesktopConfigDirectory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class LinuxFileDataSourceTest {
    @Test
    fun `given temp directory when listing creating and checking sizes then returns accurate entries`() {
        // Given
        val root = Files.createTempDirectory("ddgui-linux-fs-test")
        try {
            val source = LinuxFileDataSource()
            val filePath = root.resolve("sample.img")
            Files.write(filePath, ByteArray(1536))
            Files.createDirectory(root.resolve("subdir"))

            // When
            val listResult = source.list(root.toString())
            val sizeResult = source.fileSize(filePath.toString())
            val createdFile = source.createFile(root.toString(), "new.img")
            val createdDir = source.createDirectory(root.toString(), "nested")

            // Then
            assertTrue(listResult is RootFileSourceResult.Success)
            val entries = (listResult as RootFileSourceResult.Success).value
            assertEquals(setOf("sample.img", "subdir"), entries.map { it.name }.toSet())
            assertEquals(RootFileSourceResult.Success(1536L), sizeResult)
            assertTrue(createdFile is RootFileSourceResult.Success)
            assertTrue(createdDir is RootFileSourceResult.Success)
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    @Test
    fun `given path traversal name when creating file or folder then rejects creation`() {
        // Given
        val root = Files.createTempDirectory("ddgui-linux-invalid-name")
        try {
            val source = LinuxFileDataSource()

            // When / Then
            assertEquals(RootFileSourceResult.Failure, source.createFile(root.toString(), "../escape"))
            assertEquals(RootFileSourceResult.Failure, source.createDirectory(root.toString(), "a/b"))
            assertEquals(RootFileSourceResult.Failure, source.createFile(root.toString(), "."))
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    @Test
    fun `given XDG_CONFIG_HOME when resolving desktop config directory then respects XDG spec`() {
        // Given / When
        val xdgDir = resolveDesktopConfigDirectory(
            xdgConfigHome = "/tmp/custom-config",
            userHome = "/home/tester"
        )
        val fallbackDir = resolveDesktopConfigDirectory(
            xdgConfigHome = null,
            userHome = "/home/tester"
        )

        // Then
        assertEquals(File("/tmp/custom-config/ddgui"), xdgDir)
        assertEquals(File("/home/tester/.config/ddgui"), fallbackDir)
    }

    @Test
    fun `given read-only directory when creating file or directory then invokes privileged fallback`() {
        // Given
        val root = Files.createTempDirectory("ddgui-linux-readonly")
        val targetFile = root.resolve("elevated.img")
        val targetDir = root.resolve("elevated-dir")
        val invokedFiles = mutableListOf<String>()
        val invokedDirs = mutableListOf<String>()
        val fakePrivileged = object : PrivilegedFileOps {
            override fun createFile(target: java.nio.file.Path): Boolean {
                invokedFiles.add(target.toString())
                return true
            }

            override fun createDirectory(target: java.nio.file.Path): Boolean {
                invokedDirs.add(target.toString())
                return false
            }
        }
        try {
            root.toFile().setWritable(false)
            val source = LinuxFileDataSource(privilegedOps = fakePrivileged)

            // When
            val fileResult = source.createFile(root.toString(), "elevated.img")
            val dirResult = source.createDirectory(root.toString(), "elevated-dir")

            // Then
            assertTrue(fileResult is RootFileSourceResult.Success)
            assertEquals(listOf(targetFile.toString()), invokedFiles)
            assertEquals(RootFileSourceResult.Failure, dirResult)
            assertEquals(listOf(targetDir.toString()), invokedDirs)
        } finally {
            root.toFile().setWritable(true)
            root.toFile().deleteRecursively()
        }
    }
}
