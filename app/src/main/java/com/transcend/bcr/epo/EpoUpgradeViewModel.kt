package com.transcend.bcr.epo


import android.annotation.SuppressLint
import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.*
import android.net.wifi.SupplicantState
import android.net.wifi.WifiManager
import android.net.wifi.WifiNetworkSpecifier
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import com.transcend.bcr.CommandManager
import com.transcend.bcr.DeviceInfo
import com.transcend.bcr.R
import com.transcend.bcr.SingleLiveEvent
import com.transcend.bcr.command.Command
import com.transcend.bcr.command.Firebase
import com.transcend.bcr.constant.*
import com.transcend.bcr.home.DPBInfo
import com.transcend.bcr.home.TAG.EVENT
import com.transcend.bcr.preference.AppPref
import com.transcend.bcr.utils.*
import kotlinx.coroutines.*
import org.json.JSONObject
import java.io.*
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.Charset

class EpoUpgradeViewModel(application: Application) : AndroidViewModel(application) {
    private val TAG = "FirmwareUpgrade"
    private val UPGRADE_CMD = "3027"
    private val BUFFER = 4096
    private val BOUNDARY = "*****"
    private val HYPHENS = "--"
    private val CRLF = "\r\n"
    private val UTF_8 = Charset.forName("UTF-8")

    private val context = application

    var isUpgrading = MutableLiveData<Boolean>().apply { value = false }
    var isUpgradeDone = MutableLiveData<Boolean>().apply { value = false }
    var isUpgradeFail = MutableLiveData<Boolean>().apply { value = false }
    var isLoading = MutableLiveData<Boolean>().apply { value = false }
    var isDPBWifiOn = MutableLiveData<Boolean>().apply { value = false }
    var startCheckUpgrade = MutableLiveData<Boolean>().apply { value = false }
    var isConnectFail = MutableLiveData<Boolean>().apply { value = false }
    var hintText = MutableLiveData<String>().apply { value = AppConst.EMPTY }
    var isDisconnect = false
    var isFailed = MutableLiveData<Boolean>().apply { value = false }

    private var countDownTimer = Runnable {
        onUpgradeSuccess()
    }

    private var wifiTimer: Job = Job()

    /** Wi-Fi */
//    @kotlin.jvm.Throws(Exception::class)
//    fun connectDPBWifi(ssid: String, password: String){
//        Log.d(TAG, "Connect ssid:$ssid password:$password")
//        if (SDKUtils.isOverT()) {
//            isLoading.postValue(true)
//        }
//        var deferred = CompletableDeferred<Boolean>()
//        if (SDKUtils.isOverQ()) {
//            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
//            val networkRequest = NetworkRequest.Builder()
//                .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
//                .setNetworkSpecifier(
//                    WifiNetworkSpecifier.Builder()
//                        .setSsid(ssid)
//                        .setWpa2Passphrase(password)
//                        .build()
//                )
//                .build()
//
//            var networkCallback = object: ConnectivityManager.NetworkCallback() {
//                override fun onUnavailable() {
//                    Log.d(TAG, "Network unavailable")
//                    deferred.complete(false)
//                    isLoading.postValue(false)
//                    isConnectFail.postValue(true)
//                }
//
//                override fun onAvailable(network: Network) {
//                    Log.d(TAG, "Network available")
//                    for (network in cm.allNetworks) {
//                        if (cm.getNetworkCapabilities(network)?.hasTransport(
//                                NetworkCapabilities.TRANSPORT_WIFI) == true) {
//                            cm.bindProcessToNetwork(network)
//                            deferred.complete(true)
//                            if (isWifiConnected()) {
//                                broadcastEvent(Event.WIFI_CONNECT)
//                                isLoading.postValue(false)
//                            }
//                        }
//                    }
//                }
//            }
//            cm.requestNetwork(networkRequest, networkCallback, Time.TIMEOUT_WIFI_CONNECT)
//        }
//    }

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
//                onInvalidPassword()
                unregisterWifiStateReceiver()
            }
        }
    }
    private var currentNetworkCallback: ConnectivityManager.NetworkCallback? = null
    /** Wi-Fi */
    @SuppressLint("MissingPermission")
    fun connectDPBWifi(ssid: String, password: String) {
        releaseNetworkCallback()

        Handler(Looper.getMainLooper()).postDelayed({
            registerWifiStateReceiver()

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
                    cm.requestNetwork(networkRequest, currentNetworkCallback!!, timeout)
                } catch (e: Exception) {
                    Log.e(AppConst.TAG, "Request network failed", e)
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
                Log.d(AppConst.TAG, "Network unavailable")
                deferred.complete(false)
                Handler(Looper.getMainLooper()).post {
                    handleConnectionFailure(ssid, password)
                }
            }

            override fun onAvailable(network: Network) {
                Log.d(AppConst.TAG, "Network available")
                Handler(Looper.getMainLooper()).post {
                    handleConnectionSuccess(cm, network, password, deferred)
                }
            }

            override fun onLost(network: Network) {
                super.onLost(network)
                Log.d(AppConst.TAG, "Network lost (Device disconnected)")
                try {
                    cm.bindProcessToNetwork(null)
                } catch (e: Exception) { e.printStackTrace() }
            }
        }
    }
    private fun registerWifiStateReceiver() {
        if (!SDKUtils.isOverT()) {
            val intentFilter = IntentFilter()
            intentFilter.addAction(WifiManager.SUPPLICANT_STATE_CHANGED_ACTION)
            ContextCompat.registerReceiver(
                context,
                wifiStateReceiver,
                intentFilter,
                ContextCompat.RECEIVER_EXPORTED
            )
        }
    }
    var retryTime = 0
    private fun handleConnectionFailure(ssid:String,password: String) {
        releaseNetworkCallback()
        addConnectCallback()

        if (!DPBInfo.hasBluetooth) {
            if (!isWrongPassword() || passwordRetryTime == AppConst.MAX_RETRY_PASSWORD_TIME) {
                directToSettings(DPBInfo.name)
//                resetDPBInfo()
//                sendFailConnectEvent()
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
//                    onInvalidPassword()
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
//            updatePassword(DPBInfo)

//            if (isReconnect()) {
//                context?.apply {
//                    AppPref.setAlwaysDirectToWiFiSettings(this, true)
//                    Firebase.analyzeWifiConnect(this, Build.MANUFACTURER, Build.MODEL)
//                }
//            }
        } else {
            handleConnectionFailure(DPBInfo.password, password)
        }
    }

    private fun releaseNetworkCallback() {
        currentNetworkCallback?.let { callback ->
            try {
                val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
                cm.unregisterNetworkCallback(callback)
                Log.d(AppConst.TAG, "NetworkCallback unregistered")
            } catch (e: Exception) {
                // 忽略已經釋放過的錯誤
            }
        }
        currentNetworkCallback = null
    }
    private var connectAttempt = 0
    private var connectCallbackNum = 0
    private var passwordRetryTime = 0
    var wrongPassword = SingleLiveEvent<Boolean>().apply { value = false }

    private fun isFailRetryConnect(): Boolean {
        return connectAttempt > 1
    }

    private fun addConnectCallback() {
        connectCallbackNum++
    }

    private fun resetConnectCallback() {
        connectCallbackNum = 0
    }
    private fun addConnectAttempt() {
        connectAttempt++
    }
    fun onDisconnected() {
        isDisconnect = true
    }
    private fun resetConnectAttempt() {
        connectAttempt = 0
    }
    private fun onCorrectPassword(password: String) {
        DPBInfo.password = password
        wrongPassword.postValue(false)
        passwordRetryTime = 0
    }
    private fun isWrongPassword(): Boolean {
        return wrongPassword?.value == true
    }
    private fun onWifiConnected() {
        resetConnectAttempt()
//        if (!hasConnectedWifi) {
//            val wifiManager = context.getSystemService(Context.WIFI_SERVICE) as WifiManager
//            val wifiInfo = wifiManager.connectionInfo
//            val frequency = wifiInfo.frequency
//            val channel = convertFrequencyToChannel(frequency)
//            val bundle = Bundle()
//            bundle.putString(Firebase.KEY_WIFI_CHANNEL, channel.toString())
//            Firebase.logEvent(context, Firebase.EVENT_WIFI_INFO, bundle)
//            Log.d("KEY_WIFI_CHANNEL","="+channel)
            broadcastEvent(Event.WIFI_CONNECT)
//            hasConnectedWifi = true
//            isLoading.postValue(false)
//        }
    }
    private fun directToSettings(ssid: String) {
//        gotoSettings = true
        wrongPassword.postValue(false) // dismiss password dialog
        AppPref.setTemporarilyDirectToWiFiSettings(context, true)
        broadcastEvent(Event.GOTO_SYSTEM_WIFI, ssid)
    }


    fun downloadEPO():Boolean{

         var downloadFailed = false
         for(i in 1 until 11){
             if(!uploadEpo("/EPO_GPS_3_$i.DAT")){
                 downloadFailed = true
                 }
         }
         isUpgrading.postValue(false)
         isUpgradeDone.postValue(true)
         updateEpoState(DPBInfo,Time.NEXT_DAY_EPO_UPGRADE)
        isLoading.postValue(false)
         if(downloadFailed){
             isFailed.postValue(true)
             logEvent(false)
         }else{
             isFailed.postValue(false)
             logEvent(true)
         }

         return true
     }
     fun updateEpoState(deviceInfo: DeviceInfo,timeState:Long) {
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
        newDeviceObj.put(AppConst.TAG_EPO_UPGRADE_TIME, setDelayUpgradeEpo(timeState))
        val key = "${deviceInfo.model}/${deviceInfo.name}"
        deviceList.put(key, newDeviceObj)
        if (deviceInfo.name != AppConst.EMPTY) {
            AppPref.setConnectedHistory(context, deviceList.toString())
        }

    }

    fun prepareUpgrade() {
        isLoading.postValue(true)
        viewModelScope.launch(Dispatchers.IO) {
            downloadEPO()
        }
    }

    fun setDelayUpgradeEpo(hoursLater: Long) :Long{
        val now = System.currentTimeMillis()
        val timeLater: Long
        val ms = hoursLater * 60 * 60 * 1000.toLong()
        timeLater = now + ms
        return timeLater
    }

    private fun uploadEpo(model: String): Boolean {
        return try {
            val ip = AppConst.IP
            val path = "/SYSTEM/"
            val task = "http://$ip$path"
            var response = uploadEpo(context, task, context.cacheDir.path+model)
            Log.d(TAG, "UploadEpo response $response")
            isUploadSuccess(response)
        } catch (e: Exception) {
            Log.d(TAG, "UploadEpo $e")
            false
        }
    }

    @Throws(IOException::class)
    fun uploadEpo(context: Context, task: String, path: String): String? {
        val resolver = context.contentResolver
        val file  = File(path)
        var connection = newHttpURLConnection(task)
        connection.connect()
        var dos = DataOutputStream(connection.outputStream)
        dos.writeBytes(HYPHENS + BOUNDARY + CRLF)
        dos.writeBytes(contentDisposition(path) + CRLF)
        dos.writeBytes(contentType(path) + CRLF)
        dos.writeBytes(CRLF)
        var inputStream = resolver.openInputStream(file.toUri())
        var length = 0
        val buffer = ByteArray(BUFFER)
        while (hasBuffer(inputStream?.read(buffer).also {
                if (it != null) {
                    length = it
                }
            }!!)) {
            dos.write(buffer, 0, length)
        }
        dos.writeBytes(CRLF)
        dos.writeBytes(HYPHENS + BOUNDARY + HYPHENS)
        if (isHttpOK(connection)) {
            var reader = newBufferedReader(connection)
            val buf = StringBuilder()
            var data: String?
            while (hasLine(reader.readLine().also { data = it })) {
                buf.append(data)
                if (data?.contains("</Function>") == true) {
                    break
                }
            }
            return buf.toString()
        }
        return ""
    }

    @Throws(IOException::class)
    private fun newHttpURLConnection(task: String): HttpURLConnection {
        val TIMEOUT = 5 * 1000
        val url = URL(task)
        val conn = url.openConnection() as HttpURLConnection
        conn.readTimeout = TIMEOUT
        conn.connectTimeout = TIMEOUT
        conn.requestMethod = "POST"
        conn.useCaches = false
        conn.doInput = true
        conn.doOutput = true
        conn.setRequestProperty("Connection", "Keep-Alive")
        conn.setRequestProperty("Content-Type", "multipart/form-data; boundary=$BOUNDARY")
        return conn
    }

    private fun contentDisposition(path: String): String {
        val title = PathUtils.getTitle(path)
        val name = PathUtils.getName(path)
        return "Content-Disposition: form-data; name=\"$title\"; filename=\"$name\""
    }

    private fun contentType(path: String): String {
        return "Content-Type: null"
    }

    @Throws(IOException::class)
    private fun newBufferedReader(conn: HttpURLConnection): BufferedReader {
        val inputStream = conn.inputStream
        val isr = InputStreamReader(inputStream, UTF_8)
        return BufferedReader(isr)
    }

    @Throws(IOException::class)
    private fun isHttpOK(conn: HttpURLConnection): Boolean {
        return conn.responseCode == HttpURLConnection.HTTP_OK
    }

    private fun hasBuffer(length: Int): Boolean {
        return length > 0
    }

    private fun hasLine(s: String): Boolean {
        return !isEmpty(s)
    }

    private fun isEmpty(s: String?): Boolean {
        return null == s || s.isEmpty()
    }

    private fun isUploadSuccess(response: String?): Boolean {
        return response?.contains(UPGRADE_CMD) == true && response.contains(State.COMMAND_SUCCESS)
    }

    private fun onUpgradeSuccess() {
        isUpgrading.postValue(false)
        isUpgradeDone.postValue(true)
    }

    fun isWifiConnected(): Boolean {
        val info = (context.getSystemService(Context.WIFI_SERVICE) as WifiManager).connectionInfo
        return DPBInfo.name == info.ssid.replace("\"", "")
    }

    fun openDPBWifi() {
        isLoading.postValue(true)

        if (shouldForce2Ghz()) {
            handleWifiBandCheck()
        } else {
            executeOpenWifi()
        }

        setWifiNotifyTimeout()
    }

    private fun shouldForce2Ghz(): Boolean {
        return hasMultiWifiChannel() && !NetworkUtils.is5GBandSupported(context)
    }

    private fun handleWifiBandCheck() {
        CommandManager.execute(Command.WIFI_BAND, Parameter.BAND_2POINT4_GHZ) { _, status ->
            if (status == State.SUCCESS) {
                executeOpenWifi()
            } else if (status == State.FAIL) {
                Log.d(TAG, "openDPBWifi Failed")
            }
        }
    }

    private fun executeOpenWifi() {
        if (isDp507x()) {
            CommandManager.execute2(Command.FA99, "0003101") { value, _ ->
                Log.d(TAG, "openDPBWifi: $value")
                wifiTimer.cancel()
            }
        } else {
            CommandManager.execute(Command.WIFI, Parameter.OPEN_WIFI) { value, _ ->
                Log.d(TAG, "openDPBWifi: $value")
                wifiTimer.cancel()
            }
        }
    }

    private fun isDp507x(): Boolean {
        return DPBInfo.model == Model.DPB5071 || DPBInfo.model == Model.DPB5070
    }

    private fun setWifiNotifyTimeout() {
        wifiTimer = viewModelScope.launch {
            delay(Time.TIMEOUT_WAIT_WIFI_NOTIFY)
            if(DPBInfo.model==Model.DPB5071|| DPBInfo.model==Model.DPB5070){
                CommandManager.execute2(Command.FA99, "000210") { value, status ->
                    Log.d(TAG, "openDPBWifi: $value")
                    isDPBWifiOn.postValue(true)
                }
            }else{
                CommandManager.execute(Command.WIFI) { value, _ ->
                    Log.d(TAG, "Wifi status: $value")
                    if (value != State.WIFI_OFF) {
                        isDPBWifiOn.postValue(true)
                    }
                }
            }
        }
    }

    private fun hasMultiWifiChannel(): Boolean {
        return DPBInfo.config.hasMultiWifiChannel
    }

    private fun broadcastEvent(event: String, value: String = "") {
        var broadcast = LocalBroadcastManager.getInstance(context)
        val intent = Intent(AppConst.DPB_EVENT)
        intent.putExtra(AppConst.EVENT, event)
        intent.putExtra(AppConst.VALUE, value)
        broadcast.sendBroadcast(intent)
    }

    private fun logEvent(result:Boolean){
        val bundle = Bundle()
        bundle.putBoolean(Firebase.KEY_EPO_UPDATE, result)
        Firebase.logEvent(context, Firebase.EVENT_EPO_INFO, bundle)
    }
}