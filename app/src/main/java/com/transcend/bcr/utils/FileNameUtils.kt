package com.transcend.bcr.utils

import java.text.DateFormat
import java.text.ParseException
import java.text.SimpleDateFormat
import java.util.*
import kotlin.jvm.Throws

object FileNameUtils {
    private val EXTENSION = "\\.\\w{3,4}"
    private val PREFIX = "[NE]?_?"
    private val DATE_TIME = "\\d{4}_\\d{4}_\\d{6}_"

    fun getDisplayName(name: String): String {
        var shortName = name.replaceFirst((PREFIX + DATE_TIME).toRegex(), "")
        return shortName.replaceFirst(EXTENSION.toRegex(), "")
    }

    fun getLastModified(name: String): Long {
        var value = name.replaceFirst(PREFIX.toRegex(), "")
        return tryCatchConvertNameToDateTime(value)
    }

    fun getModifiedDateTime(name: String): String {
        val format: DateFormat = SimpleDateFormat("yyyy/MM/dd HH:mm")
        return format.format(Date(getLastModified(name)))
    }

    private fun tryCatchConvertNameToDateTime(name: String): Long {
        return try {
            convertNameToDateTime(name)
        } catch (e: Exception) {
            0L
        }
    }

    @Throws(ParseException::class)
    private fun convertNameToDateTime(name: String): Long {
        val format: DateFormat = SimpleDateFormat("yyyy_MMdd_HHmmss")
        val date = format.parse(name)
        val calendar = Calendar.getInstance()
        calendar.time = date
        return calendar.timeInMillis
    }
}