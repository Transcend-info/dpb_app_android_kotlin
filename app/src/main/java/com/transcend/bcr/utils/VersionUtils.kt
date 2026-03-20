package com.transcend.bcr.utils

import android.util.Log
import com.transcend.bcr.constant.AppConst

object VersionUtils {
    fun getVersion(digits: String): Int {
        // ##.##[.##]
        val dot1st = digits.indexOf(".")
        val dot2nd = digits.lastIndexOf(".")
        val dgt1st: Int
        val dgt2nd: Int
        val dgt3rd: Int
        try {
            if (dot1st != dot2nd) { // ##.##.##
                dgt1st = Integer.valueOf(digits.substring(0, dot1st))
                dgt2nd = Integer.valueOf(digits.substring(dot1st + 1, dot2nd))
                dgt3rd = Integer.valueOf(digits.substring(dot2nd + 1))
            } else { // ##.##
                dgt1st = Integer.valueOf(digits.substring(0, dot1st))
                dgt2nd = Integer.valueOf(digits.substring(dot1st + 1))
                dgt3rd = 0
            }
        } catch (ex: NumberFormatException) {
            Log.e("VersionUtils", "Get version get numberFormatException: $ex")
            return -1
        }
        return dgt1st * 10000 + dgt2nd * 100 + dgt3rd
    }

    fun hasLatestFirmware(currentVer: String, downloadFwVer: String): Boolean {
        // Custom fw couldn't upgrade.
        if (!RegexUtils.isVersion(currentVer)) {
            return false
        }
        val current = numberOf(currentVer)
        val latest = numberOf(downloadFwVer)
        return latest > current
    }

    fun numberOf(version: String): Int {
        return if (RegexUtils.isVersion(version)) getVersion(version) else -1
    }

    fun getDoubleDigitVersion(digits: String): String {
        val CHAR_NOT_FOUND = -1
        val dot1st = digits.indexOf(".")
        val dot2nd = digits.lastIndexOf(".")

        // Prevent index out of range.
        if (dot1st == CHAR_NOT_FOUND || digits.length > 10) {
            return AppConst.EMPTY
        }
        val dgt1st: Int
        val dgt2nd: Int
        try {
            if (dot1st != dot2nd) { // ##.##.##
                dgt1st = Integer.valueOf(digits.substring(0, dot1st))
                dgt2nd = Integer.valueOf(digits.substring(dot1st + 1, dot2nd))
            } else { // ##.##
                dgt1st = Integer.valueOf(digits.substring(0, dot1st))
                dgt2nd = Integer.valueOf(digits.substring(dot1st + 1))
            }
        } catch (ex: java.lang.NumberFormatException) {
            return digits
        }
        return "$dgt1st.$dgt2nd"
    }
}