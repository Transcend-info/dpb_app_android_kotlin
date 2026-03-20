package com.transcend.bcr.settings

import android.app.Application
import android.content.Context
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDeviceConnection
import android.hardware.usb.UsbEndpoint
import android.hardware.usb.UsbInterface
import android.net.wifi.WifiManager
import android.util.Log
import android.widget.Toast
import androidx.databinding.ObservableField
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.transcend.bcr.CommandManager
import com.transcend.bcr.DeviceInfo
import com.transcend.bcr.R
import com.transcend.bcr.command.*
import com.transcend.bcr.constant.*
import com.transcend.bcr.data.DateTime
import com.transcend.bcr.home.DPBInfo
import com.transcend.bcr.home.tmpDPBInfo
import com.transcend.bcr.preference.AppPref
import com.transcend.bcr.utils.*
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.Charset
import java.security.MessageDigest
import java.security.NoSuchAlgorithmException
import java.text.SimpleDateFormat
import java.util.*
import kotlin.collections.ArrayList
import kotlin.collections.HashMap

class SettingsViewModel(application: Application) : AndroidViewModel(application) {

    private var TAG = "Settings"
    private val context = application
    private val indexBufferLength60s = "1"
    private val index1440P = "0"
    private val index1080P60FPS = "1"
    private val index480P = "4"
    /**Map of settings id <-> current index**/
    private var settingsValue = HashMap<String, ObservableField<String>>()
    private var cmdIndex = 0
    var dateFormat = "0"
    var timeFormat = "0"
    private var retry = 0

    var settingItems = ArrayList<SettingItem>()
    var isLoading = MutableLiveData<Boolean>().apply { value = true }
    var isGettingSetting = MutableLiveData<Boolean>().apply { value = true }
    var settingIndex = MutableLiveData<Int>().apply { value = 0 }
    var isGetInfoDone = MutableLiveData<Boolean>().apply { value = false }
    var isSyncTimeDone = MutableLiveData<Boolean>().apply { value = false }
    var refreshUI = MutableLiveData<Boolean>().apply { value = false }

    fun initSettingItems() {
        isLoading.postValue(false)
        settingItems = if(DPBInfo.model==Model.DPB5071|| DPBInfo.model==Model.DPB5070){
            DPBInfo.initSetting()
        }else{
            DPBInfo.settings
        }
        getAllOptionsString()
    }

    fun getSettings() {
        isGettingSetting.postValue(true)
        retry = 0
        if(DPBInfo.name.contains("DPB10")){
            val isFindDevice = UsbUtils.isOtgDeviceExist(context)
            if(isFindDevice){
                UsbUtils.needMSDC = true
//                DPBInfo = DeviceInfo("DPB5013")
//                DPBInfo.name = "DPB10C"
//                DPBInfo.initSetting()
                ScsiCommand.init()
                initSettingItems()
                getSettingsStatus()
            }
        }else{
            if(DPBInfo.model==Model.DPB5071|| DPBInfo.model==Model.DPB5070){
                writeFa99()
            }else{
                doNextCommand()
            }
        }
    }

    fun setSetting(command: String, par: String, displayStr: String) {
        isLoading.postValue(true)
        CommandManager.execute(command, par) { _, status ->
            if (status == State.SUCCESS) {
                getSettingsValue()[command]?.set(displayStr)
                checkRelatedSettings(command, par)
            } else {
                // todo: fail message
            }
            isLoading.postValue(false)
        }
        analyzeSettings(command, par)
    }

    fun setResolutionBleSetting(command: String, par: String, displayStr: String,next:Boolean) {
        isLoading.postValue(true)
        CommandManager.execute2(Command.FA99,par) { value, status ->
            if (status == State.SUCCESS) {
                when (command) {
                    Command.RESOLUTION -> {
                        checkRelatedSettings(command, displayStr.substring(6,7))
                        getSettingsValue()[command]?.set(displayStr.substring(6,7))
                    }
                    else -> {
                        getSettingsValue()[command]?.set(displayStr.substring(6,7))
                    }
                }
                if(!next){
                    writeFa99ForRelative("000203",true)
                }
            }else{
                Log.d(TAG, "RESOLUTION: $value")
            }
        }
    }

    fun setNewBleSetting(command: String, par: String, displayStr: String) {
        isLoading.postValue(true)
        CommandManager.execute2(Command.FA99,par) { value, status ->
            if (status == State.SUCCESS) {
                when (command) {
                    Command.VIDEO_LABEL -> {
                        val len = DataUtils.hexToString(displayStr.substring(2..3))
                        getSettingsValue()[command]?.set(displayStr.substring(6,6+len!!-2))
                        isLoading.postValue(false)
                    }
                    Command.DATE_TIME -> {
                        isLoading.postValue(false)
                        isSyncTimeDone.postValue(true)
                    }
                    Command.RESOLUTION -> {
                        checkRelatedSettings(command, displayStr.substring(6,7))
                        getSettingsValue()[command]?.set(displayStr.substring(6,7))
                    }
                    else -> {
                        getSettingsValue()[command]?.set(displayStr.substring(6,7))
                    }
                }
                isLoading.postValue(false)
            }else{
                Log.d(TAG, "RESOLUTION: $value")
            }
        }
    }

    fun setUSBSetting(command: String, par: Int) {
        isLoading.postValue(true)
        val command2 =  UsbModelCommand.getCommand(command)
        usbCommandSet(command2.getCmd,par)
        getSettingsValue()[command]?.set(par.toString())
        checkRelatedSettings(command,par.toString())
        isLoading.postValue(false)
    }

    fun setUSBSetting(command: String, per: ByteArray,status: Int) {
        isLoading.postValue(true)
        val command2 = UsbModelCommand.getCommand(command)
        usbCommandSet(command2.getCmd, per)
        getSettingsValue()[command]?.set(status.toString()) // 或用 Int / TimeLapse 物件
        isLoading.postValue(false)
    }

    fun setUSBSetting(command: String, par: String) {
        isLoading.postValue(true)
        val command2 =  UsbModelCommand.getCommand(command)
        usbCommandSet(command2.getCmd, par.toByteArray())
        getSettingsValue()[command]?.set(par)
        isLoading.postValue(false)
    }

    private fun usbCommandSet(command: Byte, status:Int) {
        val interfaceObj = UsbUtils.usbInterface
        if (interfaceObj == null) {
             Log.e("ScsiCommand", "usbCommandSet: Interface is null, command aborted.")
            return
        }
        UsbUtils.usbDeviceConnection = UsbUtils.usbManager?.openDevice(UsbUtils.usbDevice)
        if (UsbUtils.usbDeviceConnection != null) {  //此處可能因為USB斷線產生null
//            UsbUtils.usbDeviceConnection?.claimInterface(UsbUtils.usbInterface, FORCE_CLAIM)
            UsbUtils.usbDeviceConnection?.claimInterface(interfaceObj, FORCE_CLAIM)
            val byteBuffer = ByteBuffer.allocate(16)
            /* ID */
            byteBuffer.put(0xC5.toByte())
            byteBuffer.put(0x07.toByte())
            byteBuffer.put(0x00.toByte())
            byteBuffer.put(0x00.toByte())
            byteBuffer.put(0x00.toByte())
            byteBuffer.put(0x00.toByte())
            byteBuffer.put(0x00.toByte())
            byteBuffer.put(0x00.toByte())
            byteBuffer.put(0x00.toByte())
            byteBuffer.put(0x04.toByte())
            byteBuffer.put(0x02.toByte())
            byteBuffer.put(0x03.toByte())
            byteBuffer.put(command)
            byteBuffer.put(0x00.toByte())
            byteBuffer.put(0x00.toByte())
            byteBuffer.put(0x00.toByte())
            val ret = usbSendSetCommand(byteBuffer, status)
//            if(!ret){
//                throw IdTableException()
//            }
        }
    }

    private fun usbCommandSet(command: Byte, status:ByteArray) {
        val interfaceObj = UsbUtils.usbInterface
        if (interfaceObj == null) {
             Log.e("ScsiCommand", "scsiDPBCommandFirst: Interface is null, command aborted.")
            return
        }
        UsbUtils.usbDeviceConnection = UsbUtils.usbManager?.openDevice(UsbUtils.usbDevice)
        if (UsbUtils.usbDeviceConnection != null) {  //此處可能因為USB斷線產生null
//            UsbUtils.usbDeviceConnection?.claimInterface(UsbUtils.usbInterface, FORCE_CLAIM)
            UsbUtils.usbDeviceConnection?.claimInterface(interfaceObj, FORCE_CLAIM)
            val byteBuffer = ByteBuffer.allocate(16)
            /* ID */
            byteBuffer.put(0xC5.toByte())
            byteBuffer.put(0x07.toByte())
            byteBuffer.put(0x00.toByte())
            byteBuffer.put(0x00.toByte())
            byteBuffer.put(0x00.toByte())
            byteBuffer.put(0x00.toByte())
            byteBuffer.put(0x00.toByte())
            byteBuffer.put(0x00.toByte())
            byteBuffer.put(0x00.toByte())
            byteBuffer.put(status.size.toByte())
            byteBuffer.put(0x02.toByte())
            byteBuffer.put(0x03.toByte())
            byteBuffer.put(command)
            byteBuffer.put(0x00.toByte())
            byteBuffer.put(0x00.toByte())
            byteBuffer.put(0x00.toByte())
            val ret = usbSendSetCommand(byteBuffer, status)
//            if(!ret){
//                throw IdTableException()
//            }
        }
    }

    private fun usbSendSetCommand(bufCommand: ByteBuffer, status: Int): Boolean{

        val cbw = ByteBuffer.allocate(CBW_SIZE)
        cbw.order(ByteOrder.LITTLE_ENDIAN)
        cbw.putInt(CBW_SIGNATURE)
        cbw.putInt(10)
        cbw.putInt(4)
        cbw.put(SCSI_IOCTL_DATA_OUT.toByte())
        cbw.put(0.toByte())
        cbw.put(bufCommand.capacity().toByte())
        cbw.put(bufCommand.array())
        val ret = UsbUtils.usbDeviceConnection!!.bulkTransfer(
            UsbUtils.usbEndpointOut,
            cbw.array(),
            cbw.capacity(),
            3000
        )
        subSendData(status)

        return ret >= 0
    }
    private fun subSendData(status: Int){
        val byteBuffer = ByteBuffer.allocate(4)
        byteBuffer.put(status.toByte())
        byteBuffer.put(0x00.toByte())
        byteBuffer.put(0x00.toByte())
        byteBuffer.put(0x00.toByte())
        val ret2 = UsbUtils.usbDeviceConnection!!.bulkTransfer(
            UsbUtils.usbEndpointOut,
            byteBuffer.array(),
            byteBuffer.capacity(),
            3000
        )
        cmd_82h_csw_result  = UsbUtils.usbDeviceConnection!!.bulkTransfer(UsbUtils.usbEndpointIn, cmd_82h_csw.array(), cmd_82h_csw.capacity(), 3000)
    }

    private fun usbSendSetCommand(bufCommand: ByteBuffer, status: ByteArray): Boolean{

        val cbw = ByteBuffer.allocate(CBW_SIZE)
        cbw.order(ByteOrder.LITTLE_ENDIAN)
        cbw.putInt(CBW_SIGNATURE)
        cbw.putInt(10)
        cbw.putInt(status.size)
        cbw.put(SCSI_IOCTL_DATA_OUT.toByte())
        cbw.put(0.toByte())
        cbw.put(bufCommand.capacity().toByte())
        cbw.put(bufCommand.array())
        val ret = UsbUtils.usbDeviceConnection!!.bulkTransfer(
            UsbUtils.usbEndpointOut,
            cbw.array(),
            cbw.capacity(),
            3000
        )
        subSendData(status)

        return ret >= 0
    }
    private fun subSendData(status: ByteArray){
        val byteBuffer = ByteBuffer.allocate(status.size)
        for (i in status.indices) {
            byteBuffer.put(status[i])
        }
        val ret2 = UsbUtils.usbDeviceConnection!!.bulkTransfer(
            UsbUtils.usbEndpointOut,
            byteBuffer.array(),
            byteBuffer.capacity(),
            3000
        )
        cmd_82h_csw_result  = UsbUtils.usbDeviceConnection!!.bulkTransfer(UsbUtils.usbEndpointIn, cmd_82h_csw.array(), cmd_82h_csw.capacity(), 3000)
    }

    private fun checkRelatedSettings(command: String, par: String) {
        val eisIndex = getSettingsValue()[Command.EIS]?.get()?.toInt() ?: 0
        val resolutionIndex = getSettingsValue()[Command.RESOLUTION]?.get()?.toInt() ?: 0

        when {
            isBle507x() -> handleBle507x(par)
            DPBInfo.model == Model.DPB10D -> handleDPB10D(command, par, eisIndex, resolutionIndex)
            else -> handleDefaultDevice(command, par)
        }
    }
    private fun handleDPB10D(command: String, par: String, eisIndex: Int, resolutionIndex: Int) {
        when (command) {
            Command.RESOLUTION -> handleDPB10DResolution(par, eisIndex)
            Command.EIS -> if (par == "1" && (resolutionIndex == 1 || resolutionIndex == 3)) {
                setUSBSetting(Command.BUFFER_LENGTH, 0)
            }
            Command.TIME_LAPSE -> if (par != "0") {
                val shakeIndex = getSettingsValue()[Command.SHAKE_START]?.get()?.toInt() ?: 0
                if (shakeIndex == 1) setUSBSetting(Command.SHAKE_START, 0)
            }
            Command.SHAKE_START -> if (par == "1") {
                val timeLapseIndex = getSettingsValue()[Command.TIME_LAPSE]?.get()?.toInt() ?: 0
                if (timeLapseIndex != 0) setUSBSetting(Command.TIME_LAPSE, 0)
            }
        }
    }
    private fun handleBle507x(par: String) {
        if (!DPBInfo.config.hasBufferLengthLimitation) return
        if (par == index1440P || par == indexBufferLength60s) {
            val bufferLengthIndex = getSettingsValue()[Command.BUFFER_LENGTH]?.get()?.toInt() ?: 1
            if (bufferLengthIndex > 1) {
                setNewBleSetting(Command.BUFFER_LENGTH, "0003041", "0003041")
            }
        }
    }
    private fun handleDefaultDevice(command: String, par: String) {
        when (command) {
            Command.RESOLUTION -> handleDefaultResolution(par)
            Command.AUTO_RECORD -> refreshUI.postValue(true)
            Command.EIS -> handleDefaultEIS(par)
        }
    }

    private fun handleDefaultResolution(par: String) {
        var delayTime = 0L

        if (DPBInfo.config.hasBufferLengthLimitation && (par == index1440P || par == index480P)) {
            val bufferLengthIndex = getSettingsValue()[Command.BUFFER_LENGTH]?.get()?.toInt() ?: 1
            if (bufferLengthIndex > 1) {
                delayTime = 500L
                setSetting(Command.BUFFER_LENGTH, indexBufferLength60s, indexBufferLength60s)
            }
        }

        if (DPBInfo.config.hasEisLimitation && par != index1080P60FPS) {
            val status = getSettingsValue()[Command.EIS]?.get() ?: Parameter.ENABLE
            if (status == Parameter.ENABLE) {
                viewModelScope.launch(IO) {
                    delay(delayTime)
                    setSetting(Command.EIS, Parameter.DISABLE, Parameter.DISABLE)
                }
            }
        }
    }

    private fun handleDefaultEIS(par: String) {
        if (par == Parameter.ENABLE && DPBInfo.config.hasEisLimitation) {
            setSetting(Command.RESOLUTION, index1080P60FPS, index1080P60FPS)
        }
    }

    private fun isBle507x() = DPBInfo.model == Model.DPB5071 || DPBInfo.model == Model.DPB5070

    private fun handleDPB10DResolution(par: String, eisIndex: Int) {
        when {
            eisIndex == 0 && par == "0" -> setUSBSetting(Command.BUFFER_LENGTH, 0)
            (par == "1" || par == "3") && eisIndex != 0 -> setUSBSetting(Command.BUFFER_LENGTH, 0)
            (par == "0" || par == "2") && eisIndex == 1 -> {
                setUSBSetting(Command.EIS, 0)
                Toast.makeText(context, R.string.eis_not_supported, Toast.LENGTH_LONG).show()
            }
        }
    }


    fun setWifi(ssid: String, password: String) {
        var originSSID  = getSettingsValue()[Command.WIFI_SSID]?.get()?: AppConst.EMPTY
        var originPassword  = getSettingsValue()[Command.WIFI_PASSWORD]?.get()?: AppConst.EMPTY
        isLoading.postValue(true)
        if (ssid != originSSID && !DPBInfo.hasBluetooth) {
            CommandManager.execute(Command.WIFI_SSID, ssid) { _, status ->
                if (status == State.SUCCESS) {
                    getSettingsValue()[Command.WIFI_SSID]?.set(ssid)
                    if (password != originPassword) {
                        CommandManager.execute(Command.WIFI_PASSWORD, password) { _, status ->
                            if (status == State.SUCCESS) {
                                getSettingsValue()[Command.WIFI_PASSWORD]?.set(password)
                                updateDeviceList(originSSID, ssid, password)
                            }
                            isLoading.postValue(false)
                        }
                        recordSetting(Command.WIFI_PASSWORD)
                    } else {
                        updateDeviceList(originSSID, ssid, password)
                        isLoading.postValue(false)
                    }
                } else {
                    isLoading.postValue(false)
                }
            }
            recordSetting(Command.WIFI_SSID)
        } else if (password != originPassword) {
            if(DPBInfo.model==Model.DPB5071|| DPBInfo.model==Model.DPB5070){
                if(password.length>=16){
                    CommandManager.execute2(Command.FA99, "00"+Integer.toHexString(password.length)+"53"+password) { _, status ->
                        if (status == State.SUCCESS) {
                            getSettingsValue()[Command.WIFI_PASSWORD]?.set(password)
                            updateDeviceList(originSSID, ssid, password)
                        }
                        isLoading.postValue(false)
                    }
                }else{
                    CommandManager.execute2(Command.FA99, "000"+Integer.toHexString(password.length)+"53"+password) { _, status ->
                        if (status == State.SUCCESS) {
                            getSettingsValue()[Command.WIFI_PASSWORD]?.set(password)
                            updateDeviceList(originSSID, ssid, password)
                        }
                        isLoading.postValue(false)
                    }
                }

            }else{
                CommandManager.execute(Command.WIFI_PASSWORD, password) { _, status ->
                    if (status == State.SUCCESS) {
                        getSettingsValue()[Command.WIFI_PASSWORD]?.set(password)
                        updateDeviceList(originSSID, ssid, password)
                    }
                    isLoading.postValue(false)
                }
            }
            recordSetting(Command.WIFI_PASSWORD)
        } else {
            isLoading.postValue(false)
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

    private fun updateFwVersion() {
        context.apply {
            var deviceList = try {
                JSONObject(AppPref.getConnectedHistory(this))
            } catch (e: Exception) {
                JSONObject()
            }
            var newDeviceObj = JSONObject()
            newDeviceObj.put(AppConst.TAG_DPB_WIFI_SSID, DPBInfo.name)
            newDeviceObj.put(AppConst.TAG_DPB_WIFI_PASSWORD, DPBInfo.password)
            newDeviceObj.put(AppConst.TAG_DPB_MAC_ADDRESS, DPBInfo.macAddress)
            newDeviceObj.put(AppConst.TAG_DPB_FW_VER, DPBInfo.fwVersion)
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

    fun setDateTimeFormat(dateFormat: String, timeFormat: String) {
        var originDateTimeFormat = getSettingsValue()[Command.DATE_FORMAT]?.get()
        var originDateTime = getDisplayDateTime(originDateTimeFormat?.toInt()?: 0)
        isLoading.postValue(true)
        if (dateFormat != originDateTime.date.toString()) {
            if(DPBInfo.model==Model.DPB5071|| DPBInfo.model==Model.DPB5070){
                CommandManager.execute2(Command.FA99, "00030A$dateFormat") { _, status ->
                    if (status == State.SUCCESS) {
                        if (timeFormat != originDateTime.time.toString()) {
                            CommandManager.execute2(Command.FA99, "00030B$timeFormat") { _, status ->
                                var displayIndex = if (status == State.SUCCESS) {
                                    getDateTimeDisplayIndex(dateFormat, timeFormat)
                                } else {
                                    getDateTimeDisplayIndex(dateFormat, originDateTime.time.toString())
                                }
                                getSettingsValue()[Command.DATE_FORMAT]?.set(displayIndex.toString())
                                isLoading.postValue(false)
                            }
                        } else {
                            var displayIndex = getDateTimeDisplayIndex(dateFormat, timeFormat)
                            getSettingsValue()[Command.DATE_FORMAT]?.set(displayIndex.toString())
                            isLoading.postValue(false)
                        }
                    } else {
                        isLoading.postValue(false)
                    }
                }
            }else{
                CommandManager.execute(Command.DATE_FORMAT, dateFormat) { _, status ->
                    if (status == State.SUCCESS) {
                        if (timeFormat != originDateTime.time.toString()) {
                            CommandManager.execute(Command.TIME_FORMAT, timeFormat) { _, status ->
                                var displayIndex = if (status == State.SUCCESS) {
                                    getDateTimeDisplayIndex(dateFormat, timeFormat)
                                } else {
                                    getDateTimeDisplayIndex(dateFormat, originDateTime.time.toString())
                                }
                                getSettingsValue()[Command.DATE_FORMAT]?.set(displayIndex.toString())
                                isLoading.postValue(false)
                            }
                        } else {
                            var displayIndex = getDateTimeDisplayIndex(dateFormat, timeFormat)
                            getSettingsValue()[Command.DATE_FORMAT]?.set(displayIndex.toString())
                            isLoading.postValue(false)
                        }
                    } else {
                        isLoading.postValue(false)
                    }
                }
            }
        } else if (timeFormat != originDateTime.time.toString()) {
            if(DPBInfo.model==Model.DPB5071|| DPBInfo.model==Model.DPB5070){
                CommandManager.execute2(Command.FA99, "00030B$timeFormat") { _, status ->
                    if (status == State.SUCCESS) {
                        var displayIndex = getDateTimeDisplayIndex(dateFormat, timeFormat)
                        getSettingsValue()[Command.DATE_FORMAT]?.set(displayIndex.toString())
                    }
                    isLoading.postValue(false)
                }
            }else{
                CommandManager.execute(Command.TIME_FORMAT, timeFormat) { _, status ->
                    if (status == State.SUCCESS) {
                        var displayIndex = getDateTimeDisplayIndex(dateFormat, timeFormat)
                        getSettingsValue()[Command.DATE_FORMAT]?.set(displayIndex.toString())
                    }
                    isLoading.postValue(false)
                }
            }

        } else {
            isLoading.postValue(false)
        }
    }

    /**Some settings item support multi-languages
     * Get option strings by resource ids
     * **/
    private fun getAllOptionsString() {
        settingItems.forEach { item ->
            if (item.id != null && SettingsUtils.isMultiLanguageOptions(item.id)) {
                var updateOptions = ArrayList<String>()
                try {
                    if (item.id == Command.DATE_FORMAT) {
                        item.options.forEach { option ->
                            val resourceId = context.resources.getIdentifier(option.substring(0, 5), "string", context.packageName)
                            if (option.contains("24HR")) {
                                updateOptions.add(context.resources.getString(resourceId)+" 24HR")
                            } else {
                                updateOptions.add(context.resources.getString(resourceId)+" AM/PM")
                            }
                        }
                        item.options = updateOptions
                    } else if (item.id == Command.BUFFER_LENGTH) {
                        item.options.forEach { option ->
                            val resourceId = context.resources.getIdentifier("second", "string", context.packageName)
                            updateOptions.add(context.resources.getString(resourceId, option.toInt()))
                        }
                        item.options = updateOptions
                    } else {
                        item.options.forEach { resource ->
                            val resourceId = context.resources.getIdentifier(resource, "string", context.packageName)
                            updateOptions.add(context.resources.getString(resourceId))
                        }
                        item.options = updateOptions
                    }
                } catch (e: Exception) {}
            }
        }
    }

    fun getSettingsValue(): HashMap<String, ObservableField<String>> {
        return settingsValue
    }

    private fun onCommandFail() {
        if (retry < AppConst.MAX_RETRY_COMMAND_TIME) {
            retryCurCommand()
        } else {
            doNextCommand()
            //broadcastEvent(Event.BLUETOOTH_DISCONNECT)
        }
    }

    private fun retryCurCommand() {
        viewModelScope.launch(IO) {
            delay(Time.DELAY_RETRY_COMMAND)
            retry++
            if (cmdIndex <= settingItems.size && cmdIndex > 0) {
                cmdIndex--
                doNextCommand()
            }
        }
    }

    private fun doNextCommand() {
        if (cmdIndex < settingItems.size) {
            settingIndex.postValue(settingIndex.value?.plus(1))
            when (settingItems[cmdIndex++].id) {
                Command.RESOLUTION            -> getResolution()
                Command.VIDEO_LENGTH          -> getVideoLength()
                Command.MICROPHONE            -> getMicrophone()
                Command.LOOP_RECORD           -> getLoopRec()
                Command.LIGHT_FREQUENCY       -> getLightFrequency()
                Command.AUTO_RECORD           -> getAutoRecord()
                Command.AUTO_TRIGGER          -> getAutoTrigger()
                Command.BUFFER_LENGTH         -> getBufferLength()
                Command.VIDEO_STAMP           -> getVideoStamp()
                Command.VIDEO_LABEL           -> getVideoLabel()
                Command.DATE_FORMAT           -> getDateFormat()
                Command.TIME_FORMAT           -> getTimeFormat()
                Command.WATERMARK             -> getWatermark()
                Command.EIS                   -> getEis()
                Command.STEALTH_MODE          -> getStealthMode()
                Command.AUTO_IR               -> getInfraredLed()
                Command.WIFI_BAND             -> getWiFiBand()
                Command.WIFI_SSID             -> getWiFiSSID()
                Command.WIFI_PASSWORD         -> getWiFiPassword()
                Command.FIRMWARE_VERSION      -> getFwVersion()
                Command.TIME_LAPSE            -> getTimeLapse()
                Command.SHAKE_START           -> getShakeStare()
                else                          -> doNextCommand()
            }
        } else {
            var dateTimeIndex = getDateTimeDisplayIndex(dateFormat, timeFormat)
            settingsValue[Command.DATE_FORMAT] = ObservableField(dateTimeIndex.toString())
            onGetInfoDone()
        }
    }

    private fun onGetInfoDone() {
        isLoading.postValue(false)
        isGettingSetting.postValue(false)
        isGetInfoDone.postValue(true)
    }

    private fun getResolution() {
        CommandManager.execute(Command.RESOLUTION) { response, status ->
            if (status == State.SUCCESS) {
                try {
                    Log.d(TAG, "RESOLUTION: "+response)
                    val value = parseResponse(response)
                    settingsValue[Command.RESOLUTION] = ObservableField(value)
                    recordSetting(Command.RESOLUTION, value)
                } catch (e: Exception) {
                    Log.d(TAG, "e: "+e)
                }
                doNextCommand()
            } else {
                onCommandFail()
            }
        }
    }
    private fun writeFa99ForRelative(data:String,next:Boolean) {
        CommandManager.execute2(Command.FA99,data) { value, status ->
            if (status == State.SUCCESS) {
                try {
                    if(next){
                        readFa99Relative()
                    }
                } catch (e: Exception) {
                    Log.d(TAG, "e: "+e)
                }
            }else{
                Log.d(TAG, "RESOLUTION: $value")
            }
        }
    }
    private fun readFa99Relative(){
        CommandManager.execute2(Command.FA99) { value, status ->
            if (status == State.SUCCESS) {
                try {
                    val len = DataUtils.hexToString(value.substring(2..3))
                    val index = value.substring(4..5)
                    val result = value.substring(6,7)
                    when (index) {
                        "03" -> {
                            val options = DPBInfo.config.getSettingOptions(Command.VIDEO_LENGTH)
                            val lengthIndex = if (result.toInt() >= options.size) "0" else result
                            settingsValue[Command.VIDEO_LENGTH] = ObservableField(lengthIndex)
                            writeFa99("00020D",true)
                        }
                        "0D" -> {
                            val options = DPBInfo.config.getSettingOptions(Command.AUTO_TRIGGER)
                            val autoTriggerIndex = if (result.toInt() >= options.size) "0" else result
                            settingsValue[Command.AUTO_TRIGGER] = ObservableField(autoTriggerIndex)
                            isLoading.postValue(false)
                        }
                        else ->{
                        onGetInfoDone()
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
    private fun writeFa99(data:String,next:Boolean) {
        CommandManager.execute2(Command.FA99,data) { value, status ->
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

    private fun readFa99(){
        CommandManager.execute2(Command.FA99) { value, status ->
            if (status == State.SUCCESS) {
                try {
                    val len = DataUtils.hexToString(value.substring(2..3))
                    val index = value.substring(4..5)
                    val result = value.substring(6,7)
                    when (index) {
                        "01" -> {
                            val options = DPBInfo.config.getSettingOptions(Command.RESOLUTION)
                            val resolutionIndex = if (result.toInt() >= options.size) "0" else result
                            settingsValue[Command.RESOLUTION] = ObservableField(resolutionIndex)
                            writeFa99("000203",true)
                        }
                        "03" -> {
                            val options = DPBInfo.config.getSettingOptions(Command.VIDEO_LENGTH)
                            val lengthIndex = if (result.toInt() >= options.size) "0" else result
                            settingsValue[Command.VIDEO_LENGTH] = ObservableField(lengthIndex)
                            writeFa99("000205",true)
                        }
                        "05" -> {
                            val options = DPBInfo.config.getSettingOptions(Command.MICROPHONE)
                            val micIndex = if (result.toInt() >= options.size) "0" else result
                            settingsValue[Command.MICROPHONE] = ObservableField(micIndex)
                            writeFa99("000202",true)
                        }
                        "02" -> {
                            val options = DPBInfo.config.getSettingOptions(Command.LOOP_RECORD)
                            val loopIndex = if (result.toInt() >= options.size) "0" else result
                            settingsValue[Command.LOOP_RECORD] = ObservableField(loopIndex)
                            writeFa99("000209",true)
                        }
                        "09" -> {
                            val options = DPBInfo.config.getSettingOptions(Command.LIGHT_FREQUENCY)
                            val lightIndex = if (result.toInt() >= options.size) "0" else result
                            settingsValue[Command.LIGHT_FREQUENCY] = ObservableField(lightIndex)
                            writeFa99("00020D",true)
                        }
                        "0D" -> {
                            val options = DPBInfo.config.getSettingOptions(Command.AUTO_TRIGGER)
                            val autoTriggerIndex = if (result.toInt() >= options.size) "0" else result
                            settingsValue[Command.AUTO_TRIGGER] = ObservableField(autoTriggerIndex)
                            writeFa99("000204",true)
                        }
                        "04" -> {
                            val options = DPBInfo.config.getSettingOptions(Command.BUFFER_LENGTH)
                            val bufferIndex = if (result.toInt() >= options.size) "0" else result
                            settingsValue[Command.BUFFER_LENGTH] = ObservableField(bufferIndex)
                            writeFa99("000208",true)
                        }
                        "08" -> {
                            val options = DPBInfo.config.getSettingOptions(Command.VIDEO_STAMP)
                            val stampIndex = if (result.toInt() >= options.size) "0" else result
                            settingsValue[Command.VIDEO_STAMP] = ObservableField(stampIndex)
                            writeFa99("000213",true)
                        }
                        "13" -> {
                            val options = DPBInfo.config.getSettingOptions(Command.EIS)
                            val stampIndex = if (result.toInt() >= options.size) "0" else result
                            settingsValue[Command.EIS] = ObservableField(stampIndex)
                            writeFa99("000250",true)
                        }
                        "50" -> {
                            val label = value.substring(6,6+len!!-2)
                            settingsValue[Command.VIDEO_LABEL] = ObservableField(label)
                            writeFa99("00020A",true)
                        }
                        "0A" -> {
                            val options = DPBInfo.config.getSettingOptions(Command.DATE_FORMAT)
                            val dateIndex = if (result.toInt() >= options.size) "0" else result
                            dateFormat = dateIndex
                            writeFa99("00020B",true)
                        }
                        "0B" -> {
                            val options = DPBInfo.config.getSettingOptions(Command.TIME_FORMAT)
                            val timeIndex = if (result.toInt() >= options.size) "0" else result
                            timeFormat = timeIndex
                            var dateTimeIndex = getDateTimeDisplayIndex(dateFormat, timeFormat)
                            settingsValue[Command.DATE_FORMAT] = ObservableField(dateTimeIndex.toString())
                            writeFa99("00020C",true)
                        }
                        "0C" -> {
                            val options = DPBInfo.config.getSettingOptions(Command.WATERMARK)
                            val waterMarkIndex = if (result.toInt() >= options.size) "0" else result
                            settingsValue[Command.WATERMARK] = ObservableField(waterMarkIndex)
                            writeFa99("000206",true)
                        }
                        "06" -> {
                            val options = DPBInfo.config.getSettingOptions(Command.STEALTH_MODE)
                            val waterMarkIndex = if (result.toInt() >= options.size) "0" else result
                            settingsValue[Command.STEALTH_MODE] = ObservableField(waterMarkIndex)
                            writeFa99("000207",true)
                        }
                        "07" -> {
                            val options = DPBInfo.config.getSettingOptions(Command.AUTO_IR)
                            val irIndex = if (result.toInt() >= options.size) "0" else result
                            settingsValue[Command.AUTO_IR] = ObservableField(irIndex)
                            writeFa99("000252",true)
                        }
                        "52" -> {
                            val ssid = value.substring(6,6+len!!-2)
                            settingsValue[Command.WIFI_SSID] = ObservableField(ssid)
                            settingsValue[Command.WIFI_PASSWORD] = ObservableField(DPBInfo.password)
                            writeFa99("000214",true)
                        }
                        "14" -> {
                            val options = DPBInfo.config.getSettingOptions(Command.AUTO_MODE)
                            val irIndex = if (result.toInt() >= options.size) "0" else result
                            settingsValue[Command.AUTO_MODE] = ObservableField(irIndex)
                            writeFa99("000215",true)
                        }
                        "15" -> {
                            val options = DPBInfo.config.getSettingOptions(Command.POWER_SAVING_MODE)
                            val irIndex = if (result.toInt() >= options.size) "0" else result
                            settingsValue[Command.POWER_SAVING_MODE] = ObservableField(irIndex)
                            writeFa99("000258",true)
                        }
                        "58" -> {
                            val fw = value.substring(6,6+len!!-2)
                            val isNewFwAvailable = isNewFirmwareAvailable(Model.DPB5070, fw)
                            if (isNewFwAvailable && isFwFileDownloaded(Model.DPB5070)) {
                                settingsValue[Command.FIRMWARE_VERSION] = ObservableField(getFwUpgradeString(fw))
                            }else{
                                settingsValue[Command.FIRMWARE_VERSION] = ObservableField(DPBInfo.fwVersion)
                            }
                            onGetInfoDone()
                        }else ->{
                        onGetInfoDone()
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

    private fun writeFa99() {
        CommandManager.execute2(Command.FA99) { value, status ->
            if (status == State.SUCCESS) {
                try {
                    writeFa99("000201",true)
                } catch (e: Exception) {
                    Log.d(TAG, "e: "+e)
                }
            }else{
                Log.d(TAG, "RESOLUTION: $value")
            }
        }
    }

    private fun getVideoLength() {
        CommandManager.execute(Command.VIDEO_LENGTH) { response, status ->
            if (status == State.SUCCESS) {
                try {
                    Log.d(TAG, "VIDEO_LENGTH: $response")
                    val value = parseResponse(response)
                    settingsValue[Command.VIDEO_LENGTH] = ObservableField(value)
                    recordSetting(Command.VIDEO_LENGTH, value)
                } catch (e: Exception) { }
                doNextCommand()
            } else {
                onCommandFail()
            }
        }
    }
    private fun getTimeLapse() {
        CommandManager.execute(Command.TIME_LAPSE) { response, status ->
            if (status == State.SUCCESS) {
                try {
                    Log.d(TAG, "TIME_LAPSE: $response")
                    val value = parseResponse(response)

                    val options = DPBInfo.config.getSettingOptions(Command.TIME_LAPSE)
                    val resourceId = context.resources.getIdentifier(options[value.toInt()], "string", context.packageName)
                    val str = context.resources.getString(resourceId)

                    settingsValue[Command.TIME_LAPSE] = ObservableField(value)
                    recordSetting(Command.TIME_LAPSE, value)
                } catch (e: Exception) { }
                doNextCommand()
            } else {
                onCommandFail()
            }
        }
    }
    private fun getShakeStare() {
        CommandManager.execute(Command.SHAKE_START) { response, status ->
            if (status == State.SUCCESS) {
                try {
                    Log.d(TAG, "SHAKE_START: $response")
                    val value = parseResponse(response)
                    settingsValue[Command.SHAKE_START] = ObservableField(value)
                    recordSetting(Command.SHAKE_START, value)
                } catch (e: Exception) { }
                doNextCommand()
            } else {
                onCommandFail()
            }
        }
    }
    private fun getMicrophone() {
        CommandManager.execute(Command.MICROPHONE) { response, status ->
            if (status == State.SUCCESS) {
                Log.d(TAG, "MICROPHONE: $response")
                val value = parseResponse(response)
                settingsValue[Command.MICROPHONE] = ObservableField(value)
                recordSetting(Command.MICROPHONE, value)
                doNextCommand()
            } else {
                onCommandFail()
            }
        }
    }

    private fun getLoopRec() {
        CommandManager.execute(Command.LOOP_RECORD) { response, status ->
            if (status == State.SUCCESS) {
                Log.d(TAG, "LOOP_RECORD: $response")
                val value = parseResponse(response)
                settingsValue[Command.LOOP_RECORD] = ObservableField(value)
                recordSetting(Command.LOOP_RECORD, value)
                doNextCommand()
            } else {
                onCommandFail()
            }
        }
    }

    private fun getLightFrequency() {
        CommandManager.execute(Command.LIGHT_FREQUENCY) { response, status ->
            if (status == State.SUCCESS) {
                Log.d(TAG, "LIGHT_FREQUENCY: $response")
                val value = parseResponse(response)
                settingsValue[Command.LIGHT_FREQUENCY] = ObservableField(value)
                recordSetting(Command.LIGHT_FREQUENCY, value)
                doNextCommand()
            } else {
                onCommandFail()
            }
        }
    }

    private fun getAutoRecord() {
        CommandManager.execute(Command.AUTO_RECORD) { response, status ->
            if (status == State.SUCCESS) {
                Log.d(TAG, "AUTO_RECORD: $response")
                val value = parseResponse(response)
                settingsValue[Command.AUTO_RECORD] = ObservableField(value)
                recordSetting(Command.AUTO_RECORD, value)
                doNextCommand()
            } else {
                onCommandFail()
            }
        }
    }

    private fun getAutoTrigger() {
        CommandManager.execute(Command.AUTO_TRIGGER) { response, status ->
            if (status == State.SUCCESS) {
                Log.d(TAG, "AUTO_TRIGGER: $response")
                val value = parseResponse(response)
                settingsValue[Command.AUTO_TRIGGER] = ObservableField(value)
                recordSetting(Command.AUTO_TRIGGER, value)
                doNextCommand()
            } else {
                onCommandFail()
            }
        }
    }

    private fun getBufferLength() {
        CommandManager.execute(Command.BUFFER_LENGTH) { response, status ->
            if (status == State.SUCCESS) {
                Log.d(TAG, "BUFFER_LENGTH: $response")
                val value = parseResponse(response)
                settingsValue[Command.BUFFER_LENGTH] = ObservableField(value)
                recordSetting(Command.BUFFER_LENGTH, value)
                doNextCommand()
            } else {
                onCommandFail()
            }
        }
    }

    private fun getVideoStamp() {
        CommandManager.execute(Command.VIDEO_STAMP) { response, status ->
            if (status == State.SUCCESS) {
                Log.d(TAG, "VIDEO_STAMP: $response")
                val value = parseResponse(response)
                settingsValue[Command.VIDEO_STAMP] = ObservableField(value)
                recordSetting(Command.VIDEO_STAMP, value)
                doNextCommand()
            } else {
                onCommandFail()
            }
        }
    }

    private fun getVideoLabel() {
        val useUnicode = DPBInfo.config.useUnicode(DPBInfo.fwVersion)
        val command = if (useUnicode) Command.VIDEO_LABEL_UNICODE else Command.VIDEO_LABEL
        CommandManager.execute(command) { response, status ->
            if (status == State.SUCCESS) {
                Log.d(TAG, "VIDEO_LABEL: $response")
                val value = if (useUnicode) {
                    var value = parseStringValue(response)
                    DataUtils.unicodeToText(value)
                } else {
                    parseStringValue(response)
                }
                settingsValue[Command.VIDEO_LABEL] = ObservableField(value)
                doNextCommand()
            } else {
                onCommandFail()
            }
        }
    }

    private fun getDateFormat() {
        CommandManager.execute(Command.DATE_FORMAT) { response, status ->
            if (status == State.SUCCESS) {
                Log.d(TAG, "DATE_FORMAT: $response")
                val value = parseResponse(response)
                dateFormat = value
                doNextCommand()
            } else {
                onCommandFail()
            }
        }
    }

    private fun getTimeFormat() {
        CommandManager.execute(Command.TIME_FORMAT) { response, status ->
            if (status == State.SUCCESS) {
                Log.d(TAG, "TIME_FORMAT: $response")
                val value = parseResponse(response)
                timeFormat = value
                doNextCommand()
            } else {
                onCommandFail()
            }
        }
    }

    private fun getWatermark() {
        CommandManager.execute(Command.WATERMARK) { response, status ->
            if (status == State.SUCCESS) {
                Log.d(TAG, "WATERMARK: $response")
                val value = parseResponse(response)
                settingsValue[Command.WATERMARK] = ObservableField(value)
                recordSetting(Command.WATERMARK, value)
                doNextCommand()
            } else {
                onCommandFail()
            }
        }
    }

    private fun getEis() {
        CommandManager.execute(Command.EIS) { response, status ->
            if (status == State.SUCCESS) {
                Log.d(TAG, "EIS: $response")
                val value = parseResponse(response)
                settingsValue[Command.EIS] = ObservableField(value)
                recordSetting(Command.EIS, value)
                doNextCommand()
            } else {
                onCommandFail()
            }
        }
    }

    private fun getStealthMode() {
        CommandManager.execute(Command.STEALTH_MODE) { response, status ->
            if (status == State.SUCCESS) {
                Log.d(TAG, "STEALTH_MODE: $response")
                val value = parseResponse(response)
                settingsValue[Command.STEALTH_MODE] = ObservableField(value)
                recordSetting(Command.STEALTH_MODE, value)
                doNextCommand()
            } else {
                onCommandFail()
            }
        }
    }

    private fun getInfraredLed() {
        CommandManager.execute(Command.AUTO_IR) { response, status ->
            if (status == State.SUCCESS) {
                Log.d(TAG, "AUTO_IR: $response")
                val value = parseResponse(response)
                settingsValue[Command.AUTO_IR] = ObservableField(value)
                recordSetting(Command.AUTO_IR, value)
                doNextCommand()
            } else {
                onCommandFail()
            }
        }
    }

    private fun getWiFiBand() {
        CommandManager.execute(Command.WIFI_BAND) { response, status ->
            if (status == State.SUCCESS) {
                Log.d(TAG, "WIFI_BAND: $response")
                settingsValue[Command.WIFI_BAND] = ObservableField(response)
                recordSetting(Command.WIFI_BAND, response)
                doNextCommand()
            } else {
                onCommandFail()
            }
        }
    }

    private fun getWiFiSSID() {
        if (DPBInfo.hasBluetooth) {
            CommandManager.execute(Command.WIFI_SSID) { response, status ->
                if (status == State.SUCCESS) {
                    Log.d(TAG, "WIFI_SSID: $response")
                    val value = parseStringValue(response)
                    settingsValue[Command.WIFI_SSID] = ObservableField(value)
                    doNextCommand()
                } else {
                    onCommandFail()
                }
            }
        } else {
            settingsValue[Command.WIFI_SSID] = ObservableField(DPBInfo.name)
            doNextCommand()
        }
    }

    private fun getWiFiPassword() {
        settingsValue[Command.WIFI_PASSWORD] = ObservableField(DPBInfo.password)
        doNextCommand()
    }

    private fun getFwVersion() {
        CommandManager.execute(Command.FIRMWARE_VERSION) { response, status ->
            if (status == State.SUCCESS) {
                Log.d(TAG, "FIRMWARE_VERSION: $response")
                val value = parseStringValue(response)
                val ver = VersionUtils.getDoubleDigitVersion(value)
                if (ver != AppConst.EMPTY && ver.contains(".")) {
                    DPBInfo.fwVersion = value
                    if (DPBInfo.hasBluetooth) {
                        updateFwVersion()
                    }
                    var isNewFwAvailable = isNewFirmwareAvailable(DPBInfo.model, value)
                    if (isNewFwAvailable && isFwFileDownloaded(DPBInfo.model)) {
                        settingsValue[Command.FIRMWARE_VERSION] = ObservableField(getFwUpgradeString(ver))
                    } else {
                        settingsValue[Command.FIRMWARE_VERSION] = if (ver != "0") {
                            ObservableField(ver)
                        } else {
                            ObservableField("")
                        }
                        var cacheFwVer = AppPref.getCacheFwVersion(context, DPBInfo.model)
                        if (VersionUtils.hasLatestFirmware(cacheFwVer, DPBInfo.fwVersion)) {
                            AppPref.setCacheFwVersion(context, DPBInfo.model, DPBInfo.fwVersion)
                        }
                    }
                }
                doNextCommand()
            } else {
                onCommandFail()
            }
        }
    }

    private fun getFwUpgradeString(curVer: String): String {
        val setModel: String = if(DPBInfo.pid!="5070"){
            if(DPBInfo.model==Model.DPB5071|| DPBInfo.model==Model.DPB5070){
                Model.DPB5071
            }else{
                DPBInfo.model
            }
        }else {
            DPBInfo.model
        }
        val dpFwVer = VersionUtils.getDoubleDigitVersion(curVer)
        var downloadFwVer =
            VersionUtils.getDoubleDigitVersion(AppPref.getCacheFwVersion(context, setModel))
        return "$dpFwVer->$downloadFwVer"
    }

    fun reset() {
        setUSBSetting(Command.RESET, 1)
    }

    fun syncTime() {
        isLoading.postValue(true)
        if (DPBInfo.hasBluetooth) {
            val datetime = CalendarUtils.getNowTime()
            val timezone = CalendarUtils.getTimeZone()?.replace(":", "")
            if(DPBInfo.model==Model.DPB5071|| DPBInfo.model==Model.DPB5070){
                val result = datetime+timezone
                setNewBleSetting(Command.DATE_TIME, "00"+Integer.toHexString(result.length+2)+"51$result","00"+Integer.toHexString(result.length+2)+"51$result")
            }else{
                CommandManager.execute(Command.DATE_TIME, datetime + timezone) { _, status ->
                    isLoading.postValue(false)
                    isSyncTimeDone.postValue(true)
                }
            }


        }else if(DPBInfo.model==Model.DPB10D){
            val datetime = CalendarUtils.getNowTime()
            val timezone = CalendarUtils.getTimeZone()?.replace(":", "")
            val result = datetime+timezone
            setUSBSetting(Command.TIME_SYNC, result)
            isLoading.postValue(false)
            isSyncTimeDone.postValue(true)
        }else{
            val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss")
            val datetime = dateFormat.format(Date())
            val date = datetime.split(" ")[0]
            val time = datetime.split(" ")[1]
            CommandManager.execute(Command.DATE, date) { _, _ ->
                CommandManager.execute(Command.TIME, time) { _, _ ->
                    isLoading.postValue(false)
                    isSyncTimeDone.postValue(true)
                }
            }
        }
        recordSetting(Command.TIME_SYNC)
    }

    fun isSupportModeChange():Boolean{
        return when (DPBInfo.pid) {
            "5070" -> {
                VersionUtils.numberOf(DPBInfo.fwVersion) >= VersionUtils.numberOf("1.0.1")
            }
            "5071" -> {
                true
            }
            else -> false
        }
    }

    private fun parseResponse(response: String): String {
        return if (DPBInfo.hasBluetooth) response
            else {
                try {
                    val startIndex = response.indexOf("<Value>") + "<Value>".length
                    val endIndex = response.indexOf("</Value>")
                    response.substring(startIndex, endIndex)
                } catch (e: Exception) {
                    response
                }
        }
    }

    private fun parseStringValue(response: String): String {
        return if (DPBInfo.hasBluetooth) response
            else {
                try {
                    val startIndex = response.indexOf("<String>") + "<String>".length
                    val endIndex = response.indexOf("</String>")
                    response.substring(startIndex, endIndex)
                } catch (e: Exception) {
                    response
                }
            }
    }

    fun onStealthModeStatus(status: String) {
        try {
            if(DPBInfo.model!=Model.DPB5071&& DPBInfo.model!=Model.DPB5070){
                if (status == State.ON) {
                    settingsValue[Command.STEALTH_MODE]?.set(State.ON)
                } else {
                    settingsValue[Command.STEALTH_MODE]?.set(State.OFF)
                }
            }
        } catch (e: Exception) {}
    }

    fun onMicrophoneStatus(status: String) {
        try {
            if (status == State.ON) {
                settingsValue[Command.MICROPHONE]?.set(State.ON)
            } else {
                settingsValue[Command.MICROPHONE]?.set(State.OFF)
            }
        } catch (e: Exception) {}
    }

     fun getDateTimeDisplayIndex(dateFormat: String, timeFormat: String): Int {
        return try {
            var dateIndex = dateFormat.toInt()
            var timeIndex = timeFormat.toInt()
            when (dateIndex) {
                0    -> if (timeIndex==0) 0 else 1
                1    -> if (timeIndex==0) 2 else 3
                else -> if (timeIndex==0) 4 else 5
            }
        } catch (e: Exception) {
            0
        }
    }

     fun getDisplayDateTime(index: Int): DateTime {
        return when (index) {
            0    -> DateTime(0, 0)
            1    -> DateTime(0, 1)
            2    -> DateTime(1, 0)
            3    -> DateTime(1, 1)
            4    -> DateTime(2, 0)
            else -> DateTime(2, 1)
        }
    }

    fun isWifiConnected(): Boolean {
        val info = (context.getSystemService(Context.WIFI_SERVICE) as WifiManager).connectionInfo
        return DPBInfo.name == info.ssid.replace("\"", "")
    }
    fun reOpenMSDC(){
        DPBInfo.isMSDC = true
        init()
        commandList.clear()
        if(DPBInfo.model==Model.DPB10D){
            commandList.add(0xcc.toByte())
            ScsiCommand.scsiDPBCommandFirst(0xcc.toByte(),4)
        }else{
            commandList.add(0xc8.toByte())
            ScsiCommand.scsiDPBCommandFirst(0xc8.toByte(),4)
        }
        val byteReceive = ByteBuffer.allocate(BufferAllocate)
        ReceiveCommand(byteReceive)
    }

    fun openDPBWifi() {
        isLoading.postValue(true)
        if (hasMultiWifiChannel() && !NetworkUtils.is5GBandSupported(context)) {
            CommandManager.execute(Command.WIFI_BAND, Parameter.BAND_2POINT4_GHZ) { _, status ->
                if (status == State.SUCCESS) {
                    CommandManager.execute(Command.WIFI, Parameter.OPEN_WIFI) { value, _ ->
                        Log.d(TAG, "openDPBWifi: $value")
                    }
                } else {

                }
            }
        } else {
            if(DPBInfo.model!=Model.DPB5071&& DPBInfo.model!=Model.DPB5070){
                CommandManager.execute(Command.WIFI, Parameter.OPEN_WIFI) { value, _ ->
                    Log.d(TAG, "openDPBWifi: $value")
                }
            }else{
                CommandManager.execute2(Command.FA99, "0003101") { value, status ->
                    Log.d(TAG, "openDPBWifi: $value")
                    CommandManager.execute2(Command.FA99, "000210") { value, status ->
                        Log.d(TAG, "openDPBWifi: $value")
                        if (status == State.FAIL) {
                            isLoading.postValue(false)
                        } else if (status == State.SUCCESS) {
                            readFa99Wifi()
                        }
                    }
//                    if (status == State.FAIL) {
//                        isLoading.postValue(false)
//                    } else if (status == State.SUCCESS) {
//                        isDPBWifiConnecting  = true
//                    }
                }
            }

        }
    }

    private fun readFa99Wifi(){
        CommandManager.execute2(Command.FA99) { value, status ->
            if (status == State.SUCCESS) {
                try {
                    val len = DataUtils.hexToString(value.substring(2..3))
                    val index = value.substring(4..5)
                    val result = value.substring(6,7)
                    when (index) {
                        "10" -> {
                            if (result == State.WIFI_OFF) {
                                CommandManager.execute2(Command.FA99, "0003101") { value, status ->
                                    Log.d(TAG, "openDPBWifi: $value")
                                    if (status == State.FAIL) {
                                        isLoading.postValue(false)
                                    } else if (status == State.SUCCESS) {
                                    }
                                }
                            }else{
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

    private fun hasMultiWifiChannel(): Boolean {
        return DPBInfo.config.hasMultiWifiChannel
    }

    fun isNewFirmwareAvailable(model: String, curDpFwVer: String): Boolean {
        var downloadFwVer = model.let { AppPref.getCacheFwVersion(context, it) }
        Log.d(TAG, "model $model downloadFwVer $downloadFwVer curDpFwVer $curDpFwVer")
        return VersionUtils.hasLatestFirmware(curDpFwVer, downloadFwVer)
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

    fun recordSetting(command: String, par: String = "") {
        Firebase.logInfo(command, par)
    }

    private fun analyzeSettings(command: String, par: String = "") {
        var value = if (logWithoutOption(command)) command else command+"_"+par
        Firebase.analyzeSettings(context, value)
    }

    private fun logWithoutOption(settingID: String): Boolean {
        return settingID == Command.WIFI_SSID || settingID == Command.WIFI_PASSWORD || settingID == Command.VIDEO_STAMP
    }

    fun isValidBatteryLevel(): Boolean {
        return if (DPBInfo.hasBluetooth) {
            CommandManager.getCachedInfo(Command.BATTERY_STATUS, BleModelCommand.getCommand(Command.BATTERY_STATUS))!!.toInt() >= AppConst.VALID_BATTER_LEVEL ||
                    CommandManager.getCachedNowMode() == State.NOW_MODE_CHARGING
        } else {
            true
        }
    }
    private var usbDeviceConnection: UsbDeviceConnection? = null
    private var usbEndpointIn: UsbEndpoint? = null
    private var usbEndpointOut: UsbEndpoint? = null
    private lateinit var usbInterface: UsbInterface

    private  val FORCE_CLAIM = true
    private  var MAX_BUFFER_SIZE = 4
    val CBW_SIGNATURE = 1128420181
    val CBW_SIZE = 31
    val SCSI_IOCTL_DATA_IN = 0x80
    val SCSI_IOCTL_DATA_OUT = 0x00
    val cmd_82h_csw = ByteBuffer.allocate(13)


    fun init() {
        var EndIn: UsbEndpoint? = null
        var EndOut: UsbEndpoint? = null
        if (UsbUtils.usbDevice != null && UsbUtils.usbDevice!!.interfaceCount > 0) {
            usbInterface = UsbUtils.usbDevice!!.getInterface(0)
            for (i in 0 until usbInterface.endpointCount) {
                if (usbInterface.getEndpoint(i).type == UsbConstants.USB_ENDPOINT_XFER_BULK) {
                    if (usbInterface.getEndpoint(i).direction == UsbConstants.USB_DIR_IN) {
                        EndIn = usbInterface.getEndpoint(i)
                    } else {
                        EndOut = usbInterface.getEndpoint(i)
                    }
                }
            }
        }
        if (EndIn != null && EndOut != null) {
            usbEndpointIn = EndIn
            usbEndpointOut = EndOut
        }
    }

    val BufferAllocate = 4
    val commandList = ArrayList<Byte>()
    val commandNameList = ArrayList<String>()
    lateinit var timeLapseBuffer: ByteBuffer
    lateinit var schedule: TimeLapse
    fun getSettingsStatus(){
        if(DPBInfo.model==Model.DPB10D){
            commandList.add(0x00)
            commandNameList.add(0,Command.RESOLUTION)

            commandList.add(0x01)
            commandNameList.add(1,Command.LOOP_RECORD)

            commandList.add(0x02)
            commandNameList.add(2,Command.VIDEO_LENGTH)

            commandList.add(0x03)
            commandNameList.add(3,Command.BUFFER_LENGTH)

            commandList.add(0x04)
            commandNameList.add(4,Command.MICROPHONE)

            commandList.add(0x05)
            commandNameList.add(5,Command.STEALTH_MODE)

            commandList.add(0x06)
            commandNameList.add(6,Command.AUTO_IR)

            commandList.add(0x07)
            commandNameList.add(7,Command.VIDEO_STAMP)

            commandList.add(0x08)
            commandNameList.add(8,Command.VIDEO_LABEL)

            commandList.add(0x09)
            commandNameList.add(9,Command.LIGHT_FREQUENCY)

            commandList.add(0x0B)
            commandNameList.add(10,Command.DATE_TIME)

            commandList.add(0x0C)
            commandNameList.add(11,Command.DATE_FORMAT)

            commandList.add(0x0D)
            commandNameList.add(12,Command.TIME_FORMAT)

            commandList.add(0x12)
            commandNameList.add(13,Command.WATERMARK)

            commandList.add(0x30)
            commandNameList.add(14,Command.BUZZER)

            commandList.add(0x11)
            commandNameList.add(15,Command.FIRMWARE_VERSION)

            commandList.add(0x2F)
            commandNameList.add(16,Command.LED_INDICATOR)

            commandList.add(0x0A)
            commandNameList.add(17,Command.EIS)

            commandList.add(0x51)
            commandNameList.add(18,Command.TIME_LAPSE)

            commandList.add(0x50)
            commandNameList.add(19,Command.SHAKE_START)

            commandList.add(0x37)
            commandNameList.add(20,Command.AUTO_TRIGGER)
        }else{
            commandList.add(0x00)
            commandNameList.add(0,Command.RESOLUTION)

            commandList.add(0x01)
            commandNameList.add(1,Command.LOOP_RECORD)

            commandList.add(0x02)
            commandNameList.add(2,Command.VIDEO_LENGTH)

            commandList.add(0x04)
            commandNameList.add(3,Command.MICROPHONE)

            commandList.add(0x06)
            commandNameList.add(4,Command.AUTO_IR)

            commandList.add(0x07)
            commandNameList.add(5,Command.VIDEO_STAMP)

            commandList.add(0x08)
            commandNameList.add(6,Command.VIDEO_LABEL)

            commandList.add(0x09)
            commandNameList.add(7,Command.LIGHT_FREQUENCY)

            commandList.add(0x0B)
            commandNameList.add(8,Command.DATE_TIME)

            commandList.add(0x0C)
            commandNameList.add(9,Command.DATE_FORMAT)

            commandList.add(0x0D)
            commandNameList.add(10,Command.TIME_FORMAT)

            commandList.add(0x12)
            commandNameList.add(11,Command.WATERMARK)

            commandList.add(0x2D)
            commandNameList.add(12,Command.BUZZER)

            commandList.add(0x11)
            commandNameList.add(13,Command.FIRMWARE_VERSION)

            commandList.add(0x21)
            commandNameList.add(14,Command.LED_INDICATOR)
        }


        for(i in 0 until commandList.size){
            Thread.sleep(10)
            if(commandNameList[i]==Command.VIDEO_LABEL){
                MAX_BUFFER_SIZE = 32
                ScsiCommand.scsiDPBCommandFirst(commandList[i],32)
                val byteReceive = ByteBuffer.allocate(MAX_BUFFER_SIZE)
                if (ReceiveCommand(byteReceive)) {
                    Thread.sleep(10)
                    ScsiCommand.scsiDPBCommandSecond(commandList[i],32)
                    val byteReceive2 = ByteBuffer.allocate(MAX_BUFFER_SIZE)
                    if (ReceiveCommand(byteReceive2)) {
                        parsingString(byteReceive2)
                    }
                }
            }else if(commandNameList[i]==Command.FIRMWARE_VERSION){
                MAX_BUFFER_SIZE = 5
                ScsiCommand.scsiDPBCommandFirst(commandList[i],5)
                val byteReceive = ByteBuffer.allocate(MAX_BUFFER_SIZE)
                if (ReceiveCommand(byteReceive)) {
                    Thread.sleep(10)
                    ScsiCommand.scsiDPBCommandSecond(commandList[i],5)
                    val byteReceive2 = ByteBuffer.allocate(MAX_BUFFER_SIZE)
                    if (ReceiveCommand(byteReceive2)) {
                        parsingString(byteReceive2)
                    }
                }
            }else if(commandNameList[i]==Command.TIME_LAPSE){
                MAX_BUFFER_SIZE = 4
                ScsiCommand.scsiDPBCommandFirst(commandList[i],4)
                val byteReceive = ByteBuffer.allocate(4)
                if (ReceiveCommand(byteReceive)) {
                    Thread.sleep(10)
                    ScsiCommand.scsiDPBCommandSecond(commandList[i],4)
                    timeLapseBuffer = ByteBuffer.allocate(4)
                    if (ReceiveCommand(timeLapseBuffer)) {
                        schedule = parseSchedule(timeLapseBuffer)
                        settingsValue[commandNameList[count]] =ObservableField(schedule.index.toString())
                        recordSetting(commandNameList[count], schedule.index.toString())
                        count+=1
                    }
                }
            }else{
                MAX_BUFFER_SIZE = 4
                ScsiCommand.scsiDPBCommandFirst(commandList[i],4)
                val byteReceive = ByteBuffer.allocate(BufferAllocate)
                if (ReceiveCommand(byteReceive)) {
                    Thread.sleep(10)
                    ScsiCommand.scsiDPBCommandSecond(commandList[i],4)
                    val byteReceive2 = ByteBuffer.allocate(BufferAllocate)
                    if (ReceiveCommand(byteReceive2)) {
                        parsingInt(byteReceive2)
                    }
                }
            }

        }
        var dateTimeIndex = getDateTimeDisplayIndex(dateFormat, timeFormat)
        settingsValue[Command.DATE_FORMAT] = ObservableField(dateTimeIndex.toString())
        onGetInfoDone()
    }

    var cmd_82h_csw_result = -1
    fun ReceiveCommand(byteReceive: ByteBuffer): Boolean {
        byteReceive.order(ByteOrder.LITTLE_ENDIAN)
        var tryGetInfo = true
        var count = 0
        while (tryGetInfo) {
            try {
                if (UsbUtils.usbDeviceConnection == null)
                    UsbUtils.usbDeviceConnection = UsbUtils.usbManager?.openDevice(UsbUtils.usbDevice)
                if (UsbUtils.usbDeviceConnection != null &&
                    UsbUtils.usbDeviceConnection!!.bulkTransfer(UsbUtils.usbEndpointIn, byteReceive.array(), byteReceive.capacity(), 8000) > 0){
                    val cmd_82h_csw = ByteBuffer.allocate(13)
//                    var cmd_82h_csw_result = -1
                    cmd_82h_csw_result = UsbUtils.usbDeviceConnection!!.bulkTransfer(UsbUtils.usbEndpointIn, cmd_82h_csw.array(), cmd_82h_csw.capacity(), 10000)
                    //bCSWStatus if 0 = command passed; 1 = command fail; 2 = phase error
                    return true
                } else {
                    if(DPBInfo.isMSDC){
                        return true
                    }else{
                        count++
                        if (count > 10){
                            tryGetInfo = false
                        }
                    }
                }
                Thread.sleep(2000)
            } catch (e: java.lang.Exception) {
                e.printStackTrace()
            }
        }
        return false
    }
    var count = 0
    fun parsingInt(IDTableArray: ByteBuffer) {
        if(commandNameList[count]==Command.DATE_FORMAT){
            settingsValue[commandNameList[count]] =ObservableField(IDTableArray.get(0).toString())
            dateFormat = IDTableArray.get(0).toString()
        }
        if(commandNameList[count]==Command.TIME_FORMAT){
            settingsValue[commandNameList[count]] =ObservableField(IDTableArray.get(0).toString())
            timeFormat = IDTableArray.get(0).toString()
        }

        settingsValue[commandNameList[count]] = ObservableField(IDTableArray.get(0).toString())
        recordSetting(commandNameList[count], IDTableArray.get(0).toString())
        count+=1
    }
    fun parsingString(IDTableArray: ByteBuffer) {
        var bytes = ByteArray(IDTableArray.remaining())
        for(i in 0 until IDTableArray.remaining()){
            bytes[i] = IDTableArray.get(i)
        }
        val newContent = String(bytes, Charset.forName("UTF-8")).replace("\\s+", "")
        settingsValue[commandNameList[count]] = ObservableField(newContent)
        recordSetting(commandNameList[count], newContent)
        if(commandNameList[count]==Command.FIRMWARE_VERSION){
            var isNewFwAvailable = isNewFirmwareAvailable(DPBInfo.model, newContent)
            val value = parseStringValue(newContent)
            val ver = VersionUtils.getDoubleDigitVersion(value)
            DPBInfo.fwVersion = newContent
            if (isNewFwAvailable && isFwFileDownloaded(DPBInfo.model)) {
                settingsValue[commandNameList[count]] = ObservableField(getFwUpgradeString(ver))
            } else {
                settingsValue[Command.FIRMWARE_VERSION] = if (ver != "0") {
                    ObservableField(VersionUtils.getDoubleDigitVersion(ver))
                } else {
                    ObservableField("")
                }
                var cacheFwVer = AppPref.getCacheFwVersion(context, DPBInfo.model)
                if (VersionUtils.hasLatestFirmware(cacheFwVer, DPBInfo.fwVersion)) {
                    AppPref.setCacheFwVersion(context, DPBInfo.model, DPBInfo.fwVersion)
                }
            }
        }
        count+=1
    }
}