package com.transcend.bcr.utils

import android.os.Environment

object Constant{
    var OTG_ROOT: String? = null
    val PhoneName = SystemUtil.getDeviceName()

    val KB = 1024
    val MB = KB * KB

    val TYPE_IMAGE = 1
    val TYPE_VIDEO = 2
    val TYPE_MUSIC = 3
    val TYPE_DOC = 4
    val TYPE_ENCRYPT = 5
    val TYPE_OTHERS = 6
    val onHOMEPERMISSIONS_REQUEST_WRITE_STORAGE = 86
}