package com.transcend.bcr.utils

import org.apache.commons.io.FilenameUtils
import java.lang.Exception

object MimeUtil {

    private val IMAGE = "image"
    private val VIDEO = "video"
    private val AUDIO = "audio"

    private val WORD = "word"
    private val PDF = "pdf"
    private val PPT = "powerpoint"
    private val EXCEL = "excel"
    private val TEXT = "text"

    fun getFileType(path: String) : Int{
        if (isPhoto(path))
            return Constant.TYPE_IMAGE
        else if (isMusic(path))
            return Constant.TYPE_MUSIC
        else if (isVideo(path))
            return Constant.TYPE_VIDEO
        else if (isDoc(path))
            return Constant.TYPE_DOC
        else
            return Constant.TYPE_OTHERS
    }

    fun getFileTypeByMimeType(mime: String): Int{
        val appleImage = "x-apple-diskimage"
        val isoImage = "x-iso9660-image"

        if (!mime.contains(appleImage) && !mime.contains(isoImage)) {
            if (mime.contains(IMAGE))
                return Constant.TYPE_IMAGE
        }

        if (mime.contains(VIDEO))
            return Constant.TYPE_VIDEO

        if (mime.contains(AUDIO))
            return Constant.TYPE_MUSIC

        if (mime.contains(TEXT) || mime.contains(PDF) || mime.contains(WORD) || mime.contains(PPT) || mime.contains(EXCEL))
            return Constant.TYPE_DOC

        return Constant.TYPE_OTHERS
    }

    fun isPhoto(path: String): Boolean {
        val mime = getMimeType(path) ?: return false
        val appleImage = "x-apple-diskimage"
        val isoImage = "x-iso9660-image"
        if (mime.contains(appleImage) || mime.contains(isoImage))
            return false
        return mime.contains(IMAGE)
    }

    fun isVideo(path: String): Boolean {
        val mime = getMimeType(path) ?: return false
        return mime.contains(VIDEO)
    }

    fun isMusic(path: String): Boolean {
        val mime = getMimeType(path) ?: return false
        return mime.contains(AUDIO)
    }

    fun isDoc(path: String): Boolean{
        val mime = getMimeType(path) ?: return false
        return mime.contains(TEXT) || mime.contains(PDF) || mime.contains(WORD) || mime.contains(PPT) || mime.contains(EXCEL)
    }

    fun getMimeType(path: String): String? {
        val ext = FilenameUtils.getExtension(path)
        return if (ext != null) {
            MimeTypeMapExt.getSingleton().getMimeTypeFromExtension(ext.lowercase())
        } else {
            try {
                val lastIndex = path.lastIndexOf(".")
                if (lastIndex == 0 || lastIndex >= path.length)
                    null
                else {
                    val ext1 = path.substring(lastIndex, path.length - 1)
                    MimeTypeMapExt.getSingleton().getMimeTypeFromExtension(ext1.lowercase())
                }
            } catch (e: Exception){
                null
            }
        }
    }

    fun getMimeTypeDetail(path: String): String? {
        val ext = FilenameUtils.getExtension(path)
        var detail: String? = null
        if (ext != null) {
            val a = MimeTypeMapExt.getSingleton().getMimeTypeFromExtension(ext.lowercase())
            detail = MimeTypeMapExt.getExtensionFromMimeType(a)
        }
        return detail ?: ext
    }

}
