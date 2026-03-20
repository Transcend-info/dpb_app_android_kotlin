package com.transcend.bcr.home

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.Application
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.*
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.location.OnNmeaMessageListener
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiManager
import android.net.*
import android.net.wifi.WifiNetworkSpecifier
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.ActivityCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import com.transcend.bcr.*
import com.transcend.bcr.command.Command
import com.transcend.bcr.command.Firebase
import com.transcend.bcr.constant.AppConst.TAG
import com.transcend.bcr.data.MimeTypeMap
import com.transcend.bcr.home.TAG.EVENT
import com.transcend.bcr.preference.AppPref
import com.transcend.bcr.utils.NetworkUtils
import com.transcend.bcr.utils.PermissionUtils
import com.transcend.bcr.utils.SDKUtils
import kotlinx.coroutines.*
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.Dispatchers.Main
import com.transcend.bcr.utils.*
import org.apache.commons.io.FilenameUtils
import org.json.JSONObject
import java.io.*
import java.util.*
import kotlin.concurrent.fixedRateTimer
import android.content.IntentFilter
import android.net.wifi.SupplicantState
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PatternMatcher
import androidx.annotation.RequiresApi
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKeys
import com.transcend.bcr.constant.*
import androidx.lifecycle.LiveData


class MainViewModel(application: Application) : BaseViewModel(application) {
    private val context = application
    private val RMC_AVAILABLE = "A" // Gps info have been located.
    private val RMC_UNAVAILABLE = "V" // Gps info is locating.
    private var bluetoothService: BluetoothService? = null
    private var broadcastJob: Job = Job()
    private var isRecording = true
    /** Auto record link mode change together but fw wouldn't notify mode change have switched.*/
    private var isRecordMode = false
    private var isPasswordChanged = false
    var hasConnectedWifi = false

    var isLoading = MutableLiveData<Boolean>().apply { value = false }
    var isSavingFile = MutableLiveData<Boolean>().apply { value = false }
    var recordStatus = MutableLiveData<String>().apply { value = "" }
    var wrongPassword = SingleLiveEvent<Boolean>().apply { value = false }
    var DPB40GoSetting = MutableLiveData<Boolean>().apply { value = false }
    var isWait = MutableLiveData<Boolean>().apply { value = false }


    private var callback = DPBScanCallback()
    private var wifiTimer: Job = Job()

    private var gotoSettings = false
    private var connectAttempt = 0
    private var connectCallbackNum = 0
    private var passwordRetryTime = 0
    private var dpbEventReader: Timer? = null

    private var isRMCAvailable = false
    private var isGpsProvider = false
    private var locationUpdater: Timer? = null
    private var longitude = 0.0
    private var latitude = 0.0
    private var speed = 0f
    private var isStopUpload = false
    private var nearbyDeviceList = HashSet<String>()
    private var curPageID = 0
    private val _statusBarColorRes = MutableLiveData<Int>()
    val statusBarColorRes: LiveData<Int> = _statusBarColorRes

    private var hasSentFailInfo = false

    fun updateStatusBarColor(colorResId: Int) {
        _statusBarColorRes.value = colorResId
    }

    fun connectDPB(target: String, password: String): Boolean {
        Log.d(TAG, "connectDPB device: $target, password: $password")
        if (password == AppConst.EMPTY) {
            if (isBluetoothReady()) {
                isLoading.postValue(true)
                if (!hasConnectAttempt(Time.INTERVAL_MIN_CONNECT_ATTEMPT)) {
                    connectBluetoothDevice(target)
                    setLastConnectTime()
                }
            } else if (!isLocationEnabled()) {
                broadcastEvent(Event.LOCATION_NEED_ENABLE)
                return false
            } else {
                enableBLE()
                setupBleService()
                return false
            }
        } else {
            if (isWifiEnabled()) {
                isLoading.postValue(true)
                if (!hasConnectAttempt(Time.INTERVAL_MIN_CONNECT_ATTEMPT) && target != AppConst.EMPTY) {
                    hasConnectedWifi = false
                    try {
                        connectDPBWifi(target, password)
                        setLastConnectTime()
                    } catch (e: Exception) {
                        /** Handle IllegalArgumentException: passphrase not ASCII encodable */
                        directToSettings(target)
                    }
                } else {
                    isLoading.postValue(false)
                }
            } else {
                enableWiFi()
                return false
            }
        }
        return true
    }

    /** Bluetooth */
    private val bluetoothAdapter: BluetoothAdapter? by lazy(LazyThreadSafetyMode.NONE) {
        val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
        bluetoothManager.adapter
    }

    private var serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            var binder = service as BluetoothService.MyBinder
            bluetoothService = binder.getService()
            onBluetoothReady()
            addLog(EVENT, "Bluetooth ServiceConnected")
//            if(searchTag){
//                bluetoothService!!.bro()
//                searchTag = false
//            }
//            bluetoothService!!.bro()
        }

        override fun onServiceDisconnected(p0: ComponentName?) {

        }
    }

    private val bleDeviceScanReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context, intent: Intent) {
            if (BluetoothDevice.ACTION_FOUND == intent.action) {
                val device = intent.getParcelableExtra<BluetoothDevice>(BluetoothDevice.EXTRA_DEVICE)
                val rssi = intent.getShortExtra(BluetoothDevice.EXTRA_RSSI, Short.MIN_VALUE).toInt()
//                Log.d(TAG, "device: "+device?.name+ " rssi: "+rssi)
                if (SDKUtils.isOverS() && ActivityCompat.checkSelfPermission(
                        context,
                        Manifest.permission.BLUETOOTH_CONNECT
                    ) != PackageManager.PERMISSION_GRANTED
                ) {
                    return
                }
                if (device?.name?.contains(AppConst.DEVICE_NAME_PREFIX) == true) {
//                    Log.d(TAG, "device: "+device?.name+ " rssi: "+rssi)
                    if (rssi >= AppConst.DPB_AVAILABLE_RSSI) {
                        nearbyDeviceList.add(device.name)
                    } else if (rssi < AppConst.DPB_UNAVAILABLE_RSSI) {
                        nearbyDeviceList.remove(device.name)
                    }
                }
            }
        }
    }

    inner class DPBScanCallback: ScanCallback() {
        override fun onScanFailed(errorCode: Int) {
            super.onScanFailed(errorCode)
            isLoading.postValue(false)
        }

        override fun onScanResult(callbackType: Int, result: ScanResult?) {
            super.onScanResult(callbackType, result)
            if (SDKUtils.isOverS() && ActivityCompat.checkSelfPermission(
                    context,
                    Manifest.permission.BLUETOOTH_CONNECT
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                return
            }
            if (result?.device?.name != null) {
                val scanRecord = result.scanRecord?.bytes
                try {
                    scanRecord?.apply {
                        val deviceName = String(this)
                        if (deviceName.contains("_Acti")) {
                            Log.d(TAG, "device "+deviceName+ " "+result.device.address)
                            nearbyDeviceList.add(deviceName)
                            broadcastScanResult()
                            stopBluetoothScan()
                            connectBluetoothDevice(result.device.address)
                        }
                    }
                } catch (e: Exception) {}
            }
        }

        override fun onBatchScanResults(results: MutableList<ScanResult>?) {
            super.onBatchScanResults(results)
        }
    }

    private fun initBLEReceiver(gatt: BluetoothGatt?) {
        CommandManager.init(context, gatt)
    }

    fun setupBluetooth() {
        setupBleService()
    }

    private fun setupBleService() {
        if (!isBleEnabled()) {
            enableBLE()
        }
        if (bluetoothService == null) {
            val gattServiceIntent = Intent(context, BluetoothService::class.java)
            context.bindService(gattServiceIntent, serviceConnection, Context.BIND_AUTO_CREATE)
        }
    }

    fun startPairDPB() {
        startScanDevice()
    }

    private fun startScanDevice() {
        if (SDKUtils.isOverM() && isBluetoothReady()) {
            val settings = ScanSettings.Builder().setMatchMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build()
            if (SDKUtils.isOverS() && ActivityCompat.checkSelfPermission(
                    context,
                    Manifest.permission.BLUETOOTH_SCAN
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                return
            }
            nearbyDeviceList.clear()
            bluetoothAdapter?.bluetoothLeScanner?.startScan(null, settings, callback)
            addLog(EVENT, "Bluetooth start scan")
            viewModelScope.launch {
                delay(Time.TIMEOUT_BLUETOOTH_SCAN)
                broadcastEvent(Event.BLUETOOTH_STOP_SCAN)
                stopBluetoothScan()
            }
        } else {
            setupBleService()
        }
    }

    private fun stopBluetoothScan() {
        if (isBluetoothReady()) {
            addLog(EVENT, "Bluetooth stop scan")
            if (SDKUtils.isOverS() && ActivityCompat.checkSelfPermission(
                    context,
                    Manifest.permission.BLUETOOTH_SCAN
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                return
            }
            bluetoothAdapter?.bluetoothLeScanner?.stopScan(callback)
        }
    }

    fun startScanNearbyDevices(timeMillis: Long) {
        if (SDKUtils.isOverM()) {
            if (SDKUtils.isOverS() && !PermissionUtils.isBLEPermissionGranted(context)) {
                return
            }
            val filter = IntentFilter(BluetoothDevice.ACTION_FOUND)
            filter.addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
            context.registerReceiver(bleDeviceScanReceiver, filter)
            if (SDKUtils.isOverS() && ActivityCompat.checkSelfPermission(
                    context,
                    Manifest.permission.BLUETOOTH_SCAN
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                return
            }
            BluetoothAdapter.getDefaultAdapter()?.startDiscovery()
            viewModelScope.launch {
                delay(timeMillis)
                cancelScanNearbyDevices()
                broadcastScanResult()
            }
        }
    }

    private fun cancelScanNearbyDevices() {
        if (SDKUtils.isOverS() && !PermissionUtils.isBLEPermissionGranted(context)) {
            return
        }
        if (SDKUtils.isOverS() && ActivityCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_SCAN
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        BluetoothAdapter.getDefaultAdapter()?.cancelDiscovery()
        try {
            context.unregisterReceiver(bleDeviceScanReceiver)
        } catch (e: Exception) {}
    }
    var searchTag = false
    fun bro(){
        searchTag = true
        setupBleService()
    }

    private fun connectBluetoothDevice(deviceMacAddress: String) {
        if (deviceMacAddress != AppConst.EMPTY && isBluetoothReady()) {
            cancelScanNearbyDevices()
            val gatt = bluetoothService?.connect(deviceMacAddress)
            initBLEReceiver(gatt)
//            if (SDKUtils.isOver14()) {
//                gatt!!.requestMtu(241)
//            }
            tmpDPBInfo.macAddress = deviceMacAddress
            isLoading.postValue(false)
            addLog(EVENT, "Bluetooth connect $deviceMacAddress")
        } else if (!isBluetoothReady()) {
            setupBleService()
        }
    }

    fun isBluetoothReady(): Boolean {
        if (SDKUtils.isOverS() && !PermissionUtils.isBLEPermissionGranted(context)) {
            return false
        }
        return bluetoothService != null && isBleEnabled()
    }

    fun isBleEnabled(): Boolean {
        return bluetoothAdapter?.isEnabled == true
    }

    private fun isLocationEnabled(): Boolean {
        val locationManager = context?.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        return locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)
    }

    fun enableBLE() {
        if (SDKUtils.isOverS() && ActivityCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_CONNECT
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        if (SDKUtils.isOverT() && !isBleEnabled()) {
            broadcastEvent(Event.BLUETOOTH_NEED_ENABLE)
        }
        bluetoothAdapter?.enable()
    }

    private fun onBluetoothReady() {
        broadcastEvent(Event.BLUETOOTH_READY)
    }

    private fun broadcastScanResult() {
        val intent = Intent(AppConst.SCAN_RESULT)
        intent.putExtra(AppConst.VALUE, nearbyDeviceList.toString())
        LocalBroadcastManager.getInstance(context).sendBroadcast(intent)
        nearbyDeviceList.clear()
    }

    private fun registerWifiStateReceiver() {
        if (!SDKUtils.isOverT()) {
            val intentFilter = IntentFilter()
            intentFilter.addAction(WifiManager.SUPPLICANT_STATE_CHANGED_ACTION)
            context.registerReceiver(wifiStateReceiver, intentFilter)
        }
    }

    private fun unregisterWifiStateReceiver() {
        context.unregisterReceiver(wifiStateReceiver)
    }

    private var wifiStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(contxt: Context?, intent: Intent?) {
            val action = intent?.action
            if (action.equals(WifiManager.SUPPLICANT_STATE_CHANGED_ACTION)) {
                var state = intent?.getParcelableExtra<SupplicantState>(WifiManager.EXTRA_NEW_STATE)
                //Log.d(TAG, "state $state")
            }
            val state = intent?.getIntExtra(WifiManager.EXTRA_SUPPLICANT_ERROR, -1)
            if (state == WifiManager.ERROR_AUTHENTICATING) {
                onInvalidPassword()
                unregisterWifiStateReceiver()
            }
        }
    }
    private var currentNetworkCallback: ConnectivityManager.NetworkCallback? = null
    /** Wi-Fi */
    @SuppressLint("MissingPermission")
    private fun connectDPBWifi(ssid: String, password: String) {
        releaseNetworkCallback()

        Handler(Looper.getMainLooper()).postDelayed({
            registerWifiStateReceiver()

            addLog(EVENT, "Connect DPB Wifi: $ssid (Retry: $retryTime)")
            resetConnectCallback()
            addConnectAttempt()
            val deferred = CompletableDeferred<Boolean>()

            if (SDKUtils.isOverQ()) {
                val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
                val wifiManager = context.getSystemService(Context.WIFI_SERVICE) as WifiManager
                val scanResults = wifiManager.scanResults
                val targetResult = scanResults.find { it.SSID == ssid }

                val networkRequest = createNetworkRequest(ssid, password, targetResult?.BSSID)
                currentNetworkCallback = createNetworkCallback(cm, ssid, password, deferred)

                val timeout = if (DPBInfo.hasBluetooth) Time.TIMEOUT_WIFI_CONNECT else Time.TIMEOUT_DPB_NO_BLE_WIFI_CONNECT

                try {
                    cm.requestNetwork(networkRequest, currentNetworkCallback!!)
                } catch (e: Exception) {
                    Log.e(TAG, "Request network failed", e)
                    handleConnectionFailure(ssid, password)
                }
            }
        }, Time.WAIT_WIFI_ON)
    }
    @RequiresApi(Build.VERSION_CODES.Q)
    private fun createNetworkRequest(ssid: String, password: String, bssid: String?): NetworkRequest {
        val builder = WifiNetworkSpecifier.Builder()
            .setSsid(ssid)
            .setWpa2Passphrase(password)
        return NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .setNetworkSpecifier(builder.build())
            .build()
    }

    private fun createNetworkCallback(
        cm: ConnectivityManager,
        ssid: String,
        password: String,
        deferred: CompletableDeferred<Boolean>
    ): ConnectivityManager.NetworkCallback {
        return object : ConnectivityManager.NetworkCallback() {
            override fun onUnavailable() {
                Log.d(TAG, "Network unavailable")
                deferred.complete(false)
//                Handler(Looper.getMainLooper()).post {
//                    handleConnectionFailure(ssid, password)
//                }
                Handler(Looper.getMainLooper()).post {
                    // 在 Android 10+，不要自動 retry，直接結束 Loading 並提示使用者
                    handleUserCancelOrFailure()
                }
            }

            override fun onAvailable(network: Network) {
                Log.d(TAG, "Network available")
                Handler(Looper.getMainLooper()).post {
                    handleConnectionSuccess(cm, network, password, deferred)
                }
            }

            override fun onLost(network: Network) {
                super.onLost(network)
                Log.d(TAG, "Network lost (Device disconnected)")
                try {
                    cm.bindProcessToNetwork(null)
                } catch (e: Exception) { e.printStackTrace() }
            }
        }
    }
    private fun handleUserCancelOrFailure() {
        isLoading.postValue(false)
        releaseNetworkCallback()
        retryTime = 0
    }
    var retryTime = 0
    private fun handleConnectionFailure(ssid:String,password: String) {
        releaseNetworkCallback()
        addConnectCallback()

        if (!DPBInfo.hasBluetooth) {
            if (!isWrongPassword() || passwordRetryTime == AppConst.MAX_RETRY_PASSWORD_TIME) {
                directToSettings(DPBInfo.name)
                resetDPBInfo()
                sendFailConnectEvent()
                broadcastEvent(Event.CONNECT_FAIL)
                isLoading.postValue(false)
            }
        } else {
            if (SDKUtils.isOverT() && passwordRetryTime == 0) {
                if(retryTime <= 3) {
                    retryTime++
                    connectDPBWifi(ssid, password)
                }else{
                    isLoading.postValue(false)
                    onInvalidPassword()
                }
            } else if (!isWrongPassword() || isFailRetryConnect() ||
                (SDKUtils.isOverT() && passwordRetryTime == 1) ||
                passwordRetryTime == AppConst.MAX_RETRY_PASSWORD_TIME) {
                if(retryTime <= 3) {
                    retryTime++
                    connectDPBWifi(ssid, password)
                }else{
                    isLoading.postValue(false)
                    directToSettings(DPBInfo.name)
                }
            }
        }
    }

    private fun handleConnectionSuccess(
        cm: ConnectivityManager,
        network: Network,
        password: String,
        deferred: CompletableDeferred<Boolean>
    ) {
        addConnectCallback()
        val caps = cm.getNetworkCapabilities(network)
        val isWifi = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true

        if (isWifi) {
            cm.bindProcessToNetwork(network)
            deferred.complete(true)
            onWifiConnected()
            onCorrectPassword(password)
            updatePassword(DPBInfo)

            if (isReconnect()) {
                context?.apply {
                    AppPref.setAlwaysDirectToWiFiSettings(this, true)
                    Firebase.analyzeWifiConnect(this, Build.MANUFACTURER, Build.MODEL)
                }
            }
        } else {
            handleConnectionFailure(DPBInfo.password, password)
        }
    }

    private fun onWifiConnected() {
        resetConnectAttempt()
        if (!hasConnectedWifi) {
            val wifiManager = context.getSystemService(Context.WIFI_SERVICE) as WifiManager
            val wifiInfo = wifiManager.connectionInfo
            val frequency = wifiInfo.frequency
            val channel = convertFrequencyToChannel(frequency)
            val bundle = Bundle()
            bundle.putString(Firebase.KEY_WIFI_CHANNEL, channel.toString())
            Firebase.logEvent(context, Firebase.EVENT_WIFI_INFO, bundle)
            Log.d("KEY_WIFI_CHANNEL","="+channel)
            broadcastEvent(Event.WIFI_CONNECT)
            hasConnectedWifi = true
            isLoading.postValue(false)
        }
    }
    private fun releaseNetworkCallback() {
        currentNetworkCallback?.let { callback ->
            try {
                val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
                cm.unregisterNetworkCallback(callback)
                Log.d(TAG, "NetworkCallback unregistered")
            } catch (e: Exception) {
                // 忽略已經釋放過的錯誤
            }
        }
        currentNetworkCallback = null
    }

    fun convertFrequencyToChannel(freq: Int): Int {
        return when (freq) {
            in 2412..2472 -> (freq - 2407) / 5   // 2.4GHz 頻段
            2484 -> 14
            in 5170..5825 -> (freq - 5000) / 5   // 5GHz 頻段
            else -> -1
        }
    }
    private fun onInvalidPassword() {
        if (!hasConnectedWifi) {
            if (passwordRetryTime == 0 && !gotoSettings) {
                wrongPassword.postValue(true)
            }
            isPasswordChanged = true
            passwordRetryTime++
            Firebase.addInfo(Firebase.KEY_INVALID_PASSWORD, true)
        }
    }

    private fun onCorrectPassword(password: String) {
        DPBInfo.password = password
        wrongPassword.postValue(false)
        passwordRetryTime = 0
    }

    private fun isWrongPassword(): Boolean {
        return wrongPassword?.value == true
    }

    private fun updatePassword(deviceInfo: DeviceInfo) {
        if (isPasswordChanged) {
            context.apply {
                val deviceList = try {
                    JSONObject(AppPref.getConnectedHistory(this))
                } catch (e: Exception) {
                    JSONObject()
                }
                val newDeviceObj = JSONObject()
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
                    AppPref.setConnectedHistory(this, deviceList.toString())
                }
            }
            isPasswordChanged = false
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
    fun isWifiEnabled(): Boolean {
        val wifiManager = context.getSystemService(Context.WIFI_SERVICE) as WifiManager
        return wifiManager.isWifiEnabled
    }

    private fun enableWiFi() {
        val wifiManager = context.getSystemService(Context.WIFI_SERVICE) as WifiManager
        wifiManager.setWifiEnabled(true)
    }

    private fun addConnectAttempt() {
        connectAttempt++
    }

    private fun resetConnectAttempt() {
        connectAttempt = 0
    }

    private fun isFailRetryConnect(): Boolean {
        return connectAttempt > 1
    }

    private fun addConnectCallback() {
        connectCallbackNum++
    }

    private fun resetConnectCallback() {
        connectCallbackNum = 0
    }

    private fun directToSettings(ssid: String) {
        gotoSettings = true
        wrongPassword.postValue(false) // dismiss password dialog
        AppPref.setTemporarilyDirectToWiFiSettings(context, true)
        broadcastEvent(Event.GOTO_SYSTEM_WIFI, ssid)
    }

    fun setupSocket() {
        viewModelScope.launch(Dispatchers.IO) {
            val success = WifiSocket.setUpSockets()
            if (success) {
                Log.d(TAG, "setupSocket")
                broadcastEvent(AppConst.ACTION_SOCKET_CONNECTED)
            }
        }
        dpbEventReader = fixedRateTimer("socketEventReader", false, 1000, Time.INTERVAL_READ_SOCKET) {
            readSocketEvent()
            try {
                val eventSocket = WifiSocket.getEventSocket()
                if (eventSocket?.inetAddress?.isReachable(Time.TIMEOUT_SOCKET) == false && DPBInfo.isInit) {
                    dpbEventReader?.cancel()
                    broadcastEvent(AppConst.ACTION_SOCKET_DISCONNECTED)
                    broadcastEvent(Event.WIFI_DISCONNECT)
                }
            } catch (e: Exception) {}
        }
    }

    private fun readSocketEvent() {
        try {
            val eventSocket = WifiSocket.getEventSocket()
            eventSocket?.getInputStream()?.apply {
                receive(DataInputStream(this))
            }
        } catch (e: Exception) {}
    }

    @Throws(IOException::class)
    private fun receive(inputStream: InputStream) {
        val outputStream = ByteArrayOutputStream()
        val buffer = ByteArray(1024)
        val dis = DataInputStream(inputStream)
        while (inputStream.available() > 0 && dis.read(buffer) > -1) {
            outputStream.write(buffer)
        }
        val bytes: ByteArray = outputStream.toByteArray()
        val event = String(bytes).trim { it <= ' ' }
        receive(event)
    }

    private fun receive(event: String) {
        if (event.isEmpty()) {
            return
        }
        parse(event)
    }

    private fun parse(event: String) {
        val list = RegexUtils.stripHtmlTags(event)
        val bundles: List<EventBundle> = EventBundleUtils[list]
        for (bundle in bundles) {
            if (bundle.code == 10) {
                // WIFIAPP_RET_BATTERY_STATUS
                val batteryState= bundle.value
                broadcastEvent(Event.WIFI_SOCKET_BATTERY_STATUS,batteryState.toString())
            } else if(bundle.code == 8) {
                // WIFIAPP_RET_REC_STATUS
                val recordState= bundle.value
                broadcastEvent(Event.WIFI_SOCKET_REC_STATUS,recordState.toString())
            } else if(bundle.code == 9) {
                // WIFIAPP_RET_STORAGE_STATUS
                val storageState= bundle.value
                broadcastEvent(Event.WIFI_SOCKET_STORAGE_STATUS,storageState.toString())
            }
        }
    }

    fun openDPBWifi() {
        isLoading.postValue(true)
        if (hasMultiWifiChannel() && !NetworkUtils.is5GBandSupported(context)) {
            CommandManager.execute(Command.WIFI_BAND, Parameter.BAND_2POINT4_GHZ) { _, status ->
                if (status == State.SUCCESS) {
                    CommandManager.execute(Command.WIFI, Parameter.OPEN_WIFI) { value, status ->
                        Log.d(TAG, "openDPBWifi: $value")
                        if (status == State.SUCCESS) {
                            wifiTimer.cancel()
                        }
                    }
                } else {}
            }
        } else {
            if(DPBInfo.model!=Model.DPB5071&& DPBInfo.model!=Model.DPB5070){
                CommandManager.execute(Command.WIFI, Parameter.OPEN_WIFI) { value, status ->
                    Log.d(TAG, "openDPBWifi: $value")
                    if (status == State.SUCCESS) {
                        broadcastEvent(Event.WIFI_ON)
                        wifiTimer.cancel()
                    }
                }
            } else{
                CommandManager.execute2(Command.FA99, "0003101") { value, status ->
                    Log.d(TAG, "openDPBWifi: $value")
                    if (status == State.SUCCESS) {
                        wifiTimer.cancel()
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
                            Log.d(TAG, "openDPBWifi: $value")
                            isLoading.postValue(false)
                        }
                    } else {
                        broadcastEvent(Event.WIFI_ON)
                        Firebase.addInfo(Firebase.KEY_WIFI_OPEN, true)
                    }
                }
            }else{
                CommandManager.execute2(Command.FA99, "000210") { value, status ->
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
        CommandManager.execute2(Command.FA99) { value, status ->
            if (status == State.SUCCESS) {
                try {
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
                                        broadcastEvent(Event.WIFI_ON)
                                    }
                                }
                            }else{
                                broadcastEvent(Event.WIFI_ON)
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

    private fun isReconnect(): Boolean {
        if (connectCallbackNum >= 3) {
            return true
        }
        return false
    }

    fun setLastConnectTime() {
        val now = System.currentTimeMillis()
        AppPref.setLastConnectTime(context, now)
    }
    fun hasConnectAttempt(minInterval: Long): Boolean {
        val now = System.currentTimeMillis()
        return (now - AppPref.getLastConnectTime(context)) < minInterval
    }

    /** GPS */
    private val locationListener = object: LocationListener {
        override fun onLocationChanged(location: Location) {
            longitude = location.longitude
            latitude = location.latitude
            speed = location.speed
            if (getLocationData() != "null, null" && DPBInfo.name != AppConst.EMPTY) {
                AppPref.setLastLocation(context, DPBInfo.name, getLocationData())
                AppPref.setLastConnectTime(context, DPBInfo.name, System.currentTimeMillis())
            }
//            Log.d(TAG, "latitude $latitude, longitude $longitude, speed $speed")
        }

        override fun onProviderEnabled(provider: String) {}

        override fun onProviderDisabled(provider: String) {
            stopUpdateLocation()
        }

        override fun onFlushComplete(requestCode: Int) {}

        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
    }

    private val nmeaMessageListener = OnNmeaMessageListener { s: String, _: Long ->
        var status = s.split(",")
        isRMCAvailable = status.contains(RMC_AVAILABLE)
    }

    fun updateLocationForConnect() {
        locationUpdater = fixedRateTimer("locationUpdater", false, 0, Time.INTERVAL_UPDATE_GPS) {
            if(!isStopUpload){
                getGPSData()
                writeGPSData()

            }
        }
    }

    fun startUpdateLocation() {
        locationUpdater = fixedRateTimer("locationUpdater", false, 0, Time.INTERVAL_UPDATE_GPS) {
            if (isRecording&&!isStopUpload) {
                getGPSData()
                writeGPSData()
            }
        }
    }

    fun stopUpdateLocation() {
        val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        locationManager.removeUpdates(locationListener)
        stopWriteGPSData()
        if(locationUpdater!=null){
            locationUpdater?.cancel()
        }
        isStopUpload = true
    }

    fun recordLocation() {
        getGPSData()
    }

    private fun getGPSData() {
        if (ActivityCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED &&
            ActivityCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            return
        }
        val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        viewModelScope.launch(Main) {
            if (NetworkUtils.isOuterNetworkConnected(context)) {
                if (locationManager.allProviders.contains(LocationManager.NETWORK_PROVIDER)) {
                    locationManager.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 2000, 10f, locationListener)
                    isGpsProvider = false
                }
            } else if (SDKUtils.isOverN() && locationManager.allProviders.contains(LocationManager.GPS_PROVIDER)) {
                locationManager.addNmeaListener(nmeaMessageListener)
                locationManager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 2000, 10f, locationListener)
                isGpsProvider = true
            }
        }
    }
    var gpsData=""
    private fun writeGPSData() {
        val index1808P60FPS = "1"

         gpsData = if(tmpDPBInfo.productName==Model.DPB40){
            "$latitude@$longitude@$speed"
        }else{
            "$latitude;$longitude;$speed"
        }
        if (isGpsProvider && !isRMCAvailable) {
            stopWriteGPSData()
        } else if (DPBInfo.isInit) {
            if (curPageID == R.id.nav_liveview && DPBInfo.config.disableGPSin1080P60FPS) {
                if(DPBInfo.model==Model.DPB5071|| DPBInfo.model==Model.DPB5070){
                    writeFa99()
                }else{
                    CommandManager.execute(Command.RESOLUTION) { value, _ ->
                        if (value != index1808P60FPS && latitude != 0.0) {
                            CommandManager.execute(Command.GPS_DATA, gpsData) { _, status ->
                                Log.d(TAG, "WriteGPSData: "+LogUtils.getStatus(status))
                            }
                        }
                    }
                }
            } else if (latitude != 0.0) {
                if(DPBInfo.model==Model.DPB5071|| DPBInfo.model==Model.DPB5070){
                    CommandManager.execute2(Command.GPS_DATA, "00"+Integer.toHexString(gpsData.length)+gpsData) { _, status ->
                        Log.d(TAG, "WriteGPSData: "+LogUtils.getStatus(status))
                    }
                }else{
                    CommandManager.execute(Command.GPS_DATA, gpsData) { _, status ->
                        Log.d(TAG, "WriteGPSData: "+LogUtils.getStatus(status))
                    }
                }

            }
        }
    }

    private fun stopWriteGPSData() {
        viewModelScope.launch(IO) {
            if(tmpDPBInfo.productName==Model.DPB40){
//                val gpsData = "0000000000@0000000000@0000"
//                CommandManager.execute2(Command.GPS_DATA, "00"+Integer.toHexString(gpsData.length)+gpsData) { _, status ->
//                    Log.d(TAG, "WriteGPSData: "+LogUtils.getStatus(status))
//                }
            }else{
                CommandManager.execute(Command.GPS_DATA, Parameter.STOP_WRITE_GPS) { _, _ -> }
            }
        }
    }

    /** Record status control */
    private fun recordControl(id: Int) {
        viewModelScope.launch(IO) {
            when (id) {
                R.id.nav_home_wifi, R.id.nav_home_ble -> {
                    if(DPBInfo.isFullStorageOpenBrowser){
                        if(!DPBInfo.deleteFile){
                            DPBInfo.isFullStorageOpenBrowser = false
                            broadcastJob = viewModelScope.launch {
                                delay(DPBInfo.config.recordDelay)
                                broadcastEvent(Event.START_REC)
                                isLoading.postValue(false)
                            }
                        }else{
                            if(DPBInfo.model==Model.DPB5071|| DPBInfo.model==Model.DPB5070){
                                startRec()
                            }else{
                                DPBInfo.isFullStorageOpenBrowser = false
                                broadcastJob = viewModelScope.launch {
                                    delay(DPBInfo.config.recordDelay)
                                    broadcastEvent(Event.START_REC)
                                    isLoading.postValue(false)
                                }
                            }
                        }
                    }else{
                        startRec()
                    }
                }
                R.id.nav_liveview, R.id.nav_landliveview -> startRec()
                R.id.nav_browser -> {
//                    if(DPBInfo.isFullStorage && DPBInfo.pid!="5071"){
//                        isRecording = false
//                    }
                    if(DPBInfo.isFullStorage ){
                        if(DPBInfo.model==Model.DPB5071|| DPBInfo.model==Model.DPB5070){
                            isRecording = true
                            stopRec()
                        }else{
                            isRecording = false
                        }
                    } else{
                        if(DPBInfo.model==Model.DPB5071|| DPBInfo.model==Model.DPB5070){
                            DPB40GoSetting.postValue(true)
                        }
                        stopRec()
                    }
                }
                R.id.nav_settings ->{
                    if(DPBInfo.model==Model.DPB5071|| DPBInfo.model==Model.DPB5070){
                        DPB40GoSetting.postValue(true)
                    }
                    stopRec()
                }
                else -> { }
            }
        }
    }

    private suspend fun startRec() = withContext(CoroutineScope(IO).coroutineContext) {
        if (!isRecording && DPBInfo.isInit) {
            isLoading.postValue(true)
            recordStatus.postValue(context.getString(R.string.start_recording))
            if(DPBInfo.model!=Model.DPB5071&& DPBInfo.model!=Model.DPB5070){
                CommandManager.execute(Command.RECORDING_MODE, Parameter.START_REC) { _, status ->
                    if (status == State.SUCCESS) {
                        isRecording = true
                        broadcastJob = viewModelScope.launch {
                            delay(DPBInfo.config.recordDelay)
                            broadcastEvent(Event.START_REC)
                            isLoading.postValue(false)
                        }
                    } else if (status == State.SOCKET_TIMEOUT) {
                        broadcastEvent(Event.BACK_HOME)
                    } else {
                        CommandManager.execute(Command.RECORDING_MODE) { value, status ->
                            /** Already in recording state, therefore no BLE notification */
                            if (status == State.SUCCESS && value == State.RECORD_MODE_START_RECORD) {
                                isRecording = true
                                broadcastEvent(Event.START_REC)
                                isLoading.postValue(false)
                            } else {
                                /** Fail to get recording state, retry again*/
                                viewModelScope.launch(IO) {
                                    delay(Time.DELAY_RETRY_GET_RECORD_STATUS)
                                    CommandManager.execute(Command.RECORDING_MODE) { value, status ->
                                        /** Fixme: sometimes fail to get recording state, but other commands still work
                                         * Therefore, send record event to prevent homepage UI keep loading */
                                        isRecording = true
                                        broadcastEvent(Event.START_REC)
                                        isLoading.postValue(false)
                                    }
                                }
                            }
                        }
                    }
                }
            }else{
                isRecording = true
                writeFa992("00030E1")
            }

            addLog(EVENT, "Start Record")
        } else {
            broadcastJob = viewModelScope.launch {
                /** DPB already in record state, send start REC event after delay */
                delay(Time.DELAY_WAIT_NEXT_FRAGMENT_SHOW)
                broadcastEvent(Event.START_REC)
                isLoading.postValue(false)
            }
        }
    }
    var responseReceived = false

    private suspend fun stopRec() = withContext(CoroutineScope(IO).coroutineContext) {
        if (isRecording&&(!DPBInfo.isFullStorage||DPBInfo.model==Model.DPB5071|| DPBInfo.model==Model.DPB5070)&&DPBInfo.model!=Model.DPB10C&&DPBInfo.model!=Model.DPB10D) {
            isLoading.postValue(true)
            recordStatus.postValue(context.getString(R.string.stop_recording))
            if (DPBInfo.hasBluetooth && isRecordMode) {
                isSavingFile.postValue(true)
                if(DPBInfo.model!=Model.DPB5071&& DPBInfo.model!=Model.DPB5070){
                        CommandManager.execute(Command.RECORDING_MODE, Parameter.STOP_REC) { value, err ->
                            if(value=="1"){
                                doStop()
                            }else{
                                responseReceived = true
                                isSavingFile.postValue(false)
                                Log.d(TAG, "[Stop Rec] response: ${LogUtils.getStatus(value)}")
                                isRecording = false
                                broadcastJob = viewModelScope.launch {
                                    delay(DPBInfo.config.recordDelay)
                                    broadcastEvent(Event.STOP_REC)
                                    isLoading.postValue(false)
                                    addLog(EVENT, "Stop Record")
                                }
                            }
                            }
                }else{
                    isRecording = false
                    writeFa992("00030E0")
                }
            }else if(DPBInfo.model==Model.DPB52||DPBInfo.model==Model.DPB20) {
                isSavingFile.postValue(true)
                        CommandManager.execute(Command.RECORDING_MODE, Parameter.STOP_REC) { value, err ->
                            Log.d(TAG, "[Stop Rec] response: ${LogUtils.getStatus(value)}")
                            isRecording = false
                            broadcastJob = viewModelScope.launch {
                                delay(DPBInfo.config.recordDelay)
                                broadcastEvent(Event.STOP_REC)
                                isLoading.postValue(false)
                                isSavingFile.postValue(false)
                                addLog(EVENT, "Stop Record")
                            }
                        }

            }else {
                if(DPBInfo.model!=Model.DPB5071&& DPBInfo.model!=Model.DPB5070){
                    CommandManager.execute(Command.RECORDING_MODE, Parameter.STOP_REC) { value, err ->
                       if(value==Parameter.STOP_REC){
                           Log.d(TAG, "[Stop Rec] response: ${LogUtils.getStatus(value)}")
                           isRecording = false
                           broadcastJob = viewModelScope.launch {
                               delay(DPBInfo.config.recordDelay)
                               broadcastEvent(Event.STOP_REC)
                               isLoading.postValue(false)
                               addLog(EVENT, "Stop Record")
                           }
                       }else{
                           isLoading.postValue(false)
                           broadcastEvent(Event.BACK_HOME)
                       }
                    }
                }else{
                    isRecording = false
                    writeFa992("00030E0")
                }
            }
        } else {
              isRecording=false
            broadcastJob = viewModelScope.launch {
                /** DPB already in stop record state, send stop REC event after delay */
                delay(Time.DELAY_WAIT_NEXT_FRAGMENT_SHOW)
                broadcastEvent(Event.STOP_REC)
                isLoading.postValue(false)
            }
        }
    }
    private var stopTime = 0
    private fun doStop(){
        stopTime+=1
        CommandManager.execute(Command.RECORDING_MODE, Parameter.STOP_REC) { value, err ->
            if(value==Parameter.STOP_REC){
                Log.d(TAG, "[Stop Rec] response: ${LogUtils.getStatus(value)}")
                isRecording = false
                broadcastJob = viewModelScope.launch {
                    delay(DPBInfo.config.recordDelay)
                    broadcastEvent(Event.STOP_REC)
                    isLoading.postValue(false)
                    addLog(EVENT, "Stop Record")
                }
            }else{
                if(stopTime>5){
                    isLoading.postValue(false)
                    broadcastEvent(Event.BACK_HOME)
                }else{
                    doStop()
                }
            }
        }
    }

    private fun writeFa99() {
        CommandManager.execute2(Command.FA99,"000201") { value, status ->
            if (status == State.SUCCESS) {
                readFa99()
            }else{
                Log.d(TAG, "RESOLUTION: $value")
            }
        }
    }

    private fun readFa99(){
        CommandManager.execute2(Command.FA99) { value, status ->
            if (status == State.SUCCESS) {
               if(value.substring(6,7)!="0"){
                   CommandManager.execute2(Command.GPS_DATA, "00"+Integer.toHexString(gpsData.length)+gpsData) { _, status ->
                       Log.d(TAG, "WriteGPSData: "+LogUtils.getStatus(status))
                   }
               }
            }else{
                Log.d(TAG, "RESOLUTION: $value")
            }
        }
    }
    private fun writeFa992(data:String,retryCount: Int = 0) {
        val MAX_RETRY = 3
        CommandManager.execute2(Command.FA99,data) { value, status ->
            if (status == State.SUCCESS) {
                isSavingFile.postValue(false)
                broadcastJob = viewModelScope.launch {
                    delay(DPBInfo.config.recordDelay)
                    if(data.last().toString()=="0"){
                        broadcastEvent(Event.STOP_REC)
                    }else{
                        broadcastEvent(Event.START_REC)
                    }
                    isLoading.postValue(false)
                    addLog(EVENT, "Stop Record")
                }
            }else{
                if (retryCount < MAX_RETRY) {
                    Log.w("writeFa992", "Failed. Retrying... ($retryCount/$MAX_RETRY)")

                    viewModelScope.launch {
                        delay(1000) // 延遲 1 秒
                        if (data.last().toString() == "0") {
                            writeFa992("00030E0", retryCount + 1)
                        } else {
                            writeFa992("00030E1", retryCount + 1)
                        }
                    }
                } else {
                    Log.e("writeFa992", "Max retries reached. Giving up.")
                    isLoading.postValue(false)
                }
            }
        }
    }
    private fun writeFa992(data:String) {
        CommandManager.execute2(Command.FA99,data) { value, status ->
            if (status == State.SUCCESS) {
                isSavingFile.postValue(false)
                broadcastJob = viewModelScope.launch {
                    delay(DPBInfo.config.recordDelay)
                    if(data.last().toString()=="0"){
                        broadcastEvent(Event.STOP_REC)
                    }else{
                        broadcastEvent(Event.START_REC)
                    }
                    isLoading.postValue(false)
                    addLog(EVENT, "Stop Record")
                }
            }else{
                Log.w("writeFa992", "Command failed, retrying in 1 sec...")

                viewModelScope.launch {
                    delay(1000)

                    if (data.last().toString() == "0") {
                        writeFa992("00030E0")
                    } else {
                        writeFa992("00030E1")
                    }
                }
            }
        }
    }

    fun onModeChange(status: String) {
        isRecordMode = (status == State.MODE_CHANGE_RECORD)
    }

    fun onDestinationChanged(id: Int) {
        logUsage(id)
        recordControl(id)
        cancelScanNearbyDevices()
        curPageID = id
    }

    private fun logUsage(id: Int) {
        /**Record user activity to check whether to pop rating view*/
        when (id) {
            R.id.nav_player           -> AppPref.setTimesEnterInPlayer(context, 1)
            R.id.nav_liveview         -> AppPref.setTimesEnterInLiveView(context, 1)
            else                      -> {}
        }
    }

    private fun broadcastEvent(event: String, value: String = "") {
        var broadcast = LocalBroadcastManager.getInstance(context)
        val intent = Intent(AppConst.DPB_EVENT)
        intent.putExtra(AppConst.EVENT, event)
        intent.putExtra(AppConst.VALUE, value)
        broadcast.sendBroadcast(intent)
    }


    /** File share */
    fun share(activity: Activity, path: String) {
        val uri = createUri(path)
        if (uri != null) {
            val type = if (FileUtils.useMediaStoreAPI(context)) {
                if (path.contains("video")) "video/mp4" else "image/jpeg"
            } else {
                getMimeType(path)
            }
            if (type != null) {
                setShareIntent(activity, uri, path, type)
            }
            val bundle = Bundle()
            bundle.putInt(Firebase.KEY_FEATURE_SHARE, 1)
            Firebase.logEvent(context, Firebase.EVENT_FEATURE, bundle)
        }
    }

    private fun createUri(path: String): Uri? {
        return try {
            Uri.parse(path)
        } catch (e: Exception) {
            null
        }
    }

    private fun setShareIntent(
        activity: Activity,
        fileUri: Uri,
        filePath: String,
        mimeType: String
    ) {
        val RESULT_SHARE = 0
        val intent = initShareIntentOverN(activity, filePath, fileUri, mimeType)
        activity.startActivityForResult(intent, RESULT_SHARE)
    }

    private fun getMimeType(path: String?): String? {
        val ext = FilenameUtils.getExtension(path)
        return if (ext != null) {
            MimeTypeMap().getSingleton()?.getMimeTypeFromExtension(ext.lowercase())
        } else null
    }

    private fun initShareIntentOverN(
        activity: Activity,
        path: String,
        uri: Uri,
        mimeType: String
    ): Intent {
        val intent = Intent(Intent.ACTION_SEND)
        if (FileUtils.useMediaStoreAPI(context)) {
            intent.putExtra(Intent.EXTRA_STREAM, uri)
        } else {
            intent.putExtra(
                Intent.EXTRA_STREAM,
                FileProvider.getUriForFile(
                    activity,
                    BuildConfig.APPLICATION_ID + ".fileprovider",
                    File(path)
                )
            )
        }
        intent.type = mimeType
        intent.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        return intent
    }

    fun onWritePermissionGranted() {
        broadcastEvent(Event.PERMISSION_GRANTED_STORAGE)
    }

    private fun resetDPBInfo() {
        DPBInfo = DeviceInfo(AppConst.EMPTY)
        DPBInfo.isInit = false
    }

    fun sendFailConnectEvent() {
        if (!hasSentFailInfo) {
            Firebase.addInfo(Firebase.KEY_SSID, NetworkUtils.getWifiSSID(context))
            val bundle = Bundle()
            bundle.putString(Firebase.KEY_FAIL_FLOW, Firebase.getInfo())
            Firebase.logEvent(context, Firebase.EVENT_LAUNCH_FAIL, bundle)
            hasSentFailInfo = true
        }
    }

    fun setLastLocation() {
        if (getLocationData() != "null, null" && DPBInfo.name != AppConst.EMPTY) {
            AppPref.setLastLocation(context, DPBInfo.name, getLocationData())
            AppPref.setLastConnectTime(context, DPBInfo.name, System.currentTimeMillis())
        }
    }

    private fun getLocationData(): String {
        if ("$latitude, $longitude" != AppConst.INIT_LOCATION) {
            return "$latitude, $longitude"
        } else {
            val locationManager = context?.getSystemService(Context.LOCATION_SERVICE) as LocationManager
            if (ActivityCompat.checkSelfPermission(
                    context!!,
                    Manifest.permission.ACCESS_FINE_LOCATION
                ) != PackageManager.PERMISSION_GRANTED && ActivityCompat.checkSelfPermission(
                    context!!,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                return AppConst.INIT_LOCATION
            }
            val location = locationManager.getLastKnownLocation(LocationManager.PASSIVE_PROVIDER)
            return "${location?.latitude}, ${location?.longitude}"
        }
    }

    fun hasDpbLocationInfo(): Boolean {
        var count = 0
        var list = AppPref.getConnectedHistory(context)
        try {
            var deviceList = JSONObject(list)
            deviceList.keys().forEach { key ->
                var deviceObj = deviceList.get(key) as JSONObject
                val name = deviceObj.getString(AppConst.TAG_DPB_WIFI_SSID)
                if (AppPref.getLastLocation(context, name) != AppConst.INIT_LOCATION) {
                    count++
                }
            }
        } catch (e: Exception) {}
        return count > 0
    }
}
