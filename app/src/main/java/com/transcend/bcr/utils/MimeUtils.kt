package com.transcend.bcr.utils

import com.transcend.bcr.data.MimeTypeMap

object MimeUtils {
    private const val EXTENSION = "."

    fun isVideo(path: String): Boolean {
        return if (path.contains(EXTENSION)) {
            val mime: String = getMimeTypeFromPath(path) ?: return false
            mime.contains("video")
        } else {
            path?.contains("video") ?: false
        }
    }

    fun isImage(path: String): Boolean {
        return if (path.contains(EXTENSION)) {
            val mime: String = getMimeTypeFromPath(path) ?: return false
            mime.contains("image")
        } else {
            path?.contains("images") ?: false
        }
    }

    fun isAudio(path: String): Boolean {
        return if (path.contains(EXTENSION)) {
            val mime: String = getMimeTypeFromPath(path) ?: return false
            mime.contains("audio")
        } else {
            path?.contains("audio") ?: false
        }
    }

    private fun getMimeTypeFromPath(path: String?): String? {
        val extension: String = PathUtils.getExtension(path).lowercase()
        return getMimeTypeFromExtension(extension)
    }

    private fun getMimeTypeFromExtension(extension: String): String? {
        return MimeTypeMap().getSingleton()?.getMimeTypeFromExtension(extension)
    }
}