package com.androidvip.ddgui.data.files

internal data class RawFileEntry(
    val path: String,
    val name: String,
    val exists: Boolean,
    val isDirectory: Boolean,
    val isFile: Boolean
)

internal sealed interface RootFileSourceResult<out T> {
    data class Success<T>(val value: T) : RootFileSourceResult<T>
    data object Failure : RootFileSourceResult<Nothing>
}

internal interface RootFileDataSource {
    fun list(path: String): RootFileSourceResult<List<RawFileEntry>>
    fun fileSize(path: String): RootFileSourceResult<Long>
    fun createFile(parentPath: String, name: String): RootFileSourceResult<RawFileEntry>
    fun createDirectory(parentPath: String, name: String): RootFileSourceResult<RawFileEntry>
}

internal fun posixParentPath(path: String): String {
    val normalized = path.trimEnd('/')
    if (normalized.isEmpty()) return "/"

    val separator = normalized.lastIndexOf('/')
    return if (separator <= 0) "/" else normalized.substring(0, separator)
}
