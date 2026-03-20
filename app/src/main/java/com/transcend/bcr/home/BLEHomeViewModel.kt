package com.transcend.bcr.home

import android.app.AlertDialog
import android.app.Application
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PorterDuff
import android.net.wifi.WifiManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.appcompat.app.AppCompatActivity
import androidx.core.net.toUri
import androidx.databinding.ObservableField
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import com.transcend.bcr.CommandManager
import com.transcend.bcr.DeviceInfo
import com.transcend.bcr.R
import com.transcend.bcr.command.BleModelCommand
import com.transcend.bcr.command.Command
import com.transcend.bcr.command.Firebase
import com.transcend.bcr.constant.*
import com.transcend.bcr.home.BaseFragment.Companion.isAutoRecord
import com.transcend.bcr.preference.AppPref
import com.transcend.bcr.utils.*
import com.transcend.bcr.utils.UsbUtils.uuid
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.File

class BLEHomeViewModel(application: Application) : BaseViewModel(application) {
    private val TAG = "HomePage"
    private val context = application

    var isDPBWifiConnected = MutableLiveData<Boolean>().apply { value = false }
    var isDPBWifiOn = MutableLiveData<Boolean>().apply { value = false }
    var isLoading = MutableLiveData<Boolean>().apply { value = true }
    var isGetInfoDone = MutableLiveData<Boolean>().apply { value = false }
    var battery = MutableLiveData<Int>().apply { value = 100 }
    var storage = MutableLiveData<String>().apply { value = application.getString(R.string.updating) }
    var productName = MutableLiveData<String>().apply { value = DPBInfo.productName }
    var ssid = MutableLiveData<String>().apply { value = AppConst.EMPTY }
    var isCharging = MutableLiveData<Boolean>().apply { value = false }
    /** True: write through sd card; False: only write to ram */
    var isRecordMode = MutableLiveData<Boolean>().apply { value = false }
    var isAutoRec = MutableLiveData<Boolean>().apply { value = false }
    var isLoopRec = MutableLiveData<Boolean>().apply { value = false }
    var isStealthMode = MutableLiveData<Boolean>().apply { value = false }
    var isGPSEnabled = MutableLiveData<Boolean>().apply { value = AppPref.isGPSDataEnabled(context) }
    var videoLength = MutableLiveData<String>().apply { value = application.getString(R.string.loading) }
    var resolution = MutableLiveData<String>().apply { value = application.getString(R.string.loading) }
    var microphone = MutableLiveData<String>().apply { value = application.getString(R.string.loading) }
    var statusText = MutableLiveData<String>().apply { value = AppConst.EMPTY }
    var settingIndex = MutableLiveData<Int>().apply { value = 0 }
    var isGettingSetting = MutableLiveData<Boolean>().apply { value = true }
    var needResetBle = MutableLiveData<Boolean>().apply { value = false }
    var isPowerSavingMode = MutableLiveData<Boolean>().apply { value = false }
    var recordingState = MutableLiveData<String>().apply { value = application.getString(R.string.recording) }
    var isSDcardError = MutableLiveData<Boolean>().apply { value = false }

    var wifiTimer: Job = Job()
    var DPB40GoSetting  = false
    private var isDPBWifiConnecting = false
    private var checkFwVersion = false
    private var cmdIndex = 0
    private var retry = 0

    var cmdList = listOf(
        Command.PID,
        Command.DEVICE_MODEL,
        Command.RESOLUTION,
        Command.NOW_MODE,
        Command.LOOP_RECORD,
        Command.STEALTH_MODE,
        Command.MICROPHONE,
        Command.AUTO_RECORD,
        Command.WIFI_SSID,
        Command.VIDEO_LENGTH,
        Command.MODE_CHANGE,
        Command.SDCARD_AVAILABLE,
        Command.BATTERY_STATUS,
        Command.WIFI,
        Command.BATTERY_INFO,
        Command.CGA_PASSWORD
        //Command.FIRMWARE_VERSION
    )

    fun checkWifiStatus() {
        if (isDpbIP()) {
            isDPBWifiConnected.postValue(true)
            if (cmdIndex == 0) {
                isLoading.postValue(false)
            }
            if (AppPref.isTemporarilyDirectToWiFiSettings(context)) {
                getPassword()
                AppPref.setTemporarilyDirectToWiFiSettings(context, false)
            }
        }
    }

    fun openDPBWifi() {
        isLoading.postValue(true)
        if (hasMultiWifiChannel() && !NetworkUtils.is5GBandSupported(context) &&(DPBInfo.model!=Model.DPB5071&& DPBInfo.model!=Model.DPB5070) &&!DPBInfo.isFullStorage) {
            CommandManager.execute(Command.WIFI_BAND, Parameter.BAND_2POINT4_GHZ) { _, status ->
                if (status == State.SUCCESS) {
                    CommandManager.execute(Command.WIFI, Parameter.OPEN_WIFI) { value, status ->
                        Log.d(TAG, "openDPBWifi: $value")
                        if (status == State.FAIL) {
                            isLoading.postValue(false)
                        } else if (status == State.SUCCESS) {
                            isDPBWifiConnecting  = true
//                            DPBInfo.isFullStorage = false
                        }
                    }
                } else {
                    isLoading.postValue(false)
                }
            }
        } else {
            if(DPBInfo.model!=Model.DPB5071&& DPBInfo.model!=Model.DPB5070){
                if(DPBInfo.isFullStorage){
                    if(isDPBWifiConnected.value==true && DPBInfo.isFullStorageOpenLoop){
                        CommandManager.execute(Command.WIFI, Parameter.DISABLE_WIFI) { value, status ->
                            Log.d(TAG, "openDPBWifi: $value")
                            if (status == State.FAIL) {
                                isLoading.postValue(false)
                            } else if (status == State.SUCCESS) {
//                                CommandManager.execute(Command.WIFI, Parameter.OPEN_WIFI) { value, status ->
//                                    Log.d(TAG, "openDPBWifi: $value")
//                                }
                            }
                        }
                    }else{
                        if(DPBInfo.isFullStorageOpenLoop){
                            CommandManager.execute(Command.WIFI) { value, _ ->
                                Log.d(TAG, "Wifi status: $value")
                                if (value == State.WIFI_OFF) {
                                    CommandManager.execute(Command.WIFI, Parameter.OPEN_WIFI) { value, status ->
                                        Log.d(TAG, "openDPBWifi: $value")
                                        if (status == State.FAIL) {
                                            isLoading.postValue(false)
                                        } else if (status == State.SUCCESS) {
                                            isDPBWifiConnecting  = true
                                        }
                                    }
                                } else {
                                    CommandManager.execute(Command.WIFI, Parameter.DISABLE_WIFI) { value, status ->
                                        Log.d(TAG, "openDPBWifi: $value")
                                        if (status == State.FAIL) {
                                            isLoading.postValue(false)
                                        } else if (status == State.SUCCESS) {
                                        }
                                    }
                                }
                            }
                        }else{
                            CommandManager.execute(Command.WIFI, Parameter.OPEN_WIFI) { value, status ->
                                Log.d(TAG, "openDPBWifi: $value")
                                if (status == State.FAIL) {
                                    isLoading.postValue(false)
                                } else if (status == State.SUCCESS) {
                                    isDPBWifiConnecting  = true
                                }
                            }
                        }
                    }
                    }else{
                        CommandManager.execute(Command.WIFI, Parameter.OPEN_WIFI) { value, status ->
                            Log.d(TAG, "openDPBWifi: $value")
                            if (status == State.FAIL) {
                                isLoading.postValue(false)
                            } else if (status == State.SUCCESS) {
                                isDPBWifiConnecting  = true
                            }
                        }
                    }
            }else{
                if(DPBInfo.isFullStorage){
                    if(isDPBWifiConnected.value==true && DPBInfo.isFullStorageOpenLoop){
                        CommandManager.executeWithRetry(Command.FA99, "0003100") { value, status ->
                            Log.d(TAG, "openDPBWifi: $value")
                            if (status == State.FAIL) {
                                isLoading.postValue(false)
                            }
                        }
                    }else{
                        CommandManager.executeWithRetry(Command.FA99, "0003101") { value, status ->
                            Log.d(TAG, "openDPBWifi: $value")
                            if (status == State.FAIL) {
                                isLoading.postValue(false)
                            } else if (status == State.SUCCESS) {
//                                readFa99Wifi()
                            }
                        }
                    }
                }else{
                    CommandManager.executeWithRetry(Command.FA99, "0003101") { value, status ->
                        Log.d(TAG, "openDPBWifi: $value")
                        if (status == State.FAIL) {
                            isLoading.postValue(false)
                        } else if (status == State.SUCCESS) {
                            readFa99Wifi()
                        }
                    }
                }

            }
        }
        setWifiNotifyTimeout()
    }

    private fun hasMultiWifiChannel(): Boolean {
        return DPBInfo.config.hasMultiWifiChannel
    }

    private fun setWifiNotifyTimeout() {
        wifiTimer = viewModelScope.launch {
            delay(Time.TIMEOUT_WAIT_WIFI_NOTIFY)
            if(DPBInfo.model!=Model.DPB5071&& DPBInfo.model!=Model.DPB5070){
                CommandManager.execute(Command.WIFI) { value, _ ->
                    Log.d(TAG, "Wifi status: $value")
                    if (value == State.WIFI_OFF) {
                        Firebase.addInfo(Firebase.KEY_WIFI_OPEN, false)
                        /** Retry open Wi-Fi */
                        CommandManager.execute(Command.WIFI, Parameter.OPEN_WIFI) { value, status ->
                            Log.d(AppConst.TAG, "openDPBWifi: $value")
                            isLoading.postValue(false)
                        }
                    } else {
                        if(!DPBInfo.isFullStorage){
                            isDPBWifiOn.postValue(true)
                        }
                        Firebase.addInfo(Firebase.KEY_WIFI_OPEN, true)
                    }
                }
            }else{
                CommandManager.executeWithRetry(Command.FA99, "000210") { value, status ->
                    Log.d(TAG, "openDPBWifi: $value")
                    if (status == State.FAIL) {
                        isLoading.postValue(false)
                    } else if (status == State.SUCCESS) {
                        readFa99Wifi()
                    }
                }
            }
        }
    }
    private fun readFa99Wifi(){
        CommandManager.executeWithRetry(Command.FA99) { value, status ->
            if (status == State.SUCCESS) {
                try {
                    val len = DataUtils.hexToString(value.substring(2..3))
                    val index = value.substring(4..5)
                    val result = value.substring(6,7)
                    when (index) {
                        "10" -> {
                            if (result == State.WIFI_OFF) {
                                isDPBWifiOn.postValue(false)
                            }else{
                                isDPBWifiOn.postValue(true)
                            }
                        }
                    }
                    Log.d(TAG, "e: "+result)
                } catch (e: Exception) {
                    Log.d(TAG, "e: "+e)
                }
            }else{
                Log.d(TAG, "RESOLUTION: $value")
            }
        }
    }

    fun openWifi(){
        CommandManager.executeWithRetry(Command.FA99, "0003101") { value, status ->
            Log.d(TAG, "openDPBWifi: $value")
            if (status == State.FAIL) {
                isLoading.postValue(false)
            } else if (status == State.SUCCESS) {
//                readFa99Wifi()
//                checkWifiStatus()
            }
        }
    }


    private fun isDpbIP(): Boolean {
        val manager = context.getSystemService(AppCompatActivity.WIFI_SERVICE) as WifiManager
        val wifiInfo = manager.connectionInfo
        val ip = wifiInfo.ipAddress
        return NetworkUtils.isDPBWifi(ip)
    }

    fun onWifiConnected() {
        var ssid = NetworkUtils.getWifiSSID(context)
        if (ssid == DPBInfo.name /*&& isDPBWifi()*/) {
            isDPBWifiConnected.postValue(true)
            isLoading.postValue(false)
        }
    }
    fun onStorageStatus(second: String) {
        val time:String = if(DPBInfo.model==Model.DPB5071|| DPBInfo.model==Model.DPB5070){
            val ln = second.substring(2..3).toInt()
            second.substring(4..(3+ln))
        }else{
            second
        }

        try {
            if (isLoopRec.value == false) {
                if(time!=AppConst.DEFAULT_STORAGE && time!=AppConst.DPB40_DEFAULT_STORAGE){
                    val hour = time.toInt() / 3600
                    val min = (time.toInt() - (hour * 3600)) / 60
                    if(time.toInt()==0 &&!DPBInfo.deleteFile){
                        storage.postValue(hour.toString() + context.getString(R.string.hr) + " " +
                                min.toString() + context.getString(R.string.min))
                        if(!DPBInfo.isFullStorageOpenLoop){
                            recordingState.postValue(context.getString(R.string.stop_recording_mode))
                            DPBInfo.isFullStorage = true
                        }
                    }else if(time.toInt()<0){
                        storage.postValue("Card error")
                    }else{
                        if(recordingState.value == context.getString(R.string.stop_recording_mode)){
                            recordingState.postValue(context.getString(R.string.recording))
                        }
                        DPBInfo.isFullStorage = false
                        DPBInfo.deleteFile  = false
                        DPBInfo.isFullStorageOpenLoop  = false
                        DPBInfo.isFullStorageOpenBrowser  = false

                        storage.postValue(hour.toString() + context.getString(R.string.hr) + " " +
                                min.toString() + context.getString(R.string.min))
                        getBatteryLevel()

                    }
                }
            }else{
                DPBInfo.isFullStorage = false
            }
        } catch (e: Exception) {}
    }

    fun openLoopRec(){
        if(DPBInfo.model==Model.DPB5071|| DPBInfo.model==Model.DPB5070) {
            writeFa99("0003021")
        }else{
            CommandManager.execute(Command.LOOP_RECORD,"1") { _, status ->
                if (status == State.SUCCESS) {
                    openDPBWifi()
                    Handler(Looper.getMainLooper()).postDelayed({
                        isLoopRec.postValue(true)
                        isAutoRec.postValue(false)
                        isRecordMode.postValue(true)
                        recordingState.postValue(context.getString(R.string.recording))
                        isLoading.postValue(false)
                    },10000)
                }else{
                    CommandManager.execute(Command.LOOP_RECORD,"1") { _, status ->
                        openDPBWifi()
                        Handler(Looper.getMainLooper()).postDelayed({
                            isLoopRec.postValue(true)
                            isAutoRec.postValue(false)
                            isRecordMode.postValue(true)
                            recordingState.postValue(context.getString(R.string.recording))
                            isLoading.postValue(false)
                        },10000)
                    }
                }
            }
        }
    }

    fun disableWifi(){
        if(DPBInfo.model==Model.DPB5071|| DPBInfo.model==Model.DPB5070) {
            isLoading.postValue(true)
            Handler(Looper.getMainLooper()).postDelayed({
                        CommandManager.execute(Command.WIFI, Parameter.DISABLE_WIFI) { _, _ ->
                        }
                    },3000)

        }
    }

    fun onBatteryStatus(status: String) {
        try {
            val level = status.toInt()
            if (level <= 100) {
                if(level==0){
                    battery.postValue(DPBInfo.battery)
                }else{
                    battery.postValue(level)
                }
                DPBInfo.battery = level
                Firebase.addInfo(Firebase.KEY_BATTERY_LEVEL, status)
                Firebase.logInfo(Firebase.KEY_BATTERY_LEVEL, status)
            }
        } catch (e: Exception) {}
        CommandManager.writeCache(Command.BATTERY_STATUS, status)
    }

    fun onNowModeStatus(status: String) {
        try {
            when (status) {
                State.NOW_MODE_CHARGING -> {
                    isCharging.postValue(true)
                    broadcastEvent(Event.DPB_CHARGING, "true")
                }
                State.NOW_MODE_MSDC -> {
                    isCharging.postValue(false)
                }
                else -> {
                    isCharging.postValue(false)
                    broadcastEvent(Event.DPB_CHARGING, "false")
                }
            }
            CommandManager.writeCache(Command.NOW_MODE, status)

        } catch (e: Exception) {}
    }

    fun onStealthModeStatus(status: String) {
        try {
            val stealthStr = context.getString(R.string.settings_entry_stealth_mode) + AppConst.COLON
            if (status == State.OFF) {
                isStealthMode.postValue(false)
                statusText.postValue(stealthStr + context.getString(R.string.string_off))
            } else {
                isStealthMode.postValue(true)
                statusText.postValue(stealthStr + context.getString(R.string.string_on))
            }
            isLoading.postValue(false)
        } catch (e: Exception) {}
    }

    fun onMicrophoneStatus(status: String) {
        try {
            val microphoneStr = context.getString(R.string.settings_entry_microphone) + AppConst.COLON
            if (status == State.OFF) {
                statusText.postValue(microphoneStr + context.getString(R.string.string_off))
                microphone.postValue(context.getString(R.string.string_off))
            } else {
                statusText.postValue(microphoneStr + context.getString(R.string.string_on))
                microphone.postValue(context.getString(R.string.string_on))
            }
            isLoading.postValue(false)
        } catch (e: Exception) {}
    }

    fun onModeChange(status: String) {
        isLoading.postValue(false)

        val result = if(DPBInfo.model==Model.DPB5071|| DPBInfo.model==Model.DPB5070){
            status.last().toString()
        }else{
            status
        }
        if (!isAutoRecord) {
            DPBInfo.isAutoRecord = false
            if (result == State.MODE_CHANGE_RECORD) {
                isRecordMode.postValue(true)
                statusText.postValue(context.getString(R.string.string_recording_mode))
                DPBInfo.isBufferMode = false
            } else {
                isRecordMode.postValue(false)
                statusText.postValue(context.getString(R.string.buffering))
                DPBInfo.isBufferMode = true
            }
        }else{
            DPBInfo.isAutoRecord = true
            DPBInfo.isBufferMode = false
        }
    }

    fun onSnapShot() {
        isLoading.postValue(false)
        statusText.postValue(context.getString(R.string.snapshot))
    }

    fun getDPBInfo() {
        if (cmdIndex == 0) {
            retry = 0
            isGettingSetting.postValue(true)
            if(tmpDPBInfo.productName==Model.DPB40){
                if (tmpDPBInfo.model != AppConst.EMPTY) {
                    DPBInfo = tmpDPBInfo
                }
//                getFa99()
                writeFa99("000201",true)
            }else{
//                if(DPBInfo.productName==ProductName.DPB30 && VersionUtils.numberOf(DPBInfo.fwVersion) >= VersionUtils.numberOf("1.9.1")){
//                    getStorageStatus()
//                }else{
                    doNextCommand()
//                }

            }
        }
    }

    private fun getVideoLengthValue() {
        CommandManager.execute(Command.VIDEO_LENGTH) { value, status ->
            try {
                if (status == State.SUCCESS) {
                    Log.d(TAG, "VIDEO_LENGTH: $value")
                    addLog(com.transcend.bcr.home.TAG.CMD, "[VideoLength]: $value")
                    if(value == "3"){
                        DPBInfo.config.support20min(3)
                        DPBInfo.is20Min = true
                    }

                    val options = tmpDPBInfo.config?.getSettingOptions(Command.VIDEO_LENGTH)
                    val index = if (value.toInt() >= options!!.size) 0 else value.toInt()
                    val resourceId = context.resources.getIdentifier(options[index], "string", context.packageName)
                    val str = context.resources.getString(resourceId).replace("\n", " ").replace("Mins", "Min")
                    videoLength.postValue(str)
                }
            } catch (e: Exception) {

            }
            doNextCommand()
        }
    }

    /** 0:none, 1:MSDC, 2: charging */
    fun getNowMode(isPeriodicUpdate: Boolean = false) {
        var needClearBleCache = false
        CommandManager.execute(Command.NOW_MODE) { value, status ->
            if (status == State.SUCCESS) {
                Log.d(TAG, "NOW_MODE: $value")
                if (value == State.NOW_MODE_CHARGING) {
                    isCharging.postValue(true)
                    broadcastEvent(Event.DPB_CHARGING, "true")
                } else if (value == State.NOW_MODE_NONE) {
                    isCharging.postValue(false)
                    broadcastEvent(Event.DPB_CHARGING, "false")
                } else if (value != State.NOW_MODE_MSDC) {
                    /* Using now mode info to check whether to reset bluetooth (shifted characteristic issue).*/
                    needClearBleCache = true
                    needResetBle.postValue(true)
                }
                if (!isPeriodicUpdate && !needClearBleCache) {
                    addLog(com.transcend.bcr.home.TAG.CMD, "[NowMode]: $value")
                    doNextCommand()
                }
            } else if (!isPeriodicUpdate) {
                onCommandFail()
            }
        }
    }

    private fun getDeviceModel() {
        if (DPBInfo.model == AppConst.EMPTY) {
            CommandManager.execute(Command.DEVICE_MODEL) { value, status ->
                if (status == State.SUCCESS) {
                    Log.d(TAG, "DEVICE_MODEL: $value")
                    addLog(com.transcend.bcr.home.TAG.CMD, "[DeviceModel]: $value")
                    DPBInfo = DeviceInfo(value.replace("DPB30A", "DPB30"))
                    DPBInfo.macAddress = tmpDPBInfo.macAddress
                    DPBInfo.password = tmpDPBInfo.password
                    if (value.contains(Model.DPB30, true)) {
                        productName.postValue(Model.DPB30)
                    } else if (value.contains(Model.DPB60, true)) {
                        productName.postValue(Model.DPB60)
                    } else if (value.contains(Model.DPB70, true)) {
                        productName.postValue(Model.DPB70)
                    }else{
                        if(DPBInfo.model.contains(Model.DPB60)){
                            productName.postValue(Model.DPB60)
                            DPBInfo = DeviceInfo(Model.DPB60)
                        }
                        if(DPBInfo.model==Model.DPB70){
                            productName.postValue(Model.DPB70)
                        }
                    }
                    doNextCommand()
                } else {
                    onCommandFail()
                }
            }
        } else {
//            if (tmpDPBInfo.model != AppConst.EMPTY) {
//                DPBInfo = tmpDPBInfo
//            }
            val name = DPBInfo.config.productName
            if (name.contains(Model.DPB30, true)) {
                productName.postValue(Model.DPB30)
            } else if (name.contains(Model.DPB60, true)) {
                productName.postValue(Model.DPB60)
            } else if (name.contains(Model.DPB70, true)) {
                productName.postValue(Model.DPB70)
            }else{
                if(DPBInfo.model.contains(Model.DPB60)){
                    productName.postValue(Model.DPB60)
                    DPBInfo = DeviceInfo(Model.DPB60)
                }
                if(DPBInfo.model==Model.DPB70){
                    productName.postValue(Model.DPB70)
                }
            }
            checkFwVersion = true
            doNextCommand()
        }
    }

    private fun getPid() {
        if (DPBInfo.pid == AppConst.EMPTY) {
            CommandManager.execute(Command.PID) { value, status ->
                if (status == State.SUCCESS) {
                    Log.d(TAG, "PID: $value")
                    addLog(com.transcend.bcr.home.TAG.CMD, "[Pid]: $value")
                    DPBInfo = DeviceInfo(AppConst.DEVICE_NAME_PREFIX+value)
                    DPBInfo.macAddress = tmpDPBInfo.macAddress
                    DPBInfo.password = tmpDPBInfo.password
                    DPBInfo.pid = value
                }
                doNextCommand()
            }
        } else {
            doNextCommand()
        }
    }

    private fun getLoopRec() {
        CommandManager.execute(Command.LOOP_RECORD) { value, status ->
            if (status == State.SUCCESS) {
                Log.d(TAG, "LOOP_RECORD: $value")
                addLog(com.transcend.bcr.home.TAG.CMD, "[LoopRec]: $value")
                if (value == State.ON) {
                    isLoopRec.postValue(true)
                }
            }
            doNextCommand()
        }
    }

    private fun getStorage() {
        CommandManager.execute(Command.LOOP_RECORD) { value, status ->
            if (status == State.SUCCESS) {
                Log.d(TAG, "LOOP_RECORD: $value")
                addLog(com.transcend.bcr.home.TAG.CMD, "[LoopRec]: $value")
                if (value == State.ON) {
                    isLoopRec.postValue(true)
                }
            }
            doNextCommand()
        }
    }
    private fun getResolutionValue() {
        CommandManager.execute(Command.RESOLUTION) { value, status ->
            if (status == State.SUCCESS) {
                try {
                    Log.d(TAG, "RESOLUTION: $value")
                    addLog(com.transcend.bcr.home.TAG.CMD, "[Resolution]: $value")
                        val options = DPBInfo.config?.getSettingOptions(Command.RESOLUTION)
                        val index = if (value.toInt() >= options!!.size) 0 else value.toInt()
                        resolution.postValue(options[index])
                } catch (e: Exception) {
                    Log.d(TAG, "e: "+e)
                }
            }
            doNextCommand()
        }
    }

    private fun readFa99(){
        CommandManager.executeWithRetry(Command.FA99) { value, status ->
            if (status == State.SUCCESS) {
                try {
                    val len = DataUtils.hexToString(value.substring(2..3))
                    val index = value.substring(4..5)
                    val result = value.substring(6,7)
                    when (index) {
                        "0E" -> {
//                           if(result.toInt()==0){
//                               recordingState.postValue(context.getString(R.string.stop_recording_mode))
//                               DPBInfo.isFullStorage = true
//                           }
//                            getBatteryLevel()
                        }
                        "01" -> {
                            val options = tmpDPBInfo.config.getSettingOptions(Command.RESOLUTION)
                            val resolutionIndex = if (result.toInt() >= options.size) 0 else result.toInt()
                            resolution.postValue(options[resolutionIndex])
                            writeFa99("000205",true)
                        }
                        "05" -> {
                            if (result == State.ON) {
                                microphone.postValue(context.getString(R.string.on))
                            } else {
                                microphone.postValue(context.getString(R.string.off))
                            }
                            writeFa99("000202",true)
                        }
                        "02" -> {
                        if (result == State.ON) {
                            isLoopRec.postValue(true)
                        } else {
                            isLoopRec.postValue(false)
//                            getAvailableStorage()
                        }
                        writeFa99("000206",true)
                        }
                        "06" -> {
                            if (result == State.ON) {
                                isStealthMode.postValue(true)
                            } else {
                                isStealthMode.postValue(false)
                            }
                            writeFa99("000203",true)
                        }
                        "03" -> {
                            val options = DPBInfo.config.getSettingOptions(Command.VIDEO_LENGTH)
                            val videoLengthIndex = if (result.toInt() >= options.size) 0 else result.toInt()
                            val resourceId = context.resources.getIdentifier(options[videoLengthIndex], "string", context.packageName)
                            val str = context.resources.getString(resourceId).replace("\n", "").replace("Mins", "Min")
                            videoLength.postValue(str)
                            writeFa99("000258",true)
                        }
                        "58" -> {
                            val fw = value.substring(6,6+len!!-2)
                            DPBInfo.fwVersion = fw
                            Log.d(TAG, "FIRMWARE_VERSION: $value")
                            addLog(com.transcend.bcr.home.TAG.CMD, "[FwVersion]: $value")
                            if (fw.contains(".")) {
                                var cacheFwVer = AppPref.getCacheFwVersion(context, Model.DPB5071)
                                if (VersionUtils.hasLatestFirmware(cacheFwVer, DPBInfo.fwVersion)) {
                                    AppPref.setCacheFwVersion(context, Model.DPB5071, DPBInfo.fwVersion)
                                }
                            }
                            writeFa99("000257",true)
                        }
                        "57" -> {
                            val model = value.substring(6,6+len!!-2)
                            if (DPBInfo.model == AppConst.EMPTY) {
                                DPBInfo.model = model
                            }else{
                                if (tmpDPBInfo.model != AppConst.EMPTY) {
                                    DPBInfo = tmpDPBInfo
                                }
                                productName.postValue(Model.DPB40)
                            }
                            writeFa99("000211",true)
                        }
                        "11" -> {
                            isAutoRec.postValue(false)
                            if (result == State.ON) {
                                isRecordMode.postValue(false)
                            } else {
                                isRecordMode.postValue(true)
                                statusText.postValue(context.getString(R.string.string_recording_mode))

                            }
                            writeFa99("000253",true)
                        }
                        "53" -> {
                            val password = value.substring(6,6+len!!-2)
                            Log.d(TAG, "WIFI_PASS: $password")
                            DPBInfo.password = password
                            DPBInfo.macAddress = tmpDPBInfo.macAddress
                            writeFa99("000210",true)
                        }
                        "10" -> {
                            isDPBWifiConnecting = (result != State.WIFI_OFF)
                            checkWifiStatus()
                            writeFa99("000212",true)
                        }
                        "12" -> {
                            if(isSupportModeChange()){
                                writeFa99("000214",true)
                            }else{
                                writeFa99("000252",true)
                            }
                        }
                        "14" -> {
                            if (result == State.ON) {
                                isAutoRec.postValue(true)
                            }else{
                                isAutoRec.postValue(false)
                            }
                            writeFa99("000215",true)
                        }
                        "15" -> {
                            if (result == State.ON) {
                                isPowerSavingMode.postValue(true)
                            }else{
                                isPowerSavingMode.postValue(false)
                            }
                            writeFa99("000252",true)
                        }
                        "52" -> {
                            val ssid = value.substring(6,6+len!!-2)
                            DPBInfo.name = ssid
                            writeFa99("00025A",true)
                        }
                        "5A" -> {
                            val pid = value.substring(6,6+len!!-2)
                            if (DPBInfo.pid == AppConst.EMPTY) {
                                DPBInfo.pid = pid
                            }
                            if(pid=="5071"){
                                DPBInfo.model= Model.DPB5071
                            }else{
                                DPBInfo.model= Model.DPB5070
                            }
                            onGetInfoDone()
                            getAvailableStorage()
                        }
                    }
                    Log.d(TAG, "e: "+result)
                } catch (e: Exception) {
                    onGetInfoDone()
                    Log.d(TAG, "e: "+e)
                }
            }else{
                onGetInfoDone()
                Log.d(TAG, "RESOLUTION: $value")
            }
        }
    }

    private fun writeFa99(data:String,next:Boolean) {
        CommandManager.executeWithRetry(Command.FA99,data) { value, status ->
            if (status == State.SUCCESS) {
                try {
                    if(next){
                        readFa99()
                    }
                } catch (e: Exception) {
                    Log.d(TAG, "e: "+e)
                }
            }else{
                Log.d(TAG, "RESOLUTION: $value")
            }
        }
    }

    private fun writeFa99(data:String) {
        CommandManager.executeWithRetry(Command.FA99,data) { value, status ->
            if (status == State.SUCCESS) {
                if(DPBInfo.isFullStorage){
                    openDPBWifi()
                    Handler(Looper.getMainLooper()).postDelayed({
                        isLoopRec.postValue(true)
                        isAutoRec.postValue(false)
                        isRecordMode.postValue(true)
                        recordingState.postValue(context.getString(R.string.recording))
                        isLoading.postValue(false)
                    },5000)
                }else{
                    if(!data.contains("000406")){
                        isLoading.postValue(false)
                    }
                }
            }else{
                Log.d(TAG, "RESOLUTION: $value")
            }
        }
    }

    private fun changeMode(data:String) {
        CommandManager.executeWithRetry(Command.FA99,data) { value, status ->
//            if (status == State.SUCCESS) {
//                if(!data.contains("000406")){
//                    isLoading.postValue(false)
//                }
//            }else{
//                Log.d(TAG, "RESOLUTION: $value")
//            }
        }
    }

    private fun getBatteryLevel() {
        if(DPBInfo.model==Model.DPB5071|| DPBInfo.model==Model.DPB5070){
            CommandManager.executeWithRetry(Command.BATTERY_STATUS) { value, status ->
                if (value.length >= 7) {
                    onBatteryStatus(value.substring(4..6))
                } else {
                    onBatteryStatus("100")
                    Log.w("BatteryStatus", "Unexpected value: $value")
                }
            }
        }else{
            CommandManager.execute(Command.BATTERY_STATUS) { value, status ->
                if (status == State.SUCCESS) {
                    Log.d(TAG, "BATTERY_STATUS: $value")
                    addLog(com.transcend.bcr.home.TAG.CMD, "[Battery]: $value")
                    onBatteryStatus(value)
                    doNextCommand()
                }
            }
        }
    }

    private fun getStealthMode() {
        CommandManager.execute(Command.STEALTH_MODE) { value, status ->
            if (status == State.SUCCESS) {
                Log.d(TAG, "STEALTH_MODE: $value")
                addLog(com.transcend.bcr.home.TAG.CMD, "[StealthMode]: $value")
                if (value == State.ON) {
                    isStealthMode.postValue(true)
                } else {
                    isStealthMode.postValue(false)
                }
            }
            doNextCommand()
        }
    }

    fun setStealthMode() {
        if(DPBInfo.model!=Model.DPB5071&& DPBInfo.model!=Model.DPB5070){
            val curStatus = isStealthMode.value
            val nextStatus = if (curStatus == true) State.OFF else State.ON
            isLoading.postValue(true)
            CommandManager.execute(Command.STEALTH_MODE, nextStatus) { _, status ->
                if (status != State.SUCCESS) {
                    isLoading.postValue(false)
                }
            }
        }else{
            isLoading.postValue(true)
            val curStatus = isStealthMode.value
            val nextStatus = if (curStatus == true) State.OFF else State.ON
            writeFa99("000306$nextStatus")
        }
    }

    private fun getMicrophoneValue() {
        CommandManager.execute(Command.MICROPHONE) { value, status ->
            if (status == State.SUCCESS) {
                Log.d(TAG, "MICROPHONE: $value")
                addLog(com.transcend.bcr.home.TAG.CMD, "[Microphone]: $value")
                if (value == State.ON) {
                    microphone.postValue(context.getString(R.string.on))
                } else {
                    microphone.postValue(context.getString(R.string.off))
                }
            }
            doNextCommand()
        }
    }

    fun setMicrophone() {
        val curStatus = microphone.value
        val nextStatus = if (curStatus == context.getString(R.string.on)) State.OFF else State.ON
        if(DPBInfo.model==Model.DPB5071|| DPBInfo.model==Model.DPB5070){
            if(curStatus == context.getString(R.string.on)){
                writeFa99("0003050")
            }else{
                writeFa99("0003051")
            }
        }else{
            isLoading.postValue(true)
            CommandManager.execute(Command.MICROPHONE, nextStatus) { _, status ->
                if (status != State.SUCCESS) {
                    isLoading.postValue(false)
                }
            }
        }

    }

    private fun getAutoRecord() {
        if (DPBInfo.config.supportAutoTrigger) {
            /** Auto record is always 0 on devices which support auto trigger  */
            isAutoRec.postValue(false)
            doNextCommand()
        } else {
            CommandManager.execute(Command.AUTO_RECORD) { value, status ->
                if (status == State.SUCCESS) {
                    Log.d(TAG, "AUTO_RECORD: $value")
                    addLog(com.transcend.bcr.home.TAG.CMD, "[AutoRecord]: $value")
                    if (value == State.ON) {
                        isAutoRec.postValue(true)
                        isAutoRecord = true
                    } else {
                        isAutoRec.postValue(false)
                        isAutoRecord = false
                    }
                }
                doNextCommand()
            }
        }
    }

    private fun getSSID() {
        if (DPBInfo.name == AppConst.EMPTY) {
            CommandManager.execute(Command.WIFI_SSID) { value, status ->
                if (status == State.SUCCESS && value.length >= 6) {
                    Log.d(TAG, "WIFI_SSID: $value")
                    addLog(com.transcend.bcr.home.TAG.CMD, "[SSID]: $value")
                    try {
                        val dpbSSID = value.substring(0, 12) //SSID length of DPB with BLE is 12
                        if (dpbSSID.substring(5, 6) == "_") {
                            ssid.postValue(dpbSSID)
                            DPBInfo.name = dpbSSID
                        }
                    } catch (e: Exception) {
                        if (value.substring(5, 6) == "_") {
                            ssid.postValue(value)
                            DPBInfo.name = value
                        }
                    }
                    doNextCommand()
                } else {
                    /** Currently, SSID of DPB is equal to device name */
                    CommandManager.execute(Command.DEVICE_NAME) { value, status ->
                        if (status == State.SUCCESS && value.length >= 6) {
                            Log.d(TAG, "DEVICE_NAME: $value")
                            addLog(com.transcend.bcr.home.TAG.CMD, "[DEVICE_NAME]: $value")
                            try {
                                val dpbSSID = value.substring(0, 12) //SSID length of DPB with BLE is 12
                                if (dpbSSID.substring(5, 6) == "_") {
                                    ssid.postValue(dpbSSID)
                                    DPBInfo.name = dpbSSID
                                }
                            } catch (e: Exception) {
                                if (value.substring(5, 6) == "_") {
                                    ssid.postValue(value)
                                    DPBInfo.name = value
                                }
                            }
                        }
                        doNextCommand()
                    }
                }
            }
        } else {
            ssid.postValue(DPBInfo.name)
            doNextCommand()
        }
    }

    private fun getPassword() {
        if(DPBInfo.model==Model.DPB5071|| DPBInfo.model==Model.DPB5070){
            CommandManager.executeWithRetry(Command.FA99,"000253") { _, _ ->
                readFa99()

            }
        }else{
            CommandManager.execute(Command.WIFI_PASSWORD) { value, _ ->
                Log.d(TAG, "WIFI_PASS: $value")
                DPBInfo.password = value
                updatePassword(DPBInfo)
            }
        }

    }

    private fun getModeChange() {
        Thread.sleep(100)
        if (!isAutoRecord) {
            CommandManager.execute(Command.MODE_CHANGE) { value, status ->
                if (status == State.SUCCESS) {
                    Log.d(TAG, "MODE_CHANGE: $value")
                    addLog(com.transcend.bcr.home.TAG.CMD, "[ModeChange]: $value")
                    if (value == State.MODE_CHANGE_RECORD) {
                        isRecordMode.postValue(true)
                    } else {
                        isRecordMode.postValue(false)
                    }
                }
                doNextCommand()
            }
        } else {
            doNextCommand()
        }
    }

    fun setModeChange() {
        if(DPBInfo.isFullStorage){
            return
        }
        if(DPBInfo.model!=Model.DPB5071&& DPBInfo.model!=Model.DPB5070){
            if (isAutoRec.value == true) return
            isLoading.postValue(true)
            CommandManager.execute(Command.MODE_CHANGE, Parameter.CHANGE_MODE) { _, status ->
                if (status == State.FAIL) {
                    isLoading.postValue(false)
                }
            }
        }else{
            if (isAutoRec.value == true) return
            isLoading.postValue(true)
            changeMode("0003111")
        }
    }

    private fun getAvailableStorage() {
        if (storage.value == context.getString(R.string.updating) && isLoopRec.value == false) {
            if((DPBInfo.model==Model.DPB5071|| DPBInfo.model==Model.DPB5070) && !DPB40GoSetting){
                CommandManager.executeWithRetry(Command.DEVICE_STORAGE) { value, status ->
                    if (status == State.SUCCESS) {
                        onStorageStatus(value)
                    }
                }
            }else{
                CommandManager.execute(Command.SDCARD_AVAILABLE) { value, status ->
                    if (status == State.SUCCESS) {
                        Log.d(TAG, "SDCARD_AVAILABLE: $value")
                        addLog(com.transcend.bcr.home.TAG.CMD, "[Storage]: $value")
                        onStorageStatus(value)
                        doNextCommand()
                    } else {
                        onCommandFail()
                    }
                }
            }
        } else {
            if(DPBInfo.model!=Model.DPB5071&& DPBInfo.model!=Model.DPB5070){
                doNextCommand()
            }
        }
    }

    private fun getFwVersion() {
        CommandManager.execute(Command.FIRMWARE_VERSION) { value, status ->
            if (status == State.SUCCESS) {
                Log.d(TAG, "FIRMWARE_VERSION: $value")
                addLog(com.transcend.bcr.home.TAG.CMD, "[FwVersion]: $value")
                if (value.contains(".")) {
                    DPBInfo.fwVersion = value
                    var cacheFwVer = AppPref.getCacheFwVersion(context, DPBInfo.model)
                    if (VersionUtils.hasLatestFirmware(cacheFwVer, DPBInfo.fwVersion)) {
                        AppPref.setCacheFwVersion(context, DPBInfo.model, DPBInfo.fwVersion)
                    }
                }
            }
            checkFwVersion = false
            onGetInfoDone()
        }
    }

    private fun getCgaPassword() {
        if(tmpDPBInfo.model==Model.DPB5034){
            CommandManager.execute(Command.CGA_PASSWORD) { value, status ->
                if (status == State.SUCCESS) {
                    DPBInfo.cgaPassword = value
                    Log.d(TAG, "CGA_PASSWORD: $value")
                }
                onGetInfoDone()
            }
        }else{
            doNextCommand()
        }

    }

    private fun getStorageStatus() {
        if(isSDcardError.value==false){
            CommandManager.execute(Command.STORAGE_STATUS) { value, status ->
                if (status == State.SUCCESS) {
                    if(value == State.ERROR){
                        isSDcardError.postValue(true)
                    }
                }
            }
        }
    }


    private fun getWiFiStatus() {
        /** Start to check Wifi status if user has opened DPB Wifi */
        if (CommandManager.hasOpenedDpbWiFi()) {
            CommandManager.execute(Command.WIFI) { value, status ->
                if (status == State.SUCCESS) {
                    Log.d(TAG, "Wifi: $value")
                    addLog(com.transcend.bcr.home.TAG.CMD, "[Wifi]: $value")
                    isDPBWifiConnecting = (value != State.WIFI_OFF)
                    checkWifiStatus()
                }
                doNextCommand()
            }
        } else {
            doNextCommand()
        }
    }

    private fun getBatteryInfo() {
        if (DPBInfo.config.checkBattery) {
            CommandManager.execute(Command.BATTERY_INFO) { value, status ->
                Log.d(TAG, "BATTERY_INFO $value")
                if (status == State.SUCCESS) {
                    val bundle = Bundle()
                    bundle.putString(Firebase.KEY_BATTERY_INFO, value)
                    Firebase.logEvent(context, Firebase.EVENT_BATTERY_INFO, bundle)
                }
                doNextCommand()
            }
        } else {
            doNextCommand()
        }
    }

    fun snapShot() {
        if(DPBInfo.isFullStorage){
            return
        }
        isLoading.postValue(true)
        if(tmpDPBInfo.productName==Model.DPB40){
            writeFa99("00030F1")
        }else{
            CommandManager.execute(Command.SNAPSHOT, Parameter.TAKE_PHOTO) { _, status ->
                if (status != State.SUCCESS) {
                    isLoading.postValue(false)
                }
            }
        }
    }

    fun isSupportModeChange():Boolean{
        return when (DPBInfo.productName) {
            Model.DPB40 -> {
                VersionUtils.numberOf(DPBInfo.fwVersion) >= VersionUtils.numberOf("1.0.1")
            }
            else -> false
        }
    }

    private fun doNextCommand() {
        if (cmdIndex < cmdList.size) {
            settingIndex.postValue(settingIndex.value?.plus(1))
            when (cmdList[cmdIndex++]) {
                Command.NOW_MODE             -> getNowMode()
                Command.DEVICE_MODEL         -> getDeviceModel()
                Command.PID                  -> getPid()
                Command.LOOP_RECORD          -> getLoopRec()
                Command.RESOLUTION           -> getResolutionValue()
                Command.BATTERY_STATUS       -> getBatteryLevel()
                Command.STEALTH_MODE         -> getStealthMode()
                Command.MICROPHONE           -> getMicrophoneValue()
                Command.AUTO_RECORD          -> getAutoRecord()
                Command.VIDEO_LENGTH         -> getVideoLengthValue()
                Command.WIFI_SSID            -> getSSID()
                Command.MODE_CHANGE          -> getModeChange()
                Command.SDCARD_AVAILABLE     -> getAvailableStorage()
                Command.FIRMWARE_VERSION     -> getFwVersion()
                Command.WIFI                 -> getWiFiStatus()
                Command.BATTERY_INFO         -> getBatteryInfo()
                Command.CGA_PASSWORD         -> getCgaPassword()
            }
        } else {
            if (checkFwVersion) {
                getFwVersion()
            } else {
                onGetInfoDone()
            }
        }
    }

    private fun onCommandFail() {
        if (retry < AppConst.MAX_RETRY_COMMAND_TIME) {
            retryCurCommand()
        } else {
            broadcastEvent(Event.BLUETOOTH_DISCONNECT)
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

    private fun onGetInfoDone() {
        isLoading.postValue(false)
        isGettingSetting.postValue(false)
        isGetInfoDone.postValue(true)
        cmdIndex = 0
        if(availableCheckSDCard()){
            getStorageStatus()
        }
    }

    private fun availableCheckSDCard() :Boolean{
        return if(DPBInfo.model==Model.DPB5033 && VersionUtils.numberOf(DPBInfo.fwVersion) >= VersionUtils.numberOf("1.9.1")){
            true
        } else if(DPBInfo.model==Model.DPB5060 && VersionUtils.numberOf(DPBInfo.fwVersion) >= VersionUtils.numberOf("1.6.1")){
            true
        } else
            false
    }

    private fun updatePassword(deviceInfo: DeviceInfo) {
        var deviceList = try {
            JSONObject(AppPref.getConnectedHistory(context))
        } catch (e: Exception) {
            JSONObject()
        }
        var newDeviceObj = JSONObject()
        newDeviceObj.put(AppConst.TAG_DPB_WIFI_SSID, deviceInfo.name)
        newDeviceObj.put(AppConst.TAG_DPB_WIFI_PASSWORD, deviceInfo.password)
        newDeviceObj.put(AppConst.TAG_DPB_MAC_ADDRESS, deviceInfo.macAddress)
        if (DPBInfo.pid != AppConst.EMPTY) {
            newDeviceObj.put(AppConst.TAG_DPB_PID, deviceInfo.pid)
        }
        newDeviceObj.put(AppConst.TAG_LAST_CONNECT_TIME, System.currentTimeMillis().toString())
        newDeviceObj.put(AppConst.TAG_EPO_UPGRADE_TIME, getEpoState())
        val key = "${deviceInfo.model}/${deviceInfo.name}"
        deviceList.put(key, newDeviceObj)
        if (deviceInfo.name != AppConst.EMPTY) {
            AppPref.setConnectedHistory(context, deviceList.toString())
        }
    }
    private fun getEpoState():Long {
        context.apply {
            val list = AppPref.getConnectedHistory(this)
            if(list!=AppConst.EMPTY){
                val deviceList = JSONObject(list!!)
                deviceList.keys().forEach { key ->
                    val deviceObj = deviceList.get(key) as JSONObject
                    if(deviceObj.getString(AppConst.TAG_DPB_WIFI_SSID).equals(DPBInfo.name)){
                        return try {
                            deviceObj.getString(AppConst.TAG_EPO_UPGRADE_TIME).toLong()
                        } catch (e: java.lang.Exception) {
                            AppConst.FIRST_EPO
                        }
                    }
                }
            }
        }
        return AppConst.FIRST_EPO
    }

    fun isFwUpgradePostponed(): Boolean {
        return AppPref.getDelayUpgradeFw(context) > System.currentTimeMillis()
    }
    fun isEpoUpgradePostponed(time:Long): Boolean {
        return time > System.currentTimeMillis()
    }
    fun isNewFirmwareAvailable(model: String, curDpFwVer: String): Boolean {
        val downloadFwVer = model.let { AppPref.getCacheFwVersion(context, it) }
        Log.d(TAG, "model $model downloadFwVer $downloadFwVer curDpFwVer $curDpFwVer")
        return VersionUtils.hasLatestFirmware(curDpFwVer, downloadFwVer!!)
    }

    fun isFwFileDownloaded(model: String): Boolean {
        var fileName = AppPref.getCloudFwBinName(context, model)
        val dir = File(context.cacheDir.toURI())
        if (dir.exists() && dir.listFiles() != null) {
            for (f in dir.listFiles()) {
                if (f.name.contains(PathUtils.getTitle(fileName))) {
                    return true
                }
            }
        }
        return false
    }

    fun isDpbWifiConnected(): Boolean {
        var ssid = NetworkUtils.getWifiSSID(context)
        return isDPBWifiConnected?.value == true && ssid == DPBInfo.name
    }

    fun disconnect() {
        CommandManager.disconnectBle()
    }

    private fun broadcastEvent(event: String, value: String = "") {
        var broadcast = LocalBroadcastManager.getInstance(context)
        val intent = Intent(AppConst.DPB_EVENT)
        intent.putExtra(AppConst.EVENT, event)
        intent.putExtra(AppConst.VALUE, value)
        broadcast.sendBroadcast(intent)
    }

    fun isValidBatteryLevel(): Boolean {
        return if (battery.value != 0) {
            battery.value!! >= AppConst.VALID_BATTER_LEVEL || isCharging.value == true
        } else {
            false
        }
    }

    fun setWifi(password:String){
        AppPref.setFirstConnect(context, false,DPBInfo.macAddress)
        if(DPBInfo.model==Model.DPB5071|| DPBInfo.model==Model.DPB5070){
            if(password.length>=16){
                CommandManager.executeWithRetry(Command.FA99, "00"+Integer.toHexString(password.length)+"53"+password) { _, status ->
                    if (status == State.SUCCESS) {
                        checkWifiStatus()
                        updateDeviceList(DPBInfo.name, DPBInfo.name, password)
                    }
                    isLoading.postValue(false)
                }
            }else{
                CommandManager.executeWithRetry(Command.FA99, "000"+Integer.toHexString(password.length)+"53"+password) { _, status ->
                    if (status == State.SUCCESS) {
                        checkWifiStatus()
                        updateDeviceList(DPBInfo.name, DPBInfo.name, password)
                    }
                    isLoading.postValue(false)
                }
            }
        }else{
            CommandManager.execute(Command.WIFI_PASSWORD, password) { _, status ->
                if (status == State.SUCCESS) {
                    checkWifiStatus()
                    updateDeviceList(DPBInfo.name, DPBInfo.name, password)
                }
                isLoading.postValue(false)
            }
        }
    }
    private fun updateDeviceList(originSSID: String, newSSID: String, newPassword: String) {
        DPBInfo.name = newSSID
        DPBInfo.password = newPassword

        context.apply {
            var deviceList = try {
                JSONObject(AppPref.getConnectedHistory(this))
            } catch (e: Exception) {
                JSONObject()
            }
            var originKey = "${DPBInfo.model}/$originSSID"
            deviceList.remove(originKey)
            var newDeviceObj = JSONObject()
            newDeviceObj.put(AppConst.TAG_DPB_WIFI_SSID, DPBInfo.name)
            newDeviceObj.put(AppConst.TAG_DPB_WIFI_PASSWORD, DPBInfo.password)
            newDeviceObj.put(AppConst.TAG_DPB_MAC_ADDRESS, DPBInfo.macAddress)
            if (DPBInfo.pid != AppConst.EMPTY) {
                newDeviceObj.put(AppConst.TAG_DPB_PID, DPBInfo.pid)
            }
            newDeviceObj.put(AppConst.TAG_LAST_CONNECT_TIME, System.currentTimeMillis().toString())
            newDeviceObj.put(AppConst.TAG_EPO_UPGRADE_TIME, getEpoState())

            val key = "${DPBInfo.model}/${DPBInfo.name}"
            deviceList.put(key, newDeviceObj)
            AppPref.setConnectedHistory(this, deviceList.toString())
        }
    }
}