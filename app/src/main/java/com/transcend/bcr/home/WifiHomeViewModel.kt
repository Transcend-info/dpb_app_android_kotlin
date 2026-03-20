package com.transcend.bcr.home

import android.app.Application
import android.util.Log
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.transcend.bcr.CommandManager
import com.transcend.bcr.DeviceInfo
import com.transcend.bcr.R
import com.transcend.bcr.command.Command
import com.transcend.bcr.command.Firebase
import com.transcend.bcr.constant.AppConst
import com.transcend.bcr.constant.Model
import com.transcend.bcr.constant.State
import com.transcend.bcr.constant.Time
import com.transcend.bcr.home.TAG.CMD
import com.transcend.bcr.utils.RegexUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class WifiHomeViewModel (application: Application) : BaseViewModel(application) {
    private val context = application
    var isLoading = MutableLiveData<Boolean>().apply { value = false }
    var isGetInfoDone = MutableLiveData<Boolean>()
    var isSocketError = MutableLiveData<Boolean>().apply { value = false }
    var ssid = MutableLiveData<String>().apply { value = AppConst.EMPTY }
    var isLoopRec = MutableLiveData<Boolean>().apply { value = false }
    var statusText = MutableLiveData<String>().apply { value = AppConst.EMPTY }
    var videoLength = MutableLiveData<String>().apply { value = AppConst.EMPTY }
    var resolution = MutableLiveData<String>().apply { value = AppConst.EMPTY }
    var microphone = MutableLiveData<String>().apply { value = AppConst.EMPTY }
    var isRecording = MutableLiveData<Boolean>().apply { value = false }
    var productName = MutableLiveData<String>().apply { value = DPBInfo.productName }
    var battery = MutableLiveData<Int>().apply { value = 99 }
    var isStorage = MutableLiveData<String>().apply { value = "0" + context.getString(R.string.hr) }

    private var retry = 0
    private var cmdIndex = 0
    private var cmdList = listOf(
        Command.DEVICE_MODEL,
        Command.LOOP_RECORD,
        Command.RESOLUTION,
        Command.MICROPHONE,
        Command.WIFI_SSID,
        Command.VIDEO_LENGTH,
       )

    fun onStorageStatus(second: String) {
        try {
            if (isLoopRec.value == false) {
                val hour = second.toInt() / 3600
                val min = (second.toInt() - (hour * 3600)) / 60
                isStorage.postValue(hour.toString() + context.getString(R.string.hr) + " " +
                        min.toString() + context.getString(R.string.min))
            }
        } catch (e: Exception) {}
    }

    fun onBatteryStatus(status: String) {
        try {
            val level = status.toInt()
            battery.postValue(level)
        } catch (e: Exception) {}
    }

    fun getDPBInfo() {
        isLoading.postValue(true)
        doNextCommand()
    }

    private fun getVideoLengthValue() {
        CommandManager.execute(Command.VIDEO_LENGTH) { value, status ->
            if (status == State.SUCCESS) {
                try {
                    val options = DPBInfo.config.getSettingOptions(Command.VIDEO_LENGTH)
                    val responses = RegexUtils.stripHtmlTags(value)
                    if (isCommandSuccess(responses) && responses.size > 2) {
                        val resourceId = context.resources.getIdentifier(options[Integer.valueOf(responses[2])], "string", context.packageName)
                        val str = context.resources.getString(resourceId).replace("\n", "").replace("Mins", "Min")
                        videoLength.postValue(str)
                        addLog(CMD, "[VideoLength]: $str")
                    } else if (value.toInt() in 0..2) { // Cached processed value
                        val resourceId = context.resources.getIdentifier(options[value.toInt()], "string", context.packageName)
                        val str = context.resources.getString(resourceId).replace("\n", "").replace("Mins", "Min")
                        videoLength.postValue(str)
                        addLog(CMD, "[VideoLength]: $str")
                    }
                } catch (e: Exception) {
                    videoLength.postValue(context.getString(R.string.loading))
                }
                doNextCommand()
            } else {
                onGetInfoFail()
            }
        }
    }

    private fun getDeviceModel() {
        if (DPBInfo.model == AppConst.EMPTY) {
            CommandManager.execute(Command.GET_DEVICE) { value, status ->
                val responses = RegexUtils.stripHtmlTags(value)
                if (isCommandSuccess(responses) || status == State.SUCCESS) {
                    Log.d(AppConst.TAG, "DEVICE_MODEL: $value")
                    if (value.contains(Model.DPB20, true)) {
                        DPBInfo = DeviceInfo(Model.DPB20)
                        productName.postValue(Model.DPB20)
                        addLog(CMD, "[DEVICE_MODEL]: DPB20")
                    } else if (value.contains(Model.DPB52, true)) {
                        DPBInfo = DeviceInfo(Model.DPB52)
                        productName.postValue(Model.DPB52)
                        addLog(CMD, "[DEVICE_MODEL]: DPB52")
                    }
                    DPBInfo.password = tmpDPBInfo.password
                    getFwVersion(value)
                    doNextCommand()
                } else {
                    try {
                        val statusCode = responses[1]
                        Firebase.addInfo(Firebase.KEY_GET_INFO_STATUS_CODE, statusCode)
                    } catch (e: Exception) {}
                    onGetInfoFail()
                }
            }
        } else {
            productName.postValue(DPBInfo.model)
            doNextCommand()
        }
    }

    private fun getFwVersion(response: String) {
        try {
            val version = response.substring(response.indexOf("<Version>")+9, response.indexOf("</Version>"))
            DPBInfo.fwVersion = version
            Log.d(AppConst.TAG, "Fw version: "+DPBInfo.fwVersion)
            addLog(CMD, "[FwVersion]: $version")
        } catch (e: Exception) {}
    }

    private fun getLoopRec() {
        CommandManager.execute(Command.LOOP_RECORD) { value, status ->
            val responses = RegexUtils.stripHtmlTags(value)
            if (isCommandSuccess(responses) || status == State.SUCCESS) {
                Log.d(AppConst.TAG, "LOOP_RECORD: $value")
                if (responses.isNotEmpty()) {
                    if ((responses.size > 2 && responses[2] == State.ON) || value == State.ON) {
                        isLoopRec.postValue(true)
                        addLog(CMD, "[LOOP_RECORD]: 1")
                    } else {
                        isLoopRec.postValue(false)
                        addLog(CMD, "[LOOP_RECORD]: 0")
                    }
                } else {
                    if (value == State.ON) {
                        isLoopRec.postValue(true)
                        addLog(CMD, "[LOOP_RECORD]: 1")
                    } else {
                        isLoopRec.postValue(false)
                        addLog(CMD, "[LOOP_RECORD]: 0")
                    }
                }
                doNextCommand()
            } else {
                onGetInfoFail()
            }
        }
    }

    private fun getResolutionValue() {
        CommandManager.execute(Command.RESOLUTION) { value, status ->
            val responses = RegexUtils.stripHtmlTags(value)
            if (status == State.SUCCESS) {
                try {
                    if (isCommandSuccess(responses) && responses.size > 2) {
                        val options = DPBInfo.config.getSettingOptions(Command.RESOLUTION)
                        resolution.postValue(options[Integer.valueOf(responses[2])])
                        Log.d(AppConst.TAG, "RESOLUTION: $value")
                        addLog(CMD, "[Resolution]: "+Integer.valueOf(responses[2]))
                    } else if (value.toInt() in 0..1) { // Cached processed value
                        val options = DPBInfo.config.getSettingOptions(Command.RESOLUTION)
                        resolution.postValue(options[value.toInt()])
                        addLog(CMD, "[Resolution]: "+value.toInt())
                    }
                } catch (e: Exception) {
                    resolution.postValue(context.getString(R.string.loading))
                }
                doNextCommand()
            } else {
                onGetInfoFail()
            }
        }
    }

    private fun getMicrophoneValue() {
        CommandManager.execute(Command.MICROPHONE) { value, status ->
            val responses = RegexUtils.stripHtmlTags(value)
            if (status == State.SUCCESS) {
                try {
                    if (isCommandSuccess(responses) && responses.size > 2) {
                        Log.d(AppConst.TAG, "MICROPHONE: $value")
                        //addLog(CMD, "[Microphone]: $value")
                        if (responses[2] == State.ON) {
                            microphone.postValue(context.getString(R.string.on))
                        } else {
                            microphone.postValue(context.getString(R.string.off))
                        }
                    } else if (value.toInt() in 0..1) { // Cached processed value
                        if (value == State.ON) {
                            microphone.postValue(context.getString(R.string.on))
                        } else {
                            microphone.postValue(context.getString(R.string.off))
                        }
                    }
                } catch (e: Exception) {
                    microphone.postValue(context.getString(R.string.loading))
                }
                doNextCommand()
            } else {
                onGetInfoFail()
            }
        }
    }

    private fun getSSID() {
        if (DPBInfo.name == AppConst.EMPTY) {
            CommandManager.execute(Command.WIFI_SSID) { value, status ->
                val responses = RegexUtils.stripHtmlTags(value)
                if (status == State.SUCCESS) {
                    if (isCommandSuccess(responses) && responses.size > 2) {
                        Log.d(AppConst.TAG, "WIFI_SSID: $value")
                        val dpbSSID = responses[2]
                        ssid.postValue(dpbSSID)
                        DPBInfo.name = dpbSSID
                        addLog(CMD, "[SSID]: $dpbSSID")
                    }
                    doNextCommand()
                } else {
                    onGetInfoFail()
                }
            }
        } else {
            ssid.postValue(DPBInfo.name)
            doNextCommand()
        }
    }

    private fun doNextCommand() {
        if (cmdIndex < cmdList.size) {
            when (cmdList[cmdIndex++]) {
                Command.DEVICE_MODEL -> getDeviceModel()
                Command.LOOP_RECORD  -> getLoopRec()
                Command.RESOLUTION   -> getResolutionValue()
                Command.MICROPHONE   -> getMicrophoneValue()
                Command.VIDEO_LENGTH -> getVideoLengthValue()
                Command.WIFI_SSID    -> getSSID()
            }
        } else {
            onGetInfoDone()
        }
    }

    private fun isCommandSuccess(responses: List<String>): Boolean {
        return responses.size > 1 && responses[1] == State.COMMAND_SUCCESS
    }

    private fun onGetInfoDone() {
        isGetInfoDone.postValue(true)
    }

    private fun onGetInfoFail() {
        if (retry < AppConst.MAX_RETRY_COMMAND_TIME) {
            retryCurCommand()
            isSocketError.postValue(true)
        } else {
            isGetInfoDone.postValue(false)
            cmdIndex = 0
        }
    }

    private fun retryCurCommand() {
        viewModelScope.launch(Dispatchers.IO) {
            retry++
            delay(Time.DELAY_RETRY_COMMAND * retry)
            if (cmdIndex <= cmdList.size && cmdIndex > 0) {
                cmdIndex--
                doNextCommand()
            }
        }
    }
}