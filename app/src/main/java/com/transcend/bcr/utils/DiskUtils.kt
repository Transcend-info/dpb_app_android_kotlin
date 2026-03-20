package com.transcend.bcr.utils

import com.transcend.bcr.constant.AppConst

object DiskUtils {
    fun isStorageSpaceEnough(size: Long): Boolean {
        val file = AppConst.DOWNLOAD_ROOT
        return file.usableSpace > size
    }
}
