package com.transcend.bcr

import android.annotation.SuppressLint
import android.bluetooth.BluetoothGatt
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.util.Log
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import com.squareup.okhttp.HttpUrl
import com.squareup.okhttp.OkHttpClient
import com.squareup.okhttp.Request
import com.transcend.bcr.command.*
import com.transcend.bcr.constant.*
import com.transcend.bcr.constant.AppConst.TAG
import com.transcend.bcr.home.DPBInfo
import com.transcend.bcr.home.tmpDPBInfo
import com.transcend.bcr.utils.DataUtils
import com.transcend.bcr.utils.LogUtils
import com.transcend.bcr.utils.SDKUtils
import kotlinx.coroutines.*
import java.util.*
import java.util.concurrent.TimeUnit
import kotlin.collections.HashMap
import kotlin.jvm.Throws
import java.nio.ByteBuffer
import java.nio.ByteOrder

object CommandManager {
    var callback: Any?= null
    private var bluetoothGatt: BluetoothGatt? = null
    private var eventReceiver: BroadcastReceiver? = null
    private var supportBLE = false
    private var currentCmd = AppConst.EMPTY
    private var currentUUID = AppConst.EMPTY
    private var setValue = AppConst.EMPTY
    /** Android BLE max data packet length is 18
     * If data is too long, send it in split packets*/
    private var isMultiPacket = false
    private var secondPacket = ""
    private var infoCache = HashMap<String, String>()
    private var isExecuting = false
    private var commandTimer: Job = Job()
    private var gpsByteData = ByteArray(20)
    private var hasOpenedWifi = false

    fun init(context: Context?, gatt: BluetoothGatt?) {
        supportBLE = true
        bluetoothGatt = gatt

        context?.let {
            if (eventReceiver != null) {
                LocalBroadcastManager.getInstance(it).unregisterReceiver(eventReceiver as BroadcastReceiver)
            }
            eventReceiver = object : BroadcastReceiver() {
                override fun onReceive(contxt: Context?, intent: Intent?) {
                    if (intent != null && intent?.action == AppConst.DPB_EVENT) {
                        val state = intent.getIntExtra(BLEConst.STATE, State.FAIL)
                        val value = intent.getByteArrayExtra(BLEConst.VALUE)
                        val action = intent.getStringExtra(BLEConst.ACTION)
                        val uuid = intent.getStringExtra(BLEConst.UUID)
                        if (action == BLEConst.ACTION_WRITE) {
                            if (isMultiPacket) {
                                if (state == State.SUCCESS) {
                                    val charUUID = currentUUID
                                    if (charUUID == BLEConst.UUID_GPS_DATA) {
                                        writeCharacteristic(BLEConst.UUID_GPS_DATA, AppConst.EMPTY)
                                    } else {
                                        writeCharacteristic(charUUID, secondPacket)
                                    }
                                }
                            } else {
                                /** Record mode / mode change
                                 *  need to wait for ble notify instead of ble write callback
                                 *  to ensure mode is truly switched
                                 * */
                                if (uuid != BLEConst.UUID_MODE_CHANGE && uuid != BLEConst.UUID_RECORD_MODE) {
                                    Log.d(TAG, "onWrite: ${LogUtils.getCharacteristicName(uuid)}(${uuid?.substring(4, 8)})")
                                    if (state == State.SUCCESS && uuid != BLEConst.UUID_LOCK) {
                                        writeCache(currentCmd, setValue)
                                    }
                                    if (uuid == currentUUID) {
                                        onResult(AppConst.EMPTY, state)
                                    }
                                }
                            }
                        } else if (action == BLEConst.ACTION_READ) {
                            if (value != null) {
                                val command = BleModelCommand.getCommand(currentCmd)
                                val response = if (uuid != null && command.paramsType == AppConst.PARAMS_STRING) {
                                    DataUtils.byteArrayToStr(value)
                                } else if (value.size > 2) {
                                    if(tmpDPBInfo.productName==ProductName.DPB40){
                                        DataUtils.byteArrayToStr(value)
                                    }else{
                                        value[2].toString()
                                    }
                                } else {
                                    null
                                }
                                if(tmpDPBInfo.productName==ProductName.DPB40){
                                    val response2 = value.toString(Charsets.UTF_8)
                                    if (uuid == currentUUID) {
                                        if (state == State.SUCCESS && uuid != BLEConst.UUID_LOCK) {
                                            writeCache(currentCmd, response2)
                                        }
                                        onResult(response2, state)
                                    }
                                }else{
                                    if (response != null) {
                                        if (uuid == currentUUID) {
                                            if (state == State.SUCCESS && uuid != BLEConst.UUID_LOCK) {
                                                writeCache(currentCmd, response)
                                            }
                                            onResult(response, state)
                                        }
                                    }
                                }
                                Log.d(TAG, "onRead: ${LogUtils.getCharacteristicName(uuid)}(${uuid?.substring(4, 8)}) value: $response")

                            } else {
                                onResult(AppConst.EMPTY, state)
                            }
                        } else if (action == BLEConst.ACTION_CHANGE_NOTIFICATION) {
                            if (value != null) {
                                //Log.d(TAG, "Receive notification: ${LogUtils.getCharacteristicName(uuid)}(${uuid?.substring(4, 8)})")
                                if (uuid == BLEConst.UUID_MODE_CHANGE && currentCmd == Command.MODE_CHANGE) {
                                    currentCmd = AppConst.EMPTY
                                    if (value.size > 2) {
                                        onResult(value[2].toString(), state)
                                    }
                                } else if (uuid == BLEConst.UUID_RECORD_MODE && currentCmd == Command.RECORDING_MODE) {
                                    currentCmd = AppConst.EMPTY
                                    if (value.size > 2) {
                                        onResult(value[2].toString(), state)
                                    }
                                }else if(uuid ==BLEConst.UUID_BATTERY_LEVEL){
                                    val response2 = value.toString(Charsets.UTF_8)
                                }
                            }
                        }
                    }
                }
            }
            LocalBroadcastManager.getInstance(it).registerReceiver(eventReceiver as BroadcastReceiver,
                IntentFilter(AppConst.DPB_EVENT))
        }
    }

    fun execute(cmdName: String, par: String = AppConst.EMPTY, _callback: (String, Int) -> Unit) {
        Log.d(TAG, "AAExecute: $cmdName")
        try {
            if (isExecuting) {
                _callback(AppConst.EMPTY, State.FAIL)
                Log.d(TAG, "AAExecute Drop command: $cmdName")
                return
            }
            currentCmd = cmdName
            callback = _callback
            isExecuting = true
            commandTimer = GlobalScope.launch(Dispatchers.IO) {
                if (currentCmd != Command.MODE_CHANGE) {
                    delay(Time.TIMEOUT_COMMAND)
                } else {
                    /** It takes at most 15 seconds to write a video to sdcard */
                    delay(Time.TIMEOUT_MODE_CHANGE)
                }
                onResult(AppConst.EMPTY, State.FAIL)
            }

            val command = if (supportBLE) BleModelCommand.getCommand(cmdName) else WifiModelCommand.getCommand(cmdName)
            val cacheValue = getCachedInfo(cmdName, command)
            if (isReadCmd(par) && cacheValue != null && cmdName != Command.STEALTH_MODE&& cmdName != Command.MICROPHONE) {
                Log.d(TAG, "Cache $currentCmd: $cacheValue")
                onResult(cacheValue, State.SUCCESS)
            } else {
                if (command.type == AppConst.CMD_BLE) {
                    currentUUID = command.getCmd
                    if (par != AppConst.EMPTY) {
                        setValue = par
                        writeCharacteristic(currentUUID, par)
                    } else {
                        readCharacteristic(currentUUID)
                    }
                } else {
                    val thread = Thread {
                        try {
                            var result = if (isReadCmd(par)) {
                                executeWifiCmd(command.getCmd, AppConst.EMPTY)
                            } else if (command.paramsType == AppConst.PARAMS_STRING) {
                                executeWifiCmd(command.setCmd, AppConst.EMPTY, par)
                            } else {
                                executeWifiCmd(command.setCmd, par)
                            }
                            if (result.contains("<FileList>")) {
                                onResult(result, State.SUCCESS)
                            } else if (result.contains("<Status>0</Status>")) {
                                if (isReadCmd(par)) {
                                    writeCache(currentCmd, result)
                                } else {
                                    writeCache(currentCmd, par)
                                }
                                onResult(result, State.SUCCESS)
                            } else {
                                onResult(result, State.FAIL)
                            }
                        } catch (e: java.lang.Exception) {
                            e.printStackTrace()
                            if (e.toString().contains("SocketTimeoutException") ||
                                e.toString().contains("SocketException") ||
                                e.toString().contains("ConnectException")) {
                                onResult(e.toString(), State.SOCKET_TIMEOUT)
                            } else {
                                onResult(e.toString(), State.FAIL)
                            }
                        }
                    }
                    thread.start()
                }
            }
        } catch (e: Exception) {
            onResult(e.toString(), State.FAIL)
        }
    }

    @SuppressLint("SuspiciousIndentation")
    fun execute2(cmdName: String, par: String = AppConst.EMPTY, _callback: (String, Int) -> Unit) {
        Log.d(TAG, "AAExecute: $cmdName")
        try {
            if (isExecuting) {
                _callback(AppConst.EMPTY, State.FAIL)
                Log.d(TAG, "Drop command: $cmdName")
                return
            }
            currentCmd = cmdName
            callback = _callback
            isExecuting = true
            commandTimer = GlobalScope.launch(Dispatchers.IO) {
                if (currentCmd != Command.MODE_CHANGE) {
                    delay(Time.TIMEOUT_COMMAND)
                } else {
                    /** It takes at most 15 seconds to write a video to sdcard */
                    delay(Time.TIMEOUT_MODE_CHANGE)
                }
                onResult(AppConst.EMPTY, State.FAIL)
            }

            val command = if (supportBLE) BleModelCommand.getCommand(cmdName) else WifiModelCommand.getCommand(cmdName)
            val cacheValue = getCachedInfo(cmdName, command)
//            if (isReadCmd(par) && cacheValue != null) {
//                Log.d(TAG, "Cache $currentCmd: $cacheValue")
//                onResult(cacheValue, State.SUCCESS)
//            } else {
                if (command.type == AppConst.CMD_BLE) {
                    currentUUID = command.getCmd
                    if (par != AppConst.EMPTY) {
                        setValue = par
                        writeCharacteristic(currentUUID, par)
                    } else {
                        readCharacteristic(currentUUID)
                    }
                } else {
                    val thread = Thread {
                        try {
                            var result = if (isReadCmd(par)) {
                                executeWifiCmd(command.getCmd, AppConst.EMPTY)
                            } else if (command.paramsType == AppConst.PARAMS_STRING) {
                                executeWifiCmd(command.setCmd, AppConst.EMPTY, par)
                            } else {
                                executeWifiCmd(command.setCmd, par)
                            }
                            if (result.contains("<FileList>")) {
                                onResult(result, State.SUCCESS)
                            } else if (result.contains("<Status>0</Status>")) {
                                if (isReadCmd(par)) {
                                    writeCache(currentCmd, result)
                                } else {
                                    writeCache(currentCmd, par)
                                }
                                onResult(result, State.SUCCESS)
                            } else {
                                onResult(result, State.FAIL)
                            }
                        } catch (e: java.lang.Exception) {
                            e.printStackTrace()
                            if (e.toString().contains("SocketTimeoutException") ||
                                e.toString().contains("SocketException") ||
                                e.toString().contains("ConnectException")) {
                                onResult(e.toString(), State.SOCKET_TIMEOUT)
                            } else {
                                onResult(e.toString(), State.FAIL)
                            }
                        }
                    }
                    thread.start()
                }
//            }
        } catch (e: Exception) {
//            onResult2(e.toString(), State.FAIL)
        }
    }

    fun execute(cmdName: String, par: String) : String {
        val command = if (supportBLE) BleModelCommand.getCommand(cmdName) else WifiModelCommand.getCommand(cmdName)
        val cacheValue = getCachedInfo(cmdName, command)
        return if (cacheValue != null) {
            cacheValue
        } else {
            try {
                return executeWifiCmd(command.getCmd, par)
            } catch (e: Exception) {
                ""
            }
        }
    }

    fun executeWithRetry(
        cmdName: String,
        par: String = AppConst.EMPTY,
        maxRetry: Int = 1,
        onFinalResult: (String, Int) -> Unit
    ) {
        var retryCount = 0

        fun tryExecute() {
            execute2(cmdName, par) { result, state ->
                if (state == State.FAIL && retryCount < maxRetry) {
                    retryCount++
                    Log.d("Retry", "Retrying $cmdName ($retryCount/$maxRetry)")
                    tryExecute()
                } else {
                    onFinalResult(result, state)
                }
            }
        }

        tryExecute()
    }

    fun onResult(result: String, state: Int) {
        if (callback != null) {
            commandTimer?.cancel()
            isExecuting = false
            if (state == State.FAIL) {
                isMultiPacket = false
            }
            (callback as (String, Int)-> Unit)(result, state)
        }
    }

    fun writeCache(command: String, value: String) {
        if (command == Command.FIRMWARE_VERSION) {
            if (!value.contains(".")) {
                return
            }
        }
        infoCache[command] = value
    }

    fun getCachedInfo(command: String, commandObj: CommandObj): String? {
        return if (commandObj.cacheable) {
            infoCache[command]
        } else {
            null
        }
    }

    fun getCachedNowMode(): String? {
        return infoCache[Command.NOW_MODE]
    }

    private fun isReadCmd(par: String): Boolean {
        return par == AppConst.EMPTY
    }

    fun reset(context: Context?) {
        infoCache = HashMap()
        isExecuting = false
        context?.let {
            if (eventReceiver != null) {
                LocalBroadcastManager.getInstance(it).unregisterReceiver(eventReceiver as BroadcastReceiver)
            }
        }
    }

    private fun setFwUpgradeNotification() {
        enableNotification(BLEConst.STATUS_SERVICE, BLEConst.UUID_FW_UPGRADE_STATUS)
    }

    @Throws(Exception::class)
    private fun writeCharacteristic(charUUID: String, value: String) {
        if (bluetoothGatt != null) {
            val serviceUUID = getServiceUUID(charUUID)
            var service = bluetoothGatt?.getService(UUID.fromString(serviceUUID))
            var characteristic = service?.getCharacteristic(UUID.fromString(charUUID))
            val command = BleModelCommand.getCommand(currentCmd)
            characteristic?.value = if (command.paramsType == AppConst.PARAMS_STRING) {
                if (value.length > 18) {
                    if(tmpDPBInfo.productName==ProductName.DPB40){
                        DataUtils.StrToByteArray(value)
                    }else{
                        val firstPacket = value.substring(0, 18)
                        secondPacket = value.substring(18, value.length)
                        isMultiPacket = true
                        if (charUUID == BLEConst.UUID_GPS_DATA) {
                            getFirstGPSPacket(value, 20)
                        } else {
                            DataUtils.hexStrToByteArray(DataUtils.getAsciiFromString(0, firstPacket, value.length))
                        }
                    }
                } else {
                    var packetID = if (isMultiPacket) 1 else 0
                    isMultiPacket = false
                    if (charUUID == BLEConst.UUID_GPS_DATA) {
                        getSecondGPSPacket()
                    } else {
                        DataUtils.hexStrToByteArray(DataUtils.getAsciiFromString(packetID, value, value.length))
                    }
                }
            } else {
                if(charUUID==BLEConst.UUID_LOCK && tmpDPBInfo.productName!=ProductName.DPB40){
                    DataUtils.hexStrToByteArray(DataUtils.getAsciiFromString(0, value, value.length))
                }else{
                    if(tmpDPBInfo.productName==ProductName.DPB40){
                        DataUtils.StrToByteArray(value)
                    }else{
                        DataUtils.hexStrToByteArray(DataUtils.getHexString(value))
                    }
                }
            }
            requestConnectionPriorityHigh()
//            if (SDKUtils.isOver14()) {
//                bluetoothGatt?.requestMtu(244)
//            }
            var state = bluetoothGatt?.writeCharacteristic(characteristic)
            if (state != true) {
                isMultiPacket = false
                onResult(AppConst.EMPTY, State.FAIL)
            }
            Log.d(TAG, "writeCharacteristic ${LogUtils.getCharacteristicName(charUUID)}(${charUUID?.substring(4, 8)}), value: $value, state: ${LogUtils.getStatus(state)}")
            if (currentCmd == Command.WIFI) {
                hasOpenedWifi = true
            }
        }
    }

    private fun getFirstGPSPacket(input: String, totalLength: Int): ByteArray {
        val prefix = DataUtils.hexStrToByteArray("00"+String.format("%02x", totalLength))
        var gpsData = input.split(";")
        try {
            val lat = ByteBuffer.allocate(java.lang.Double.BYTES).order(ByteOrder.LITTLE_ENDIAN)
                .putDouble(gpsData[0].toDouble()).array()
            val lon = ByteBuffer.allocate(java.lang.Double.BYTES).order(ByteOrder.LITTLE_ENDIAN)
                .putDouble(gpsData[1].toDouble()).array()
            val speed = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN)
                .putFloat(gpsData[2].toFloat()).array()
            gpsByteData = lat + lon + speed
        } catch (e: Exception) {}

        return if (prefix != null) {
            prefix + gpsByteData.copyOfRange(0, 18)
        } else {
            ByteArray(0)
        }
    }

    private fun getSecondGPSPacket(): ByteArray {
        val prefix = DataUtils.hexStrToByteArray("01")
        return if (prefix != null) {
            prefix + gpsByteData.copyOfRange(18, 20)
        } else {
            ByteArray(0)
        }
    }

    @Throws(Exception::class)
    private fun readCharacteristic(charUUID: String) {
        if (bluetoothGatt != null) {
            val serviceUUID = getServiceUUID(charUUID)
            var service = bluetoothGatt?.getService(UUID.fromString(serviceUUID))
            var characteristic = service?.getCharacteristic(UUID.fromString(charUUID))
//            if (SDKUtils.isOver14()) {
//                bluetoothGatt?.requestMtu(244)
//            }
            requestConnectionPriorityHigh()
            var state = bluetoothGatt?.readCharacteristic(characteristic)
            if (state != true) {
                onResult(AppConst.EMPTY, State.FAIL)
            }
            Log.d(TAG, "readCharacteristic ${LogUtils.getCharacteristicName(charUUID)}(${charUUID?.substring(4, 8)}) state: ${LogUtils.getStatus(state)}")
        }
    }

    @Throws(Exception::class)
    private fun enableNotification(service: String, charID: String) {
        Log.d(TAG, "Add notification ${charID.substring(4, 8)}")
        var service = bluetoothGatt?.getService(UUID.fromString(service))
        var characteristic = service?.getCharacteristic(UUID.fromString(charID))
        bluetoothGatt?.setCharacteristicNotification(characteristic, true)
    }

    private fun requestConnectionPriorityHigh() {
        if (SDKUtils.isOverL() && bluetoothGatt != null) {
            bluetoothGatt?.requestConnectionPriority(BluetoothGatt.CONNECTION_PRIORITY_HIGH)
        }
    }

    private fun getServiceUUID(uuid: String): String {
        if (uuid == BLEConst.UUID_BATTERY_LEVEL) {
            return BLEConst.BATTERY_SERVICE
        }
        if ( uuid == BLEConst.UUID_LOCK){
            return BLEConst.STATUS_SERVICE
        }
        return uuid.substring(0, 6) + "00" + uuid.substring(8, 36)
    }

    private val KEY_COMMAND = "cmd"
    private val KEY_PAR = "par"
    private val KEY_STR = "str"

    @Throws(Exception::class)
    private fun executeWifiCmd(cmd: String, par: String, str: String = "", isEncoded: Boolean = false): String {
        val TIMEOUT = 5L
        val client = OkHttpClient()
        client.setConnectTimeout(TIMEOUT, TimeUnit.SECONDS)
        client.setReadTimeout(TIMEOUT, TimeUnit.SECONDS)
        client.setWriteTimeout(TIMEOUT, TimeUnit.SECONDS)

        val builder = HttpUrl.parse("http://${AppConst.IP}/?custom=1").newBuilder()
        builder.addQueryParameter(KEY_COMMAND, cmd)
        if (str != "") {
            if (isEncoded) {
                /** Url which consists of "^", "\" is considered invalid
                 * Therefore, those url parameters need be encoded
                 * */
                builder.addEncodedQueryParameter(KEY_STR, str)
            } else {
                builder.addQueryParameter(KEY_STR, str)
            }
        } else if (par != "") {
            builder.addQueryParameter(KEY_PAR, par)
        }

        val request = Request.Builder()
            .url(builder.build())
            .addHeader("Connection","close")
            .build()
        Log.d(TAG, " ${request.httpUrl()}")
        val result = client.newCall(request).execute().body().string()
        Log.d(TAG, " result $result")
        return result
    }

    fun getAudioList(): String {
        val TIMEOUT = 5L
        val client = OkHttpClient()
        client.setConnectTimeout(TIMEOUT, TimeUnit.SECONDS)
        client.setReadTimeout(TIMEOUT, TimeUnit.SECONDS)
        client.setWriteTimeout(TIMEOUT, TimeUnit.SECONDS)

        val builder = HttpUrl.parse("http://192.168.1.254/" + DPBInfo.model + "/AUDIO").newBuilder()
        val request = Request.Builder()
            .url(builder.build())
            .addHeader("Connection","close")
            .build()
        Log.d(TAG, " ${request.httpUrl()}")
        val result = client.newCall(request).execute().body().string().replace("\n", "")
        Log.d(TAG, " result $result")
        return result
    }

    fun hasOpenedDpbWiFi(): Boolean {
        return hasOpenedWifi
    }

    fun disconnectBle() {
        Log.d(TAG, "BLE disconnect")
        bluetoothGatt?.disconnect()
        bluetoothGatt = null
        hasOpenedWifi = false
    }
}