package com.transcend.bcr.command

import com.transcend.bcr.constant.AppConst

class UsbCommandObj ( _type: Int,
                      _cacheable: Boolean,
                      _getCmd: Byte) {

    private val prefix = "0000"
    private val postFix = "-0000-1000-8000-00805f9b34fb"

    var type = _type
    var cacheable = _cacheable

    var getCmd = _getCmd
}