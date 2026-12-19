package com.androidvip.ddgui.domain.files

interface PlatformPaths {
    val rootPath: String
    val homePath: String
    fun parentPath(path: String): String
}
