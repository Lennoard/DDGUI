package com.androidvip.ddgui.data.files

import com.topjohnwu.superuser.io.SuFile
import java.io.File
import java.io.IOException

internal class SuFileDataSource : RootFileDataSource {
    override fun list(path: String): RootFileSourceResult<List<RawFileEntry>> {
        return try {
            val entries = SuFile.open(path).listFiles()
                ?: return RootFileSourceResult.Failure
            RootFileSourceResult.Success(entries.map { it.toRawEntry() })
        } catch (_: SecurityException) {
            RootFileSourceResult.Failure
        }
    }

    override fun fileSize(path: String): RootFileSourceResult<Long> {
        return try {
            val file = SuFile.open(path)
            if (file.exists() && file.isFile) {
                RootFileSourceResult.Success(file.length())
            } else {
                RootFileSourceResult.Failure
            }
        } catch (_: SecurityException) {
            RootFileSourceResult.Failure
        }
    }

    override fun createFile(
        parentPath: String,
        name: String
    ): RootFileSourceResult<RawFileEntry> = try {
        val file = child(parentPath, name)
        if (file.createNewFile()) {
            RootFileSourceResult.Success(file.toRawEntry())
        } else {
            RootFileSourceResult.Failure
        }
    } catch (_: IOException) {
        RootFileSourceResult.Failure
    } catch (_: SecurityException) {
        RootFileSourceResult.Failure
    }

    override fun createDirectory(
        parentPath: String,
        name: String
    ): RootFileSourceResult<RawFileEntry> = try {
        val directory = child(parentPath, name)
        if (directory.mkdir()) {
            RootFileSourceResult.Success(directory.toRawEntry())
        } else {
            RootFileSourceResult.Failure
        }
    } catch (_: SecurityException) {
        RootFileSourceResult.Failure
    }

    private fun child(parentPath: String, name: String): SuFile =
        SuFile(File(parentPath, name).path)

    private fun File.toRawEntry() = RawFileEntry(
        path = absolutePath,
        name = name,
        exists = exists(),
        isDirectory = isDirectory,
        isFile = isFile
    )
}
