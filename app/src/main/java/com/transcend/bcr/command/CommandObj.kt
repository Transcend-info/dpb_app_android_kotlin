package com.transcend.bcr.command

import com.transcend.bcr.constant.AppConst

class CommandObj( _type: Int,
                 _cacheable: Boolean,
                 _getCmd: String,
                 _setCmd: String,
                 _paramsType: Int = AppConst.PARAMS_INDEX) {

    private val prefix = "0000"
    private val postFix = "-0000-1000-8000-00805f9b34fb"

    var type = _type
    var cacheable = _cacheable
    var paramsType = _paramsType

    var getCmd = if (type == AppConst.CMD_WIFI) _getCmd else prefix + _getCmd + postFix
    var setCmd = if (type == AppConst.CMD_WIFI) _setCmd else prefix + _setCmd + postFix
}