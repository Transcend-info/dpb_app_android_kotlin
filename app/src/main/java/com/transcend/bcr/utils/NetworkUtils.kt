package com.transcend.bcr.utils

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.NetworkInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.transcend.bcr.constant.AppConst
import java.net.NetworkInterface
import java.util.*
import kotlin.collections.ArrayList

object NetworkUtils {
    fun isWifiEnable(context: Context): Boolean {
        val manager = context.getSystemService(AppCompatActivity.WIFI_SERVICE) as WifiManager
        return manager.isWifiEnabled
    }

    fun isDPBWifi(ip: Int): Boolean {
        return if (ip == -1) {
            false
        } else isSameIpPrefix(getIpInDecimal(ip), listOf(192,168,1))
    }

    private fun getIpInDecimal(ip: Int): List<Int> {
        return listOf((ip and 0xff), (ip shr 8 and 0xff), (ip shr 16 and 0xff), (ip shr 24 and 0xff))
    }

    private fun isSameIpPrefix(ip1: List<Int>, ip2: List<Int>): Boolean {
        return ip1[0] == ip2[0] && ip1[1] == ip2[1] && ip1[2] == ip2[2]
    }

    fun isOuterNetworkConnected(context: Context): Boolean {
        val manager = context.getSystemService(AppCompatActivity.WIFI_SERVICE) as WifiManager
        val wifiInfo = manager.connectionInfo
        val ip = wifiInfo.ipAddress
        return (!isDPBWifi(ip) && isNwkWifiConnected(context)) || isNwkMobileConnected(context)
    }

    private fun isNwkWifiConnected(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val networks = cm.allNetworks
        for (network in networks) {
            val capabilities = cm.getNetworkCapabilities(network)
            if (capabilities != null && capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
                return true
            }
        }
        return false
    }

    fun isNwkMobileConnected(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val networks = cm.allNetworks
        for (network in networks) {
            val capabilities = cm.getNetworkCapabilities(network)
            if (capabilities != null && capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) {
                return true
            }
        }
        return false
    }

    fun is5GBandSupported(context: Context): Boolean {
        if (SDKUtils.isOverL()) {
            val wifiManager = context.getSystemService(Context.WIFI_SERVICE) as WifiManager
            return wifiManager.is5GHzBandSupported
        }
        return false
    }

    fun getWifiManager(context: Context): WifiManager {
        return context.getSystemService(Context.WIFI_SERVICE) as WifiManager
    }

    fun hasVPN(): Boolean {
        val networkList: MutableList<String> = ArrayList()
        try {
            for (networkInterface in Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (networkInterface.isUp) {
                    networkList.add(networkInterface.name)
                }
            }
        } catch (e: Exception) {
            return false
        }
        return networkList.contains("tun0")
    }

    fun getIpAddress(context: Context): String {
        val ipAddress = getWifiInfoIpAddress(context)
        var ip = getIpInDecimal(ipAddress)
        return ip[0].toString()+"."+ip[1].toString()+"."+ip[2].toString()+"."+ip[3].toString()
    }

    fun getWifiInfoIpAddress(context: Context): Int {
        if (context == null) return 0
        val wifiManager = context.getSystemService(AppCompatActivity.WIFI_SERVICE) as WifiManager
        val wifiInfo = wifiManager.connectionInfo
        return wifiInfo.ipAddress
    }

    /** RTSP will not work if cellular network is connected */
    fun isConnectBothNetwork(context: Context): Boolean {
        var wifiCount = 0
        var mobileCount = 0
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val networks = connectivityManager.allNetworks
            for (network in networks) {
                var networkInfo = try {
                    connectivityManager.getNetworkInfo(network)
                } catch (ex: java.lang.Exception) {
                    continue
                }
                val capabilities = connectivityManager.getNetworkCapabilities(network)
                if (networkInfo != null) {
                    if (networkInfo.type == ConnectivityManager.TYPE_WIFI) {
                        wifiCount++
                    } else if (networkInfo.type == ConnectivityManager.TYPE_MOBILE) {
                        if (!isVoLTE(capabilities.toString())) { // ignore VoLTE interface
                            if (isNwkMobileConnected(context)) {
                                mobileCount++
                            }
                        }
                    }
                }
            }
        }
        return wifiCount >= 1 && mobileCount >= 1
    }

    private fun isVoLTE(capabilities: String): Boolean {
        return capabilities.contains("IMS")
    }

    fun bindToNetwork(context: Context, type: Int) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            var networks = connectivityManager.allNetworks
            for (network in networks) {
                var networkInfo: NetworkInfo? = try {
                    connectivityManager.getNetworkInfo(network)
                } catch (e: Exception) {
                    continue
                }
                if (networkInfo != null) {
                    if (networkInfo.type == type) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                            connectivityManager.bindProcessToNetwork(network)
                        } else {
                            ConnectivityManager.setProcessDefaultNetwork(network)
                        }
                    }
                }
            }
        }
    }

    fun getWifiSSID(context: Context): String {
        return try {
            val manager = getWifiManager(context)
            manager.connectionInfo.ssid.replace("\"", "")
        } catch (e: Exception) {
            AppConst.EMPTY
        }
    }
}