package com.transcend.bcr.data

import android.net.Uri
import android.os.Parcelable
import java.text.ParseException
import java.text.SimpleDateFormat
import java.util.*
import kotlin.jvm.Throws
import kotlinx.parcelize.Parcelize

@Parcelize
data class FileInfo(var path: String,
                    var type: Int,
                    var size: Long
                    ) : Parcelable, Comparable<FileInfo> {
    private val EXTENSION = "\\.\\w{3,4}"
    private val PREFIX = "[NE]?_?"
    private val DATE_TIME = "\\d{4}_\\d{4}_\\d{6}_"

    var name = path.substring(path.lastIndexOf("/")+1, path.length)
    var isSelected: Boolean = false
    var uri: Uri? = null
    var displayMode = 0
    var fileDateTime = 0L

    fun getDisplayName(): String {
        var shortName = name.replaceFirst((PREFIX + DATE_TIME).toRegex(), "")
        return shortName.replaceFirst(EXTENSION.toRegex(), "")
    }

    fun getModifiedDateTime(): String {
        val format = SimpleDateFormat("yyyy/MM/dd HH:mm")
        return format.format(Date(getLastModified()))
    }

    fun getModifiedTime(): String {
        val format = SimpleDateFormat("HH:mm")
        return format.format(Date(getLastModified()))
    }

    fun getLastModified(): Long {
        var value = name.replaceFirst(PREFIX.toRegex(), "")
        return tryCatchConvertNameToDateTime(value)
    }

    private fun tryCatchConvertNameToDateTime(name: String): Long {
        return try {
            convertNameToDateTime(name)
        } catch (e: Exception) {
            fileDateTime
        }
    }

    @Throws(ParseException::class)
    private fun convertNameToDateTime(key: String): Long {
        if(key.contains("time")){
            key.replace("timelapse_","")
        }
        val format = SimpleDateFormat("yyyy_MMdd_HHmmss")
        val date = format.parse(key)
        val calendar = Calendar.getInstance()
        calendar.time = date
        return calendar.timeInMillis
    }

    override fun compareTo(other: FileInfo): Int {
        return if (other.getLastModified() - getLastModified() > 0) 1 else -1
    }
}