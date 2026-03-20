package com.transcend.bcr.utils

import android.os.LocaleList
import java.text.DecimalFormat
import java.util.*

object Utils {
    fun getByte(number: Long): String {
        val KB: Long = 1000 // 1024
        val MB = KB * KB
        val GB = MB * KB
        val TB = GB * KB
        val dividers = longArrayOf(TB, GB, MB, KB, 1)
        val units = arrayOf("TB", "GB", "MB", "KB", "B")
        for (i in dividers.indices) {
            if (number >= dividers[i]) {
                val result = number.toDouble() / dividers[i].toDouble()
                val df = DecimalFormat("#,##0.##")
                df.applyPattern("0.00")
                return df.format(result) + " " + units[i]
            }
        }
        return "0B"
    }

    fun getByte(number: Long, unit: String?): Double {
        val KB: Long = 1024
        val MB = KB * KB
        val GB = MB * KB
        val TB = GB * KB
        val dividerMap = HashMap<String, LongArray>()
        dividerMap["B"] = longArrayOf(1)
        dividerMap["KB"] = longArrayOf(KB, 1)
        dividerMap["MB"] = longArrayOf(MB, KB, 1)
        dividerMap["GB"] = longArrayOf(GB, MB, KB, 1)
        dividerMap["TB"] = longArrayOf(TB, GB, MB, KB, 1)
        val dividers = dividerMap[unit]
        for (i in dividers!!.indices) {
            if (number >= dividers[i]) {
                return number.toDouble() / dividers[i].toDouble()
            }
        }
        return 0.0
    }

    fun getRegion(): String? {
        val locale = if (SDKUtils.isOverN()) {
            LocaleList.getDefault()[0]
        } else {
            Locale.getDefault()
        }
        return locale.country
    }
}