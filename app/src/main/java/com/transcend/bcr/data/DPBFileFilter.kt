package com.transcend.bcr.data

import com.transcend.bcr.constant.AppConst
import com.transcend.bcr.utils.MimeUtils
import java.io.File
import java.io.FileFilter
import java.util.regex.Pattern

class DPBFileFilter(var type: Int): FileFilter {

    val PATTERN_NORMAL = "\\d"

    override fun accept(file: File): Boolean {
        return filterByFile(file) && filterByNamingRule(file)
    }

    private fun filterByFile(file: File): Boolean {
        val isFile = file.isFile
        val isExist = file.exists()
        val isHidden = file.isHidden
        val notHidden = !isHidden
        val canRead = file.canRead()
        val canWrite = true //file.canWrite();
        return isFile && isExist && notHidden && canRead && canWrite
    }

    private fun filterByNamingRule(file: File): Boolean {
        return isNamingRule(file) && isRecordings(file) && hasLocalPrefix(file)
    }

    private fun hasLocalPrefix(file: File): Boolean {
        val name = file.name
        return startWith(PATTERN_NORMAL, name)
    }

    private fun startWith(prefix: String, string: String): Boolean {
        val pattern = Pattern.compile(prefix)
        val matcher = pattern.matcher(string)
        return matcher.lookingAt()
    }

    private fun isNamingRule(file: File): Boolean {
        val pattern = getNamingRule()
        var name = file.name
        if (name.contains("-")) {
            val splitName = name.split("-".toRegex()).toTypedArray()
            if (splitName != null) {
                name = try {
                    splitName[0] + name.substring(name.lastIndexOf("."))
                } catch (e: StringIndexOutOfBoundsException) {
                    //Firebase
                    return false
                }
            }
        }
        return isMatch(name, pattern)
    }

    private fun isMatch(source: String, pattern: String): Boolean {
        val pattern = Pattern.compile(pattern)
        val matcher = pattern.matcher(source)
        return matcher.matches()
    }

    private fun getNamingRule(): String {
        val PREFIX = "[NE]?_?"
        val DATE_TIME = "\\d{4}_\\d{4}_\\d{6}_"
        val SEQUENCE = "\\d{3}"
        val CAMERA = "[AB]?"
        val EXTENSION = "\\.\\w{3,4}"
        return PREFIX + DATE_TIME + SEQUENCE + CAMERA + EXTENSION
    }

    private fun isRecordings(file: File): Boolean {
        val path: String = file.path
        return when (type) {
            AppConst.TYPE_DOWNLOAD_PHOTO -> MimeUtils.isImage(path)
            AppConst.TYPE_DOWNLOAD_AUDIO -> MimeUtils.isAudio(path)
            else ->  MimeUtils.isVideo(path)
        }
    }
}