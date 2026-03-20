package com.transcend.bcr.data

import com.transcend.bcr.constant.AppConst
import com.transcend.bcr.utils.MimeUtils
import java.io.File
import java.io.FileFilter
import java.util.regex.Pattern

class FileFilter(var type: Int): FileFilter {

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
        return isRecordings(file)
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