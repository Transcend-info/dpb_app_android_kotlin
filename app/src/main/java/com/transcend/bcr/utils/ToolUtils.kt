package com.transcend.bcr.utils

import android.content.Context
import android.graphics.Color
import android.widget.LinearLayout
import java.text.DecimalFormat
import kotlin.math.roundToInt

object ToolUtils {
    fun dimColor(color: Int): Int {
        val a = Color.alpha(color) / 3
        val r = Color.red(color)
        val g = Color.green(color)
        val b = Color.blue(color)
        return Color.argb(a, r, g, b)
    }

    fun LinearLayout.getSize(context: Context, size: Int): Int {
        val density: Float = context.resources.displayMetrics.density
        return (size * density).roundToInt()
    }

    fun getSecondDecimalFormat(value: Double): String? {
        val df = DecimalFormat("#,##0.##")
        df.applyPattern("0.00")
        return df.format(value)
    }
}