package com.transcend.bcr

import android.Manifest
import android.app.Service
import android.bluetooth.*
import android.bluetooth.le.AdvertiseCallback
import android.bluetooth.le.AdvertiseData
import android.bluetooth.le.AdvertiseSettings
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Binder
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.ActivityCompat
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import com.transcend.bcr.command.Firebase
import com.transcend.bcr.constant.*
import com.transcend.bcr.home.DPBInfo
import com.transcend.bcr.home.tmpDPBInfo
import com.transcend.bcr.utils.DataUtils
import com.transcend.bcr.utils.LogUtils
import com.transcend.bcr.utils.SDKUtils
import java.text.SimpleDateFormat
import java.util.*
import kotlin.Exception

private const val STATE_DISCONNECTED = 0
private const val STATE_CONNECTED = 2


/** A service that interacts with the BLE device via the Android BLE API.*/
class BluetoothService : Service() {
    private var TAG = "BluetoothService"

    private var bluetoothGatt: BluetoothGatt? = null
    private var pairing = false

    private val bluetoothAdapter: BluetoothAdapter? by lazy(LazyThreadSafetyMode.NONE) {
        val bluetoothManager = getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
        bluetoothManager.adapter
    }

    inner class MyBinder: Binder() {
        fun getService(): BluetoothService{
            return this@BluetoothService
        }
    }

    var binder: MyBinder = MyBinder()

    override fun onBind(intent: Intent?): IBinder? {
        return binder
    }

    fun generateBroadcastLocalName(deviceSuffix: String = "005"): String {
        val date = Date()
        val formatter = SimpleDateFormat("MMddHHmmss", Locale.getDefault())
        formatter.timeZone = TimeZone.getDefault()
        val timestamp = formatter.format(date)
        return "TS_${timestamp}_$deviceSuffix\u0000"
    }
    val localName = generateBroadcastLocalName("005")
    val advertiseData = AdvertiseData.Builder()
        .addManufacturerData(0x5044, "B_005".toByteArray(Charsets.UTF_8))
        .setIncludeTxPowerLevel(false)
        .build()
    val scanResponse = AdvertiseData.Builder()
        .setIncludeDeviceName(true)
        .build()
    val advertiseSettings = AdvertiseSettings.Builder()
        .setAdvertiseMode(AdvertiseSettings.ADVERTISE_MODE_LOW_LATENCY)
        .setConnectable(true)
        .build()
    val advertiser = BluetoothAdapter.getDefaultAdapter().bluetoothLeAdvertiser
    val advertiseCallback = object : AdvertiseCallback() {
        override fun onStartSuccess(settingsInEffect: AdvertiseSettings) {
            super.onStartSuccess(settingsInEffect)
            Log.d("BLE", "Advertising started successfully")
        }

        override fun onStartFailure(errorCode: Int) {
            super.onStartFailure(errorCode)
            Log.e("BLE", "Advertising failed: $errorCode")
        }
    }

    fun bro() {
        BluetoothAdapter.getDefaultAdapter().name = localName
        val supported = BluetoothAdapter.getDefaultAdapter().isMultipleAdvertisementSupported
        Log.d("BLE", "Peripheral mode supported: $supported")

        advertiser.startAdvertising(advertiseSettings, advertiseData, scanResponse, advertiseCallback)
    }
    fun stopBro(){
        advertiser.stopAdvertising(advertiseCallback)
    }

    private var connectionState = STATE_DISCONNECTED

    fun connect(address: String): BluetoothGatt? {
        Log.d(TAG, "Connect device $address")
        if (address.contains(":")) {
            var device = bluetoothAdapter?.getRemoteDevice(address)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                ActivityCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
                return null
            }
            bluetoothGatt = device?.connectGatt(this, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
        }
        return bluetoothGatt
    }

    fun pairDevice() {
        Log.d(TAG, "Pair device")
        if(tmpDPBInfo.model==Model.DPB5071|| DPBInfo.model==Model.DPB5070||tmpDPBInfo.productName==Model.DPB40){
//            tmpDPBInfo = DPBInfo
            tmpDPBInfo.productName = Model.DPB40
            writeCharacteristic(BLEConst.PAIRING_SERVICE, BLEConst.UUID_PAIRING_CHARACTERISTIC, "00011" )
        }else{
            writeCharacteristic(BLEConst.PAIRING_SERVICE, BLEConst.UUID_PAIRING_CHARACTERISTIC, "000101" )
        }
    }

    /**
     * Implements callback methods for GATT events that the app cares about.
     * For example, connection change and services discovered.
     */
    private val gattCallback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(
            gatt: BluetoothGatt,
            status: Int,
            newState: Int
        ) {
            when (newState) {
                BluetoothProfile.STATE_CONNECTED -> {
                    connectionState = STATE_CONNECTED
                    Log.i(TAG, "Connected to GATT server.")
                    Log.i(TAG, "Attempting to start service discovery: " +
                            bluetoothGatt?.discoverServices())
                    logBleStatus("BLE connect")
                }
                BluetoothProfile.STATE_DISCONNECTED -> {
                    connectionState = STATE_DISCONNECTED
                    Log.i(TAG, "Disconnected from GATT server.")
                    if (DPBInfo.isInit) {
                        broadcastEvent(AppConst.EVENT, Event.BLUETOOTH_DISCONNECT)
                    } else {
                        /** Bluetooth disconnection also triggers this callback */
                        broadcastEvent(AppConst.EVENT, Event.CONNECT_FAIL)
                    }
                    logBleStatus("BLE disconnect")
                }
            }
        }

        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            when (status) {
                BluetoothGatt.GATT_SUCCESS -> {
                    Log.d(TAG, "onServicesDiscovered")
                    if(tmpDPBInfo.model==Model.DPB5071|| DPBInfo.model==Model.DPB5070||tmpDPBInfo.productName==Model.DPB40){
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            gatt.requestMtu(241)
                        }else{
                            if(!tmpDPBInfo.isSecond&&!DPBInfo.isSecond){
                                gatt.requestMtu(241)
                            }else{
                                pairDevice()
                            }
                        }
                    }else{
                        pairDevice()
                    }
                }
                else -> Log.w(TAG, "onServicesDiscovered received: $status")
            }
        }

        override fun onMtuChanged(gatt: BluetoothGatt?, mtu: Int, status: Int) {
            when (status) {
                BluetoothGatt.GATT_SUCCESS -> {
//                    if(!pairing){
                    pairDevice()
//                        pairing = true
//                    }
                }
                else -> Log.w(TAG, "onServicesDiscovered received: $status")
            }
        }

        override fun onCharacteristicRead(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int
        ) {
            Log.d(TAG, "onCharacteristicRead "+characteristic?.uuid.toString().substring(4,8)+" status: ${LogUtils.getStatus(status)}")
            when (status) {
                BluetoothGatt.GATT_SUCCESS -> {
                    broadcastEvent(characteristic, BLEConst.ACTION_READ, State.SUCCESS)
                }
                BluetoothGatt.GATT_FAILURE -> {
                    broadcastEvent(characteristic, BLEConst.ACTION_READ, State.FAIL)
                }
            }
        }

        override fun onCharacteristicWrite(
            gatt: BluetoothGatt?,
            characteristic: BluetoothGattCharacteristic?,
            status: Int
        ) {
            super.onCharacteristicWrite(gatt, characteristic, status)
            Log.d(TAG, "onCharacteristicWrite "+characteristic?.uuid.toString().substring(4,8)+" status: ${LogUtils.getStatus(status)}")
            when (status) {
                BluetoothGatt.GATT_SUCCESS -> {
                    if (characteristic?.uuid.toString() == BLEConst.UUID_PAIRING_CHARACTERISTIC) { //Pair success
                        setupNotification()
                        broadcastEvent(AppConst.EVENT, Event.BLUETOOTH_CONNECT)
                    } else {
                        broadcastEvent(characteristic, BLEConst.ACTION_WRITE, State.SUCCESS)
                    }
                }
                BluetoothGatt.GATT_FAILURE -> {
                    broadcastEvent(characteristic, BLEConst.ACTION_WRITE, State.FAIL)
                }
            }
        }

        override fun onCharacteristicChanged(gatt: BluetoothGatt?, characteristic: BluetoothGattCharacteristic?) {
            super.onCharacteristicChanged(gatt, characteristic)
            Log.d(TAG, "onCharacteristicChanged "+characteristic?.uuid.toString().substring(4,8))
            broadcastEvent(characteristic, BLEConst.ACTION_CHANGE_NOTIFICATION, State.SUCCESS)
        }
    }

    private fun setupNotification() {
        if(tmpDPBInfo.model==Model.DPB5071|| DPBInfo.model==Model.DPB5070||tmpDPBInfo.productName==Model.DPB40){
            enableNotification(BLEConst.SETTINGS_SERVICE, BLEConst.UUID_FA99)
            enableNotification(BLEConst.STORAGE_SERVICE, BLEConst.UUID_DEVICE_STORAGE)
            enableNotification(BLEConst.BATTERY_SERVICE, BLEConst.UUID_BATTERY_LEVEL)
            enableNotification(BLEConst.CONTROL_SERVICE, BLEConst.UUID_GPS_DATA)
        }else{
            enableNotification(BLEConst.SETTINGS_SERVICE, BLEConst.UUID_MICROPHONE)
            enableNotification(BLEConst.SETTINGS_SERVICE, BLEConst.UUID_STEALTH_MODE)
            enableNotification(BLEConst.CONTROL_SERVICE, BLEConst.UUID_RECORD_MODE)
            enableNotification(BLEConst.CONTROL_SERVICE, BLEConst.UUID_SNAPSHOT)
            enableNotification(BLEConst.CONTROL_SERVICE, BLEConst.UUID_WIFI)
            enableNotification(BLEConst.CONTROL_SERVICE, BLEConst.UUID_MODE_CHANGE)
            enableNotification(BLEConst.STATUS_SERVICE, BLEConst.UUID_STORAGE_CAPACITY)
            enableNotification(BLEConst.STATUS_SERVICE, BLEConst.UUID_NOW_MODE)
            enableNotification(BLEConst.BATTERY_SERVICE, BLEConst.UUID_BATTERY_LEVEL)
        }

    }
    private fun writeCharacteristic(serviceUUID: String, characteristicUUID: String, value: String) {
        Log.d(TAG, "writeCharacteristic ${LogUtils.getCharacteristicName(characteristicUUID)}(${characteristicUUID?.substring(4, 8)}) $value")
        if (bluetoothGatt != null) {
            var service = bluetoothGatt?.getService(UUID.fromString(serviceUUID))
            var characteristic = service?.getCharacteristic(UUID.fromString(characteristicUUID))
            if(tmpDPBInfo.model==Model.DPB5071|| DPBInfo.model==Model.DPB5070||tmpDPBInfo.productName==Model.DPB40){
                characteristic?.value =  value.toByteArray()
            }else{
                characteristic?.value = DataUtils.hexStrToByteArray(value)
            }
            requestConnectionPriorityHigh()
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    ActivityCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
                    return
                }
                bluetoothGatt?.writeCharacteristic(characteristic)
            } catch (e: Exception) {
                broadcastEvent(AppConst.EVENT, Event.BLUETOOTH_DISCONNECT)
            }
        }
    }

    private fun enableNotification(service: String, charUUID: String) {
        Log.d(AppConst.TAG, "Add notification ${LogUtils.getCharacteristicName(charUUID)}(${charUUID?.substring(4, 8)})")
        var service = bluetoothGatt?.getService(UUID.fromString(service))
        var characteristic = service?.getCharacteristic(UUID.fromString(charUUID))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            ActivityCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
            return
        }
        bluetoothGatt?.setCharacteristicNotification(characteristic, true)
    }

    /** To enhance BLE command performance */
    private fun requestConnectionPriorityHigh() {
        if (SDKUtils.isOverL() && bluetoothGatt != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                ActivityCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
                return
            }
            bluetoothGatt?.requestConnectionPriority(BluetoothGatt.CONNECTION_PRIORITY_HIGH)
        }
    }

    private fun broadcastEvent(key: String, value: String) {
        var broadcast = LocalBroadcastManager.getInstance(this)
        val intent = Intent(AppConst.DPB_EVENT)
        intent.putExtra(key, value)
        broadcast.sendBroadcast(intent)
    }

    private fun broadcastEvent(characteristic: BluetoothGattCharacteristic?, action: String, state: Int) {
        val uuid = characteristic?.uuid.toString()
        val data = characteristic?.value
        var broadcast = LocalBroadcastManager.getInstance(this)
        val intent = Intent(AppConst.DPB_EVENT)
        intent.putExtra(BLEConst.UUID, uuid)
        intent.putExtra(BLEConst.VALUE, data)
        intent.putExtra(BLEConst.ACTION, action)
        intent.putExtra(BLEConst.STATE, state)
        broadcast.sendBroadcast(intent)
    }

    private fun logBleStatus(event: String) {
        val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss")
        val dateStr = dateFormat.format(System.currentTimeMillis())
        Firebase.logInfo(event, dateStr)
    }
}
