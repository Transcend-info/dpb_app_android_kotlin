package com.transcend.bcr.command

import android.content.Context
import android.os.Build
import android.os.Bundle
import android.os.LocaleList
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.transcend.bcr.constant.AppConst
import com.transcend.bcr.home.DPBInfo
import com.transcend.bcr.home.tmpDPBInfo
import com.transcend.bcr.utils.SDKUtils
import java.lang.Exception
import java.lang.StringBuilder
import java.text.SimpleDateFormat
import java.util.*

object Firebase {
    private val mInfo = HashMap<String, String>()
    private var hasLogActiveUser = false

    const val EVENT_DOWNLOAD = "download"
    const val EVENT_TRIM_VIDEO = "trim_video"
    const val EVENT_LAUNCH_FAIL = "Connection_Failed"
    const val EVENT_BATTERY_INFO = "Battery_Info"
    const val EVENT_WIFI_INFO = "WIFI_Info"
    const val EVENT_FEATURE = "Feature"
    const val EVENT_DOWNLOAD_FAIL = "download_fail"
    const val EVENT_EPO_INFO = "epo_Info"
    const val EVENT_SECURITY = "security_Info"
    const val EVENT_FULL_STORAGE = "Full_Storage"

    const val KEY_DOWNLOAD_STATUS = "Status"
    const val KEY_DOWNLOAD_RATE = "Transfer_Rate_KB"
    const val KEY_DOWNLOAD_CANCEL_TIME = "Cancel_Time"
    const val KEY_TRIM_STATUS = "STATUS"
    const val KEY_TRIM_DESCRIPTION = "DESCRIPTION"
    const val KEY_TRIM_FAIL = "failed"
    const val KEY_TRIM_SUCCESS = "success"
    const val KEY_FAIL_FLOW = "android_flow"
    const val KEY_WIFI_OPEN = "isWifiOpened"
    const val KEY_INVALID_PASSWORD = "invalid_password"
    const val KEY_HAS_VPN = "hasVPN"
    const val KEY_SSID = "ssid"
    const val KEY_GET_INFO_STATUS_CODE = "statusCode_getInfo"
    const val KEY_BATTERY_LEVEL = "batteryLevel"
    const val KEY_FIRST_CONNECT = "first_connect"
    const val KEY_BATTERY_INFO = "info"
    const val KEY_WIFI_CHANNEL = "channel"
    const val KEY_FEATURE_SHARE = "share"
    const val KEY_DOWNLOAD_INFO = "download_info"
    const val KEY_EPO_DOWNLOAD = "download_epo"
    const val KEY_EPO_UPDATE = "update_epo"
    const val KEY_SECURITY_STATE = "security_state"

    const val VALUE_DOWNLOAD_SUCCESS = "success"
    const val VALUE_DOWNLOAD_FAIL = "fail"
    const val VALUE_DOWNLOAD_CANCEL = "cancel"
    const val VALUE_DOWNLOAD_VIDEO = "video"
    const val VALUE_DOWNLOAD_IMAGE = "image"
    const val VALUE_DOWNLOAD_AUDIO = "audio"

    const val PROPERTY_DOWNLOAD_STATUS = "Download_Status"
    const val PROPERTY_MODEL_KEY = "DPB_Model"
    const val PROPERTY_FW_VERSION_KEY = "FW_Version"
    const val PROPERTY_DOWNLOAD_TYPE = "Download_File_Type"
    const val PROPERTY_HAS_VPN = "VPN"
    const val WEAR_DEVICE = "wear_device"
    const val COMMA = ","

    fun init(context: Context){
        val firebaseAnalytics = FirebaseAnalytics.getInstance(context)
        val defaultParams = Bundle()
        defaultParams.putString("ad_storage", "denied")
        defaultParams.putString("analytics_storage", "granted")
        firebaseAnalytics.setDefaultEventParameters(defaultParams)
        firebaseAnalytics.setAnalyticsCollectionEnabled(true)

    }
    fun logInfo(key: String, value: String) {
        FirebaseCrashlytics.getInstance().setCustomKey(key, value)
    }

    fun logEvent(context: Context, key: String, bundle: Bundle) {
        getInstance(context)?.logEvent(key, bundle)
    }

    fun logScreenView(context: Context, screen: String?) {
        var bundle = Bundle()
        bundle.putString(FirebaseAnalytics.Param.SCREEN_NAME, screen)
        bundle.putString(FirebaseAnalytics.Param.SCREEN_CLASS, "MainActivity")
        logEvent(context, FirebaseAnalytics.Event.SCREEN_VIEW, bundle)
    }

    fun setUserProperty(context: Context, key: String, value: String) {
        getInstance(context)?.setUserProperty(key, value)
    }

    fun analyzeSettings(context: Context, value: String) {
        val contentType = DPBInfo.model + "_Settings"
        val bundle = Bundle()
        bundle.putString(FirebaseAnalytics.Param.ITEM_ID, value)
        bundle.putString(FirebaseAnalytics.Param.CONTENT_TYPE, contentType)
        logEvent(context, FirebaseAnalytics.Event.SELECT_CONTENT, bundle)
    }

    fun analyzeDailyActiveUsers(context: Context) {
        if (!hasLogActiveUser) {
            val bundle = Bundle()
            if (DPBInfo.fwVersion != AppConst.FW_MIN_VERSION) {
                bundle.putString(FirebaseAnalytics.Param.ITEM_ID, DPBInfo.fwVersion)
            }
            getInstance(context)?.setUserProperty("DPB_Model", DPBInfo.model)
            getInstance(context)?.setUserProperty("PID", DPBInfo.pid)
            logEvent(context, DPBInfo.model, bundle)
            hasLogActiveUser = true
        }
    }

    fun analyzeRatingResult(context: Context, result: String?) {
        val bundle = Bundle()
        bundle.putString(result, DPBInfo.model)
        getInstance(context)?.logEvent("rate_result", bundle)
    }

    fun analyzeLiveViewError(context: Context, err: String?, description: String?) {
        if (description != null) {
            val bundle = Bundle()
            bundle.putString(err, description)
            getInstance(context)?.logEvent("live_view_err", bundle)
        }
    }

    fun analyzeWifiConnect(context: Context, manufacturer: String?, model: String?) {
        if (manufacturer != null && model != null) {
            val bundle = Bundle()
            bundle.putString(manufacturer, model)
            getInstance(context)?.logEvent("special_q_model", bundle)
        }
    }

    fun analyzeDownloadResult(context: Context, fileType: String?, status: String, rate: Int, cancelTime: Int) {
        val bundle = Bundle()
        if (status == VALUE_DOWNLOAD_SUCCESS) {
            bundle.putString(KEY_DOWNLOAD_STATUS, VALUE_DOWNLOAD_SUCCESS)
            bundle.putInt(KEY_DOWNLOAD_RATE, rate)
            getInstance(context)?.setUserProperty(PROPERTY_DOWNLOAD_STATUS, VALUE_DOWNLOAD_SUCCESS)
        } else if (status == VALUE_DOWNLOAD_FAIL) {
            bundle.putString(KEY_DOWNLOAD_STATUS, VALUE_DOWNLOAD_FAIL)
            getInstance(context)?.setUserProperty(PROPERTY_DOWNLOAD_STATUS, VALUE_DOWNLOAD_FAIL)
        } else {
            bundle.putString(KEY_DOWNLOAD_STATUS, VALUE_DOWNLOAD_CANCEL)
            bundle.putInt(KEY_DOWNLOAD_CANCEL_TIME, cancelTime)
            bundle.putInt(KEY_DOWNLOAD_RATE, rate)
            getInstance(context)?.setUserProperty(PROPERTY_DOWNLOAD_STATUS, VALUE_DOWNLOAD_CANCEL)
        }
        getInstance(context)?.setUserProperty(PROPERTY_MODEL_KEY, DPBInfo.model)
        if (DPBInfo.fwVersion != AppConst.FW_MIN_VERSION) {
            getInstance(context)?.setUserProperty(PROPERTY_FW_VERSION_KEY, DPBInfo.fwVersion)
        }
        getInstance(context)?.setUserProperty(PROPERTY_DOWNLOAD_TYPE, fileType)
        getInstance(context)?.logEvent(EVENT_DOWNLOAD, bundle)
    }

    fun sendDownloadFailEvent(context: Context, reason: String, downloadAPI: String) {
        val result = StringBuilder()
        result.append(Build.MODEL + COMMA)
        result.append(getCurrentDate() + COMMA)
        result.append(country + COMMA)
        result.append("SDK" + Build.VERSION.SDK_INT.toString() + COMMA)
        result.append(tmpDPBInfo.model.replace("DPB", "") + COMMA)
        result.append("api:$downloadAPI$COMMA")
        result.append("reason:$reason")
        val bundle = Bundle()
        bundle.putString(KEY_DOWNLOAD_INFO, result.toString())
        logEvent(context, EVENT_DOWNLOAD_FAIL, bundle)
    }

    fun addInfo(key: String, value: String) {
        mInfo[key] = value
    }

    fun addInfo(key: String, value: Boolean) {
        try {
            addInfo(key, value.toString())
        } catch (e: Exception) { }
    }

    fun getInfo(): String {
        val result = StringBuilder()
        result.append(Build.MODEL + COMMA)
        result.append(getCurrentDate() + COMMA)
        result.append(country + COMMA)
        result.append("SDK" + Build.VERSION.SDK_INT.toString() + COMMA)
        result.append(tmpDPBInfo.model.replace("DPB", "") + COMMA)
        if (DPBInfo.fwVersion != AppConst.FW_MIN_VERSION) {
            result.append("FW" + DPBInfo.fwVersion + COMMA)
        }
        result.append("VPN" + getBooleanStr(KEY_HAS_VPN) + COMMA)
        result.append("DPBWiFi" + getBooleanStr(KEY_WIFI_OPEN) + COMMA)
        result.append(mInfo[KEY_SSID] + COMMA)
        if (mInfo[KEY_INVALID_PASSWORD] == "true") {
            result.append("WrongPW" + COMMA)
        }
        if (mInfo[KEY_BATTERY_LEVEL] != null) {
            result.append("B" + mInfo[KEY_BATTERY_LEVEL] + COMMA)
        }
        if (mInfo[KEY_GET_INFO_STATUS_CODE] != null) {
            result.append("CmdStatus:" + mInfo[KEY_GET_INFO_STATUS_CODE] + COMMA)
        }
        if (mInfo[KEY_FIRST_CONNECT] != null) {
            result.append("First:" + mInfo[KEY_FIRST_CONNECT])
        }
        return result.toString()
    }

    private fun getBooleanStr(key: String): String {
        return if (mInfo[key] != null && mInfo[key] == "true") "1" else "0"
    }

    fun getCurrentDate(): String {
        val now = Date()
        val sdf = SimpleDateFormat("MMdd")
        return sdf.format(now)
    }

    fun recordLocalLanguage() {
        logInfo("Language", country)
    }

    private val country: String
        private get() {
            try {
                val locale: Locale = if (SDKUtils.isOverN()) {
                    LocaleList.getDefault()[0]
                } else {
                    Locale.getDefault()
                }
                return locale.country
            } catch (e: Exception) {}
            return ""
        }

    private fun getInstance(context: Context): FirebaseAnalytics? {
        return FirebaseAnalytics.getInstance(context)
    }
}