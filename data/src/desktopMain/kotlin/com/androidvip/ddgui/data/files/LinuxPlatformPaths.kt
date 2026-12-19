package com.androidvip.ddgui.data.files

import com.androidvip.ddgui.domain.files.PlatformPaths

internal class LinuxPlatformPaths(
    private val homeDirectoryProvider: () -> String? = { System.getProperty("user.home") }
) : PlatformPaths {
    override val rootPath: String = "/"

    override val homePath: String
        get() = homeDirectoryProvider()?.takeIf { it.isNotBlank() } ?: "/"

    override fun parentPath(path: String): String = posixParentPath(path)
}
