package com.transcend.bcr.settings.dialog

import android.content.Context
import kotlin.math.roundToInt

open class BaseDialog {
    fun getSize(context: Context, size: Int): Int {
        val density = context.resources.displayMetrics.density
        return (size * density).roundToInt()
    }
}