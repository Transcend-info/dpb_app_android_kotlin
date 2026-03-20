package com.transcend.bcr.utils

import java.text.SimpleDateFormat
import java.util.*

object CalendarUtils {

    fun getNowTime(): String? {
        val dateFormat = SimpleDateFormat("yyyyMMddHHmmss")
        val date = Date()
        return dateFormat.format(date)
    }

    fun getTimeZone(): String? {
        val timeZone = TimeZone.getTimeZone("GMT")
        val locale = Locale.getDefault()
        val calendar = Calendar.getInstance(timeZone, locale)
        val sdf = SimpleDateFormat("ZZZZZ")
        val date = calendar.time
        return sdf.format(date)
    }
}