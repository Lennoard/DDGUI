package com.androidvip.ddgui.data.files

import java.io.IOException
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.nio.file.attribute.BasicFileAttributes

internal class LinuxFileDataSource(
    private val sysClassBlockRoot: Path = Path.of("/sys/class/block")
) : RootFileDataSource {

    override fun list(path: String): RootFileSourceResult<List<RawFileEntry>> {
        val dir = pathOrNull(path) ?: return RootFileSourceResult.Failure
        if (!Files.isDirectory(dir)) return RootFileSourceResult.Failure

        return try {
            Files.newDirectoryStream(dir).use { stream ->
                val entries = stream.map { entryPath ->
                    entryPath.toRawEntry()
                }
                RootFileSourceResult.Success(entries)
            }
        } catch (_: IOException) {
            RootFileSourceResult.Failure
        } catch (_: SecurityException) {
            RootFileSourceResult.Failure
        }
    }

    override fun fileSize(path: String): RootFileSourceResult<Long> {
        val target = pathOrNull(path) ?: return RootFileSourceResult.Failure
        return try {
            val attrs = readAttributes(target) ?: return RootFileSourceResult.Failure
            when {
                attrs.isRegularFile -> RootFileSourceResult.Success(attrs.size())
                !attrs.isDirectory -> {
                    val blockSize = readBlockDeviceSize(target)
                    if (blockSize != null) {
                        RootFileSourceResult.Success(blockSize)
                    } else {
                        RootFileSourceResult.Failure
                    }
                }

                else -> RootFileSourceResult.Failure
            }
        } catch (_: IOException) {
            RootFileSourceResult.Failure
        } catch (_: SecurityException) {
            RootFileSourceResult.Failure
        }
    }

    override fun createFile(
        parentPath: String,
        name: String
    ): RootFileSourceResult<RawFileEntry> {
        if (!isValidChildName(name)) return RootFileSourceResult.Failure
        val parent = pathOrNull(parentPath) ?: return RootFileSourceResult.Failure
        return try {
            val created = Files.createFile(parent.resolve(name))
            RootFileSourceResult.Success(created.toRawEntry())
        } catch (_: IOException) {
            RootFileSourceResult.Failure
        } catch (_: SecurityException) {
            RootFileSourceResult.Failure
        }
    }

    override fun createDirectory(
        parentPath: String,
        name: String
    ): RootFileSourceResult<RawFileEntry> {
        if (!isValidChildName(name)) return RootFileSourceResult.Failure
        val parent = pathOrNull(parentPath) ?: return RootFileSourceResult.Failure
        return try {
            val created = Files.createDirectory(parent.resolve(name))
            RootFileSourceResult.Success(created.toRawEntry())
        } catch (_: IOException) {
            RootFileSourceResult.Failure
        } catch (_: SecurityException) {
            RootFileSourceResult.Failure
        }
    }

    private fun readBlockDeviceSize(path: Path): Long? {
        val resolved = try {
            path.toRealPath()
        } catch (_: IOException) {
            path
        }
        val deviceName = resolved.fileName?.toString()?.takeIf { it.isNotBlank() } ?: return null
        val sizeFile = sysClassBlockRoot.resolve(deviceName).resolve("size")
        if (!Files.isRegularFile(sizeFile)) return null
        val sectors = Files.readString(sizeFile).trim().toLongOrNull() ?: return null
        return if (sectors >= 0L) sectors * SECTOR_SIZE_BYTES else null
    }

    private fun Path.toRawEntry(): RawFileEntry {
        val attrs = readAttributes(this)
        val fileName = fileName?.toString() ?: toString()
        return RawFileEntry(
            path = toAbsolutePath().normalize().toString(),
            name = fileName,
            exists = attrs != null || Files.exists(this, LinkOption.NOFOLLOW_LINKS),
            isDirectory = attrs?.isDirectory == true,
            isFile = attrs?.isRegularFile == true
        )
    }

    private fun readAttributes(path: Path): BasicFileAttributes? = try {
        Files.readAttributes(path, BasicFileAttributes::class.java)
    } catch (_: IOException) {
        try {
            Files.readAttributes(path, BasicFileAttributes::class.java, LinkOption.NOFOLLOW_LINKS)
        } catch (_: IOException) {
            null
        }
    }

    private fun pathOrNull(path: String): Path? = try {
        if (path.isBlank() || '\u0000' in path) null else Path.of(path)
    } catch (_: Exception) {
        null
    }

    private fun isValidChildName(name: String): Boolean =
        name.isNotBlank() &&
            name != "." &&
            name != ".." &&
            '/' !in name &&
            '\u0000' !in name

    private companion object {
        const val SECTOR_SIZE_BYTES = 512L
    }
}
