package com.transcend.bcr.browser.view

import android.content.Context
import kotlin.math.roundToInt

open class BaseDialog {
    fun getSize(context: Context, size: Int): Int {
        val density = context.resources.displayMetrics.density
        return (size * density).roundToInt()
    }
}