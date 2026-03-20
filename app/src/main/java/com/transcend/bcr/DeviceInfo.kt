package com.transcend.bcr

import com.transcend.bcr.constant.Model
import com.transcend.bcr.constant.AppConst
import com.transcend.bcr.settings.SettingItem
import com.transcend.bcr.settings.config.BaseConfig

class DeviceInfo(_model: String) {
    var model = _model
    var name = AppConst.EMPTY
    var password = AppConst.DEFAULT_PASSWORD
    var productName = AppConst.EMPTY
    var macAddress = AppConst.EMPTY
    var fwVersion = AppConst.FW_MIN_VERSION
    var pid = AppConst.EMPTY
    var hasBluetooth = (!model.contains(Model.DPB20) && !model.contains(Model.DPB52)&&!model.contains(Model.DPB10C)&&!model.contains(Model.DPB10D))
    var isTypeC = false
    var isInit = false
    var isConnect = false
    var isMSDC = false
    var waitTime = 0
    var config = BaseConfig()
    var settings = initSetting()
    var lastConnectedTime = 0L
    var epoState = 0L
    var uuid = null
    var cgaPassword = "0"
    var isBufferMode: Boolean? = null
    var isAutoRecord = false
    var battery = 0
    var isSecond = false
    var is20Min  = false
    var isFullStorage  = false
    var isFullStorageOpenLoop  = false
    var isFullStorageOpenBrowser  = false
    var screen = 0
    var deleteFile = false
    fun initSetting(): ArrayList<SettingItem> {
        var settingItems = ArrayList<SettingItem>()
        config = getConfig(model)
        config.optionsMap.forEach { item ->
            settingItems.add(SettingItem(id = item.key, options = item.value))
        }
        return settingItems
    }

    private fun getConfig(model: String?): BaseConfig {
        return try {
            val packageName = "com.transcend.bcr.settings.config."
            val configClass = Class.forName(packageName + model)
            val constructor = configClass.getConstructor()
            constructor.newInstance() as BaseConfig
        } catch (e: Exception) {
            BaseConfig()
        }
    }

    override fun toString(): String {
        return "model: $model, pid: $pid, name: $name, password: $password"
    }
}