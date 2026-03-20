package com.transcend.bcr.setup

import android.Manifest
import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.ScanResult
import android.net.wifi.WifiManager
import android.net.wifi.WifiNetworkSpecifier
import android.os.Build
import android.util.Log
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.lifecycle.*
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import com.transcend.bcr.command.Firebase
import com.transcend.bcr.constant.AppConst
import com.transcend.bcr.constant.Event
import com.transcend.bcr.home.DPBInfo
import com.transcend.bcr.preference.AppPref
import com.transcend.bcr.utils.NetworkUtils
import com.transcend.bcr.utils.SDKUtils
import kotlinx.coroutines.CompletableDeferred

class WifiListViewModel(application: Application) : AndroidViewModel(application) {
    private val TAG = "DPB_LOG"
    private val context = application

    var isScanning = MutableLiveData<Boolean>().apply { value = false }
    var wifiList = MutableLiveData<List<ScanResult?>?>()

    private var connectAttempt = 0
    private var connectCallbackNum = 0
    private var hasConnectedWifi = false

    suspend fun connectDPWiFi(ssid: String, password: String): Boolean {
        val deferred = CompletableDeferred<Boolean>()
        resetConnectCallback()
        addConnectAttempt()
        if (SDKUtils.isOverQ()) {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val networkRequest = NetworkRequest.Builder()
                    .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
                    .setNetworkSpecifier(
                            WifiNetworkSpecifier.Builder()
                                    .setSsid(ssid)
                                    .setWpa2Passphrase(password)
                                    .build()
                    )
                    .build()

            val networkCallback = object: ConnectivityManager.NetworkCallback() {
                override fun onUnavailable() {
                    Log.d(TAG, "Network unavailable")
                    deferred.complete(false)
                    addConnectCallback()
                }

                override fun onAvailable(network: Network) {
                    Log.d(TAG, "Network available")
                    addConnectCallback()
                    resetConnectAttempt()

                    if (isReconnect()) {
                        context?.apply {
                            AppPref.setAlwaysDirectToWiFiSettings(this,true)
                            Firebase.analyzeWifiConnect(this, Build.MANUFACTURER, Build.MODEL)
                        }
                    }

                    for (network in cm.allNetworks) {
                        if (cm.getNetworkCapabilities(network)?.hasTransport(
                                        NetworkCapabilities.TRANSPORT_WIFI) == true) {
                            cm.bindProcessToNetwork(network)
                            deferred.complete(true)
                            if (!hasConnectedWifi) {
                                broadcastEvent(AppConst.EVENT, Event.WIFI_CONNECT)
                                hasConnectedWifi = true
                                DPBInfo.password = password
                            }
                        }
                    }
                }
            }

            cm.requestNetwork(networkRequest, networkCallback)
        }
        return deferred.await()
    }

    private fun broadcastEvent(key: String, value: String) {
        var broadcast = LocalBroadcastManager.getInstance(context)
        val intent = Intent(AppConst.DPB_EVENT)
        intent.putExtra(key, value)
        broadcast.sendBroadcast(intent)
    }

    fun startScanWifi(context: Context) {
        var wifiManager = context.getSystemService(Context.WIFI_SERVICE) as WifiManager
        isScanning.postValue(true)
        wifiManager.startScan()
    }

    fun getScanWifiResults(context: Context): List<ScanResult?>? {
        var wifiManager = context.getSystemService(Context.WIFI_SERVICE) as WifiManager
        return if (ActivityCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            wifiManager.scanResults
        } else {
            null
        }
    }

    fun getFilterWifiList(list: List<ScanResult?>?): List<ScanResult> {
        var result : MutableList<ScanResult> = mutableListOf()
        var curSsids: MutableSet<String> = mutableSetOf()
        list?.forEach { item ->
            if (!curSsids.contains(item?.SSID)) {
                if (item?.SSID?.isNotEmpty() == true) {
                    result.add(item)
                    curSsids.add(item.SSID)
                }
            }
        }
        return result
    }

    private val mWifiScanResultsAvailableReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context, intent: Intent) {
            isScanning.postValue(false)
            var result = getScanWifiResults(context)
            var filterResult = getFilterWifiList(result)
            filterResult?.apply { wifiList.postValue(filterResult) }
        }
    }

    private val mWifiStateChangedReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context, intent: Intent) {
            when (intent.getIntExtra(WifiManager.EXTRA_WIFI_STATE, WifiManager.WIFI_STATE_UNKNOWN)) {
                WifiManager.WIFI_STATE_ENABLED -> {
                    if (isScanning.value == false) {
                        if (isGPSEnabled()) startScanWifi(context)
                    }
                }
            }
        }
    }

    private fun getWifiScanResultsAvailableFilter(): IntentFilter? {
        val filter = IntentFilter()
        filter.addAction(WifiManager.SCAN_RESULTS_AVAILABLE_ACTION)
        return filter
    }

    private fun getWifiStateChangedFilter(): IntentFilter? {
        val filter = IntentFilter()
        filter.addAction(WifiManager.WIFI_STATE_CHANGED_ACTION)
        return filter
    }

    fun registerWifiScanResultsAvailableFilter() {
        context.registerReceiver(
                mWifiScanResultsAvailableReceiver,
                getWifiScanResultsAvailableFilter()
        )
    }

    fun unregisterWifiScanResultsAvailableFilter() {
        try {
            context.unregisterReceiver(mWifiScanResultsAvailableReceiver)
        } catch (ex: Exception) {}
    }

    fun registerWifiStateChangedFilter() {
        try {
            context.registerReceiver(mWifiStateChangedReceiver, getWifiStateChangedFilter())
        } catch (ex: Exception) {}
    }

    fun unregisterWifiStateChangedFilter() {
        try {
            context.unregisterReceiver(mWifiStateChangedReceiver)
        } catch (ex: Exception) {}
    }

    fun isDPBWifi(): Boolean {
        val manager = context.getSystemService(AppCompatActivity.WIFI_SERVICE) as WifiManager
        val wifiInfo = manager.connectionInfo
        val ip = wifiInfo.ipAddress
        return NetworkUtils.isDPBWifi(ip)
    }

    fun isGPSEnabled(): Boolean {
        val locationManager = context?.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        return locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)
    }

    private fun addConnectAttempt() {
        connectAttempt++
    }

    private fun resetConnectAttempt() {
        connectAttempt = 0
    }

    fun addConnectCallback() {
        connectCallbackNum++
    }

    private fun resetConnectCallback() {
        connectCallbackNum = 0
    }

    private fun isReconnect(): Boolean {
        if (connectCallbackNum >= 3) {
            return true
        }
        return false
    }
}