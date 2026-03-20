package com.transcend.bcr.utils

import org.apache.commons.io.FilenameUtils

object PathUtils {
    /**
     * Path			/xxx/yyy/zzz/ABC.abc
     * Directory	/xxx/yyy/zzz/
     * Name			ABC.abc
     * Title		ABC
     * Extension	abc
     */
    fun getName(path: String?): String {
        return FilenameUtils.getName(path)
    }

    fun getTitle(path: String?): String {
        return FilenameUtils.getBaseName(path)
    }

    fun getExtension(path: String?): String {
        return FilenameUtils.getExtension(path)
    }
}