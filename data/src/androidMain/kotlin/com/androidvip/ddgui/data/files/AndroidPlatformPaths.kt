package com.androidvip.ddgui.data.files

import android.os.Environment
import com.androidvip.ddgui.domain.files.PlatformPaths

internal class AndroidPlatformPaths : PlatformPaths {
    override val rootPath: String = "/"

    override val homePath: String
        get() = Environment.getExternalStorageDirectory().absolutePath

    override fun parentPath(path: String): String = posixParentPath(path)
}
