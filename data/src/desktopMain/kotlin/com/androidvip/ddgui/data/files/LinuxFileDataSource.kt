package com.androidvip.ddgui.data.files

import java.io.File
import java.io.IOException
import java.nio.file.AccessDeniedException
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.nio.file.attribute.BasicFileAttributes

internal interface PrivilegedFileOps {
    fun createFile(target: Path): Boolean
    fun createDirectory(target: Path): Boolean
}

internal object PkexecFileOps : PrivilegedFileOps {
    override fun createFile(target: Path): Boolean {
        if (Files.exists(target, LinkOption.NOFOLLOW_LINKS)) return false
        val pkexec = findExecutable("pkexec") ?: return false
        val touch = findExecutable("touch") ?: "/usr/bin/touch"
        return runCommand(listOf(pkexec, touch, "--", target.toAbsolutePath().normalize().toString()))
    }

    override fun createDirectory(target: Path): Boolean {
        if (Files.exists(target, LinkOption.NOFOLLOW_LINKS)) return false
        val pkexec = findExecutable("pkexec") ?: return false
        val mkdir = findExecutable("mkdir") ?: "/usr/bin/mkdir"
        return runCommand(listOf(pkexec, mkdir, "--", target.toAbsolutePath().normalize().toString()))
    }

    private fun runCommand(command: List<String>): Boolean = try {
        ProcessBuilder(command).start().waitFor() == 0
    } catch (_: Exception) {
        false
    }

    private fun findExecutable(name: String): String? {
        val standardPaths = listOf("/usr/bin/$name", "/bin/$name")
        standardPaths.firstOrNull { File(it).let { f -> f.isFile && f.canExecute() } }
            ?.let { return it }

        val pathEnv = System.getenv("PATH").orEmpty()
        return pathEnv.split(File.pathSeparatorChar)
            .asSequence()
            .filter(String::isNotBlank)
            .map { File(it, name) }
            .firstOrNull { it.isFile && it.canExecute() }
            ?.absolutePath
    }
}

internal class LinuxFileDataSource(
    private val sysClassBlockRoot: Path = Path.of("/sys/class/block"),
    private val privilegedOps: PrivilegedFileOps = PkexecFileOps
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
        val target = parent.resolve(name)
        return try {
            val created = Files.createFile(target)
            RootFileSourceResult.Success(created.toRawEntry())
        } catch (_: AccessDeniedException) {
            createElevatedFile(target)
        } catch (_: SecurityException) {
            createElevatedFile(target)
        } catch (_: IOException) {
            RootFileSourceResult.Failure
        }
    }

    override fun createDirectory(
        parentPath: String,
        name: String
    ): RootFileSourceResult<RawFileEntry> {
        if (!isValidChildName(name)) return RootFileSourceResult.Failure
        val parent = pathOrNull(parentPath) ?: return RootFileSourceResult.Failure
        val target = parent.resolve(name)
        return try {
            val created = Files.createDirectory(target)
            RootFileSourceResult.Success(created.toRawEntry())
        } catch (_: AccessDeniedException) {
            createElevatedDirectory(target)
        } catch (_: SecurityException) {
            createElevatedDirectory(target)
        } catch (_: IOException) {
            RootFileSourceResult.Failure
        }
    }

    private fun createElevatedFile(target: Path): RootFileSourceResult<RawFileEntry> {
        if (Files.exists(target, LinkOption.NOFOLLOW_LINKS)) return RootFileSourceResult.Failure
        return if (privilegedOps.createFile(target)) {
            RootFileSourceResult.Success(target.toRawEntry())
        } else {
            RootFileSourceResult.Failure
        }
    }

    private fun createElevatedDirectory(target: Path): RootFileSourceResult<RawFileEntry> {
        if (Files.exists(target, LinkOption.NOFOLLOW_LINKS)) return RootFileSourceResult.Failure
        return if (privilegedOps.createDirectory(target)) {
            RootFileSourceResult.Success(target.toRawEntry())
        } else {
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
