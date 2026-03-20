package com.transcend.bcr.preference

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKeys
import com.transcend.bcr.constant.AppConst
import com.transcend.bcr.constant.AppConst.EMPTY

object AppPref {
    private const val PREFERENCE = "apppref"
    private const val TYPE_STRING = "KEY_STRING"
    private const val TYPE_LONG = "KEY_LONG"
    private const val TYPE_BOOLEAN = "KEY_BOOLEAN"
    private const val TYPE_INTEGER = "KEY_INTEGER"
    private const val SPLASH_EULA_AGREE = "SPLASH_EULA_AGREE"

    const val CONNECTED_DPB_WIFI_HISTORY = "CONNECTED_DPB_WIFI_HISTORY"
    const val MY_UUID = "MY_UUID"
    private const val DOWNLOAD_POSTPONE = "DOWNLOAD_POSTPONE"
    private const val UPGRADE_POSTPONE = "UPGRADE_POSTPONE"
    private const val EPO_DOWNLOAD_POSTPONE = "EPO_DOWNLOAD_POSTPONE"
    private const val ENABLE_GPS_DATA = "ENABLE_GPS_DATA"
    private const val DEFAULT_DEVICE = "DEFAULT_DEVICE"
    private const val DISPLAY_TYPE = "DisplayType"
    private const val INCOMPLETE_LOCAL_FILE_LIST = "INCOMPLETE_LOCAL_FILE_LIST"
    private const val HAS_USED_VIDEOPLAYER = "HAS_USED_VIDEOPLAYER"
    private const val HAS_USED_LIVEVIEW = "HAS_USED_LIVEVIEW"
    private const val APP_RATED = "APP_COMMENTED"
    private const val RATE_POSTPONE = "RATE_POSTPONE"
    private const val UPGRADE_ATTEMPT_MODEL = "UPGRADE_ATTEMPT_MODEL"
    private const val LAST_CONNECT_TIME = "LAST_CONNECT_TIME"
    private const val ALWAYS_DIRECTTO_WIFI_SETTINGS = "ALWAYS_DIRECTTO_WIFI_SETTINGS"
    private const val TEMPORARILY_DIRECTTO_WIFI_SETTINGS = "TEMPORARILY_DIRECTTO_WIFI_SETTINGS"
    private const val IS_LEGACY_DOWNLOAD = "IS_LEGACY_DOWNLOAD"
    private const val HAS_TRIMMED_VIDEO = "HAS_TRIMMED_VIDEO"
    private const val IS_FULL_STORAGE = "IS_FULL_STORAGE"
    private const val LAST_DISABLE_MOBILE_TIME = "LAST_DISABLE_MOBILE_TIME"
    private const val RTSP_DISABLE_MOBILE_DEVICES = "RTSP_DISABLE_MOBILE_DEVICES"
    private const val RTSP_CHECK_ALL_ANDROID_VERSION = "RTSP_CHECK_ALL_ANDROID_VERSION"
    private const val HAS_CONNECTED_BLE = "HAS_CONNECTED_BLE"
    private const val FIXED_LIVEVIEW = "FIXED_LIVEVIEW"
    private const val LAST_LOCATION = "LAST_LOCATION"
    private const val LAST_CONNECTED_TIME = "LAST_CONNECTED_TIME"
    private const val FILE_MODIFIED_TIME = "FILE_MODIFIED_TIME"
    private const val HAS_EDITED_FILE = "HAS_EDITED_FILE"
    private const val LAST_APP_UPDATE_TIME = "LAST_APP_UPDATE_TIME"
    private const val HAS_REMIND_GPS_FROM_PHONE = "HAS_REMIND_GPS_FROM_PHONE"
    private const val ALWAYS_REMIND_GPS_FROM_PHONE = "ALWAYS_REMIND_GPS_FROM_PHONE"
    private const val FIRST_CONNECT = "FIRST_CONNECT"
    private const val APP_VERSION = "APP_VERSION"
    private const val DECODE_INFO = "DECODE_INFO"

    private val OTG_KEY = "String otg key"  //for esd等TS裝置，jetflash用libaums
    private const val PREF_NAME = "device_prefs"
    private const val KEY_SKIP_DIALOG = "skip_mode_dialog"
    fun getConnectedHistory(context: Context): String? {
        return context.getSharedPreferences(CONNECTED_DPB_WIFI_HISTORY, Context.MODE_PRIVATE)
            .getString(TYPE_STRING, EMPTY)
    }

    fun setConnectedHistory(context: Context, list: String) {
        context.getSharedPreferences(CONNECTED_DPB_WIFI_HISTORY, Context.MODE_PRIVATE)
            .edit()
            .putString(TYPE_STRING, list)
            .commit()
    }

    fun setuuid(context: Context, uuid: String) {
        context.getSharedPreferences(MY_UUID, Context.MODE_PRIVATE)
            .edit()
            .putString(TYPE_STRING, uuid)
            .commit()
    }

    fun getuuid(context: Context): String? {
        return context.getSharedPreferences(MY_UUID, Context.MODE_PRIVATE)
            .getString(TYPE_STRING, EMPTY)
    }

    fun setCloudFwBinName(context: Context, model: String, fwName: String) {
        var spName = "NEWEST_FW_BIN_NAME_" + model + "_FROM_FIREBASE"
        context.getSharedPreferences(spName, Context.MODE_PRIVATE)
            .edit()
            .putString(TYPE_STRING, fwName)
            .apply()
    }

    fun getCloudFwBinName(context: Context, model: String): String {
        var spName = "NEWEST_FW_BIN_NAME_" + model + "_FROM_FIREBASE"
        return context.getSharedPreferences(spName, Context.MODE_PRIVATE).getString(TYPE_STRING, EMPTY)?: EMPTY
    }

    fun setCloudFwVersion(context: Context, model: String, version: String) {
        var spName = "NEWEST_FW_VER_" + model + "_FROM_FIREBASE"
        context.getSharedPreferences(spName, Context.MODE_PRIVATE)
            .edit()
            .putString(TYPE_STRING, version)
            .apply()
    }

    fun getCloudFwVersion(context: Context, model: String): String {
        var spName = "NEWEST_FW_VER_" + model + "_FROM_FIREBASE"
        return context.getSharedPreferences(spName, Context.MODE_PRIVATE).getString(TYPE_STRING, AppConst.FW_MIN_VERSION)?: AppConst.FW_MIN_VERSION
    }

    fun setCloudFwReleaseNote(context: Context, model: String, note: String) {
        var spName = "NEWEST_FW_WHAT_NEW_" + model + "_FROM_FIREBASE"
        context.getSharedPreferences(spName, Context.MODE_PRIVATE)
            .edit()
            .putString(TYPE_STRING, note)
            .apply()
    }

    fun getCloudFwReleaseNote(context: Context, model: String): String {
        var spName = "NEWEST_FW_WHAT_NEW_" + model + "_FROM_FIREBASE"
        return context.getSharedPreferences(spName, Context.MODE_PRIVATE).getString(TYPE_STRING, EMPTY)?: EMPTY
    }

    fun setCacheFwVersion(context: Context, model: String, version: String) {
        var spName = "KEEP_FW_VER_" + model + "_IN_APP_FROM_FIREBASE"
        context.getSharedPreferences(spName, Context.MODE_PRIVATE)
            .edit()
            .putString(TYPE_STRING, version)
            .apply()
    }

    fun getCacheFwVersion(context: Context, model: String): String {
        var spName = "KEEP_FW_VER_" + model + "_IN_APP_FROM_FIREBASE"
        return context.getSharedPreferences(spName, Context.MODE_PRIVATE).getString(TYPE_STRING, AppConst.FW_MIN_VERSION)?: AppConst.FW_MIN_VERSION
    }

    fun setFwBinSizeFromCloud(context: Context, model: String, size: Long) {
        var spName = "CUR_FW_BIN_" + model + "_SIZE_FROM_FIREBASE"
        context.getSharedPreferences(spName, Context.MODE_PRIVATE)
            .edit()
            .putLong(TYPE_LONG, size)
            .apply()
    }

    fun getFwBinSizeFromCloud(context: Context, model: String): Long {
        var spName = "CUR_FW_BIN_" + model + "_SIZE_FROM_FIREBASE"
        return context.getSharedPreferences(spName, Context.MODE_PRIVATE).getLong(TYPE_LONG, 0L)
    }

    fun setFwBinCheckSumFromCloud(context: Context, model: String, checksum: String) {
        var spName = "CUR_FW_BIN_" + model + "_CHECKSUM_FROM_FIREBASE"
        context.getSharedPreferences(spName, Context.MODE_PRIVATE)
            .edit()
            .putString(TYPE_STRING, checksum)
            .apply()
    }

    fun getFwBinCheckSumFromCloud(context: Context, model: String): String {
        var spName = "CUR_FW_BIN_" + model + "_CHECKSUM_FROM_FIREBASE"
        return context.getSharedPreferences(spName, Context.MODE_PRIVATE).getString(TYPE_STRING, EMPTY)?: EMPTY
    }

    fun setDownloadEpo(context: Context, postponeTime: Long) {
        context.getSharedPreferences(EPO_DOWNLOAD_POSTPONE, Context.MODE_PRIVATE)
            .edit()
            .putLong(TYPE_LONG, postponeTime)
            .apply()
    }

    fun getDelayDownloadEpo(context: Context): Long {
        return context.getSharedPreferences(EPO_DOWNLOAD_POSTPONE, Context.MODE_PRIVATE).getLong(TYPE_LONG, 0L)
    }

    fun setDelayUpdateFw(context: Context, postponeTime: Long) {
        context.getSharedPreferences(DOWNLOAD_POSTPONE, Context.MODE_PRIVATE)
            .edit()
            .putLong(TYPE_LONG, postponeTime)
            .apply()
    }

    fun getDelayUpdateFw(context: Context): Long {
        return context.getSharedPreferences(DOWNLOAD_POSTPONE, Context.MODE_PRIVATE).getLong(TYPE_LONG, 0L)
    }

    fun setDelayUpgradeFw(context: Context, postponeTime: Long) {
        context.getSharedPreferences(UPGRADE_POSTPONE, Context.MODE_PRIVATE)
            .edit()
            .putLong(TYPE_LONG, postponeTime)
            .apply()
    }

    fun getDelayUpgradeFw(context: Context): Long {
        return context.getSharedPreferences(UPGRADE_POSTPONE, Context.MODE_PRIVATE).getLong(TYPE_LONG, 0L)
    }

    fun setEULAAccepted(context: Context, value: Boolean) {
        val isAccepted = if (value) "true" else "false"
        context.getSharedPreferences(SPLASH_EULA_AGREE, Context.MODE_PRIVATE)
            .edit()
            .putString(TYPE_STRING, isAccepted)
            .apply()
    }

    fun getEULAAccepted(context: Context): Boolean {
        val value = context.getSharedPreferences(SPLASH_EULA_AGREE, Context.MODE_PRIVATE).getString(TYPE_STRING, "false")
        return value == "true"
    }

    fun enableGPSData(context: Context, value: Boolean) {
        context.getSharedPreferences(ENABLE_GPS_DATA, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(TYPE_BOOLEAN, value)
            .commit()
    }

    fun isGPSDataEnabled(context: Context): Boolean {
        return context?.getSharedPreferences(ENABLE_GPS_DATA, Context.MODE_PRIVATE)?.getBoolean(TYPE_BOOLEAN, false)?: false
    }

    fun getDefaultDevice(context: Context): String {
        return context.getSharedPreferences(DEFAULT_DEVICE, Context.MODE_PRIVATE).getString(TYPE_STRING, EMPTY)?: EMPTY
    }

    fun setDefaultDevice(context: Context, deviceName: String) {
        context.getSharedPreferences(DEFAULT_DEVICE, Context.MODE_PRIVATE)
            .edit()
            .putString(TYPE_STRING, deviceName)
            .apply()
    }

    fun setBrowserDisplayType(context: Context, type: Int) {
        context.getSharedPreferences(DISPLAY_TYPE, Context.MODE_PRIVATE)
            .edit()
            .putInt(TYPE_INTEGER, type)
            .apply()
    }

    fun getBrowserDisplayType(context: Context?): Int {
        return context?.getSharedPreferences(DISPLAY_TYPE, Context.MODE_PRIVATE)?.getInt(TYPE_INTEGER, 0)?: 0
    }

    fun setIncompleteLocalList(context: Context, isAuto: Boolean) {
        context.getSharedPreferences(INCOMPLETE_LOCAL_FILE_LIST, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(TYPE_BOOLEAN, isAuto)
            .commit()
    }

    fun hasIncompleteLocalList(context: Context?): Boolean {
        return context?.getSharedPreferences(INCOMPLETE_LOCAL_FILE_LIST, Context.MODE_PRIVATE)?.getBoolean(TYPE_BOOLEAN, false)?: false
    }

    fun setTimesEnterInPlayer(context: Context, time: Int) {
        context.getSharedPreferences(HAS_USED_VIDEOPLAYER, Context.MODE_PRIVATE)
            .edit()
            .putInt(TYPE_INTEGER, time)
            .apply()
    }

    fun getTimesEnterInPlayer(context: Context?): Int {
        return context?.getSharedPreferences(HAS_USED_VIDEOPLAYER, Context.MODE_PRIVATE)?.getInt(TYPE_INTEGER, 0)?: 0
    }

    fun setTimesEnterInLiveView(context: Context, time: Int) {
        context.getSharedPreferences(HAS_USED_LIVEVIEW, Context.MODE_PRIVATE)
            .edit()
            .putInt(TYPE_INTEGER, time)
            .apply()
    }

    fun getTimesEnterInLiveView(context: Context?): Int {
        return context?.getSharedPreferences(HAS_USED_LIVEVIEW, Context.MODE_PRIVATE)?.getInt(TYPE_INTEGER, 0)?: 0
    }

    fun setAppRated(context: Context, rated: Boolean) {
        context.getSharedPreferences(APP_RATED, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(TYPE_BOOLEAN, rated)
            .apply()
    }

    fun getAppRated(context: Context): Boolean {
        return context.getSharedPreferences(APP_RATED, Context.MODE_PRIVATE).getBoolean(TYPE_BOOLEAN, false)
    }

    fun setRatingPostpone(context: Context, size: Long) {
        context.getSharedPreferences(RATE_POSTPONE, Context.MODE_PRIVATE)
            .edit()
            .putLong(TYPE_LONG, size)
            .apply()
    }

    fun getRatingPostpone(context: Context): Long {
        return context.getSharedPreferences(RATE_POSTPONE, Context.MODE_PRIVATE).getLong(TYPE_LONG, 0L)
    }

    fun setAppVersion(context: Context, version: Int) {
        context.getSharedPreferences(APP_VERSION, Context.MODE_PRIVATE)
            .edit()
            .putInt(TYPE_INTEGER, version)
            .apply()
    }

    fun getAppVersion(context: Context): Int {
        return context.getSharedPreferences(APP_VERSION, Context.MODE_PRIVATE).getInt(TYPE_INTEGER, 0)
    }

    fun setSoftDecode(context: Context, info: String) {
        context.getSharedPreferences(DECODE_INFO, Context.MODE_PRIVATE)
            .edit()
            .putString(TYPE_STRING, info)
            .apply()
    }

    fun getSoftDecode(context: Context): String {
        return context.getSharedPreferences(DECODE_INFO, Context.MODE_PRIVATE).getString(TYPE_STRING, EMPTY)?: EMPTY
    }

    fun getLatestBondedBleMacAddress(context: Context, key: String): String {
        return context?.getSharedPreferences(key, Context.MODE_PRIVATE)?.getString(TYPE_STRING, EMPTY)?: EMPTY
    }

    fun getAttemptUpgradeModel(context: Context): String {
        return context.getSharedPreferences(UPGRADE_ATTEMPT_MODEL, Context.MODE_PRIVATE).getString(TYPE_STRING, EMPTY)?: EMPTY
    }

    fun setAttemptUpgradeModel(context: Context, model: String) {
        context.getSharedPreferences(UPGRADE_ATTEMPT_MODEL, Context.MODE_PRIVATE)
            .edit()
            .putString(TYPE_STRING, model)
            .commit()
    }

    fun setLastConnectTime(context: Context, size: Long) {
        context.getSharedPreferences(LAST_CONNECT_TIME, Context.MODE_PRIVATE)
            .edit()
            .putLong(TYPE_LONG, size)
            .commit()
    }

    fun getLastConnectTime(context: Context): Long {
        return context.getSharedPreferences(LAST_CONNECT_TIME, Context.MODE_PRIVATE).getLong(TYPE_LONG, 0L)
    }

    fun setAlwaysDirectToWiFiSettings(context: Context, value: Boolean) {
        context.getSharedPreferences(ALWAYS_DIRECTTO_WIFI_SETTINGS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(TYPE_BOOLEAN, value)
            .commit()
    }

    fun isAlwaysDirectToWiFiSettings(context: Context?): Boolean {
        return context?.getSharedPreferences(ALWAYS_DIRECTTO_WIFI_SETTINGS, Context.MODE_PRIVATE)?.getBoolean(TYPE_BOOLEAN, false)?: false
    }

    fun setTemporarilyDirectToWiFiSettings(context: Context, value: Boolean) {
        context.getSharedPreferences(TEMPORARILY_DIRECTTO_WIFI_SETTINGS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(TYPE_BOOLEAN, value)
            .commit()
    }

    fun isTemporarilyDirectToWiFiSettings(context: Context?): Boolean {
        return context?.getSharedPreferences(TEMPORARILY_DIRECTTO_WIFI_SETTINGS, Context.MODE_PRIVATE)?.getBoolean(TYPE_BOOLEAN, false)?: false
    }

    fun hasIncompleteDownload(context: Context?): Boolean {
        return context?.getSharedPreferences(IS_LEGACY_DOWNLOAD, Context.MODE_PRIVATE)?.getBoolean(TYPE_BOOLEAN, false)?: false
    }

    fun setIncompleteDownload(context: Context, value: Boolean) {
        context.getSharedPreferences(IS_LEGACY_DOWNLOAD, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(TYPE_BOOLEAN, value)
            .commit()
    }

    fun setHasTrimmedVideo(context: Context, isAuto: Boolean) {
        context.getSharedPreferences(HAS_TRIMMED_VIDEO, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(TYPE_BOOLEAN, isAuto)
            .commit()
    }

    fun hasTrimmedVideo(context: Context?): Boolean {
        return context?.getSharedPreferences(HAS_TRIMMED_VIDEO, Context.MODE_PRIVATE)?.getBoolean(TYPE_BOOLEAN, false)?: false
    }

    fun setFullStorage(context: Context, state: Boolean) {
        context.getSharedPreferences(IS_FULL_STORAGE, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(TYPE_BOOLEAN, state)
            .commit()
    }

    fun isFullStorage(context: Context?): Boolean {
        return context?.getSharedPreferences(IS_FULL_STORAGE, Context.MODE_PRIVATE)?.getBoolean(TYPE_BOOLEAN, false)?: false
    }

    fun setLastDisableMobileTime(context: Context, time: Long) {
        context.getSharedPreferences(LAST_DISABLE_MOBILE_TIME, Context.MODE_PRIVATE)
            .edit()
            .putLong(TYPE_LONG, time)
            .commit()
    }

    fun getLastDisableMobileTime(context: Context): Long {
        return context.getSharedPreferences(LAST_DISABLE_MOBILE_TIME, Context.MODE_PRIVATE).getLong(TYPE_LONG, 0L)
    }

    fun setDisableMobileDeviceMap(context: Context, list: String?) {
        context.getSharedPreferences(RTSP_DISABLE_MOBILE_DEVICES, Context.MODE_PRIVATE)
            .edit()
            .putString(TYPE_STRING, list)
            .commit()
    }

    fun getDisableMobileDeviceMap(context: Context): String? {
        return context.getSharedPreferences(RTSP_DISABLE_MOBILE_DEVICES, Context.MODE_PRIVATE).getString(TYPE_STRING, EMPTY)?: EMPTY
    }

    fun setRTSPCheckAllAndroidVersion(context: Context, value: Boolean) {
        context.getSharedPreferences(RTSP_CHECK_ALL_ANDROID_VERSION, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(TYPE_BOOLEAN, value)
            .commit()
    }

    fun isRTSPCheckAllAndroidVersion(context: Context): Boolean {
        return context.getSharedPreferences(RTSP_CHECK_ALL_ANDROID_VERSION, Context.MODE_PRIVATE).getBoolean(TYPE_BOOLEAN, false)
    }

    fun setConnectedBleDevice(context: Context, state: Boolean) {
        context.getSharedPreferences(HAS_CONNECTED_BLE, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(TYPE_BOOLEAN, state)
            .commit()
    }

    fun hasConnectedBleDevice(context: Context?): Boolean {
        return context?.getSharedPreferences(HAS_CONNECTED_BLE, Context.MODE_PRIVATE)?.getBoolean(TYPE_BOOLEAN, false)?: false
    }

    fun setLiveviewAlwaysLandscape(context: Context, state: Boolean) {
        context.getSharedPreferences(FIXED_LIVEVIEW, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(TYPE_BOOLEAN, state)
            .commit()
    }

    fun isLiveviewAlwaysLandscape(context: Context?): Boolean {
        return context?.getSharedPreferences(FIXED_LIVEVIEW, Context.MODE_PRIVATE)
            ?.getBoolean(TYPE_BOOLEAN, false) ?: false
    }
    private val masterKeyAlias = MasterKeys.getOrCreate(MasterKeys.AES256_GCM_SPEC)

    fun setLastLocation(context: Context, deviceName: String, location: String) {
        try{
            val sharedPreferences = EncryptedSharedPreferences.create(
                LAST_LOCATION+"_"+deviceName,
                masterKeyAlias,
                context,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
            sharedPreferences.edit()
                .putString(TYPE_STRING, location)
                .apply()
        }catch (e:Exception){

        }


//        context.getSharedPreferences(LAST_LOCATION+"_"+deviceName, Context.MODE_PRIVATE)
//            .edit()
//            .putString(TYPE_STRING, location)
//            .commit()
    }


    fun getLastLocation(context: Context?, deviceName: String): String? {
        val sharedPreferences = EncryptedSharedPreferences.create(
            LAST_LOCATION+"_"+deviceName,
            masterKeyAlias,
            context!!,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
        return sharedPreferences.getString(TYPE_STRING, AppConst.INIT_LOCATION)
//        return context?.getSharedPreferences(LAST_LOCATION+"_"+deviceName, Context.MODE_PRIVATE)?.getString(TYPE_STRING, AppConst.INIT_LOCATION)
    }

    fun setLastConnectTime(context: Context, deviceName: String, time: Long) {
        context.getSharedPreferences(LAST_CONNECTED_TIME+"_"+deviceName, Context.MODE_PRIVATE)
            .edit()
            .putLong(TYPE_LONG, time)
            .commit()
    }

    fun getLastConnectTime(context: Context?, deviceName: String): Long {
        return context?.getSharedPreferences(LAST_CONNECTED_TIME+"_"+deviceName, Context.MODE_PRIVATE)?.getLong(TYPE_LONG, 0L)?: 0L
    }

    fun getFileModifiedTime(context: Context?, name: String?): Long {
        return context?.getSharedPreferences(FILE_MODIFIED_TIME, Context.MODE_PRIVATE)?.getLong(name, 0L)?: 0L
    }

    fun setFileModifiedTime(context: Context, name: String?, datetime: Long) {
        context.getSharedPreferences(FILE_MODIFIED_TIME, Context.MODE_PRIVATE)
            .edit()
            .putLong(name, datetime)
            .commit()
    }

    fun setHasEditedVideo(context: Context, isAuto: Boolean) {
        context.getSharedPreferences(HAS_EDITED_FILE, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(TYPE_BOOLEAN, isAuto)
            .commit()
    }

    fun hasEditedVideo(context: Context?): Boolean {
        return context?.getSharedPreferences(HAS_EDITED_FILE, Context.MODE_PRIVATE)?.getBoolean(TYPE_BOOLEAN, false)?: false
    }

    fun setLastAppUpdateTime(context: Context, time: Long) {
        context.getSharedPreferences(LAST_APP_UPDATE_TIME, Context.MODE_PRIVATE)
            .edit()
            .putLong(TYPE_LONG, time)
            .commit()
    }

    fun getLastAppUpdateTime(context: Context?): Long {
        return context?.getSharedPreferences(LAST_APP_UPDATE_TIME, Context.MODE_PRIVATE)?.getLong(TYPE_LONG, 0L)?: 0L
    }

    fun setRemindGPSFromPhone(context: Context, state: Boolean) {
        context.getSharedPreferences(HAS_REMIND_GPS_FROM_PHONE, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(TYPE_BOOLEAN, state)
            .commit()
    }

    fun hasRemindedGPSFromPhone(context: Context?): Boolean {
        return context?.getSharedPreferences(HAS_REMIND_GPS_FROM_PHONE, Context.MODE_PRIVATE)?.getBoolean(TYPE_BOOLEAN, false)?: false
    }

    fun setAlwaysRemindGPSFromPhone(context: Context, state: Boolean) {
        context.getSharedPreferences(ALWAYS_REMIND_GPS_FROM_PHONE, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(TYPE_BOOLEAN, state)
            .commit()
    }

    fun isAlwaysRemindGPSFromPhone(context: Context?): Boolean {
        return context?.getSharedPreferences(ALWAYS_REMIND_GPS_FROM_PHONE, Context.MODE_PRIVATE)?.getBoolean(TYPE_BOOLEAN, true)?: true
    }

    fun setOTGKey(context: Context?, sn: String?, uri: String) {
        if (context == null || sn == null)
            return
        val key = OTG_KEY + "_" + sn

        context.getSharedPreferences(key, Context.MODE_PRIVATE)
            .edit()
            .putString("key access string", uri)
            .commit()
    }

    fun getOTGKey(context: Context?, sn: String?): String {
        if (context == null || sn == null)
            return ""
        val key = OTG_KEY + "_" + sn
        return context.getSharedPreferences(key, Context.MODE_PRIVATE)
            ?.getString("key access string", "")?: ""
    }

    fun setFirstConnect(context: Context?, state: Boolean, mac: String?) {
        if (context == null || mac == null)
            return

        val key = FIRST_CONNECT + "_" + mac
        context.getSharedPreferences(key, Context.MODE_PRIVATE)
            .edit()
            .putBoolean("state", state)
            .apply()
    }

    fun getFirstConnect(context: Context?, mac: String?): Boolean {
        if (context == null || mac == null)
            return false

        val key = FIRST_CONNECT + "_" + mac
        return context.getSharedPreferences(key, Context.MODE_PRIVATE)
            ?.getBoolean("state", true)?: true
    }

    fun shouldSkip(context: Context): Boolean {
        val sp = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        return sp.getBoolean(KEY_SKIP_DIALOG, false)
    }

    fun setSkip(context: Context, skip: Boolean) {
        val sp = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        sp.edit().putBoolean(KEY_SKIP_DIALOG, skip).apply()
    }
}