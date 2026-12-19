package com.androidvip.ddgui.presentation.files

import kotlin.math.roundToLong

internal fun formatFileSize(bytes: Long): String {
    if (bytes < 0L) return "0 B"
    if (bytes < 1000L) return "$bytes B"

    val units = arrayOf("KB", "MB", "GB", "TB", "PB")
    var value = bytes.toDouble()
    var unitIndex = -1
    while (value >= 1000.0 && unitIndex < units.lastIndex) {
        value /= 1000.0
        unitIndex++
    }
    val roundedTenths = (value * 10.0).roundToLong()
    val whole = roundedTenths / 10L
    val tenths = roundedTenths % 10L
    val formatted = if (tenths == 0L || whole >= 100L) "$whole" else "$whole.$tenths"
    return "$formatted ${units[unitIndex]}"
}
