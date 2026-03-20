package com.transcend.bcr.utils

import com.transcend.bcr.constant.AppConst
import com.transcend.bcr.constant.BLEConst

object LogUtils {
    fun getCharacteristicName(uuid: String?): String {
        return when (uuid) {
            BLEConst.UUID_RESOLUTION       -> "RESOLUTION"
            BLEConst.UUID_LOOP_RECORD      -> "LOOP_RECORD"
            BLEConst.UUID_VIDEO_LENGTH     -> "VIDEO_LENGTH"
            BLEConst.UUID_BUFFER_LENGTH    -> "BUFFER_LENGTH"
            BLEConst.UUID_MICROPHONE       -> "MICROPHONE"
            BLEConst.UUID_STEALTH_MODE     -> "STEALTH_MODE"
            BLEConst.UUID_VIDEO_STAMP      -> "VIDEO_STAMP"
            BLEConst.UUID_VIDEO_LABEL      -> "VIDEO_LABEL"
            BLEConst.UUID_LIGHT_FREQUENCY  -> "LIGHT_FREQUENCY"
            BLEConst.UUID_DATE_TIME        -> "DATE_TIME"
            BLEConst.UUID_DATE_FORMAT      -> "DATE_FORMAT"
            BLEConst.UUID_TIME_FORMAT      -> "TIME_FORMAT"
            BLEConst.UUID_WIFI_SSID        -> "WIFI_SSID"
            BLEConst.UUID_WIFI_PASSWORD    -> "WIFI_PASSWORD"
            BLEConst.UUID_WATERMARK        -> "WATERMARK"
            BLEConst.UUID_AUTO_RECORD      -> "AUTO_RECORD"
            BLEConst.UUID_RECORD_MODE      -> "RECORD_MODE"
            BLEConst.UUID_WIFI             -> "WIFI"
            BLEConst.UUID_GPS_DATA         -> "GPS_DATA"
            BLEConst.UUID_MODE_CHANGE      -> "MODE_CHANGE"
            BLEConst.UUID_WIFI_BAND        -> "WIFI_BAND"
            BLEConst.UUID_DEVICE_MODEL     -> "DEVICE_MODEL"
            BLEConst.UUID_FIRMWARE_VERSION -> "FIRMWARE_VERSION"
            BLEConst.UUID_STORAGE_CAPACITY -> "STORAGE_CAPACITY"
            BLEConst.UUID_PID              -> "PID"
            BLEConst.UUID_NOW_MODE         -> "NOW_MODE"
            BLEConst.UUID_BATTERY_LEVEL    -> "BATTERY_LEVEL"
            BLEConst.UUID_LOCK             -> "LOCK"
            BLEConst.UUID_FIND             -> "FIND"
            else                           -> uuid?.substring(4, 8)?: AppConst.EMPTY
        }
    }

    fun getStatus(value: Int): String {
        return when (value) {
            0    -> "success"
            else -> "fail"
        }
    }

    fun getStatus(value: String): String {
        return when (value) {
            "0"  -> "success"
            else -> "fail"
        }
    }

    fun getStatus(value: Boolean?): String {
        return when (value) {
            true -> "success"
            else -> "fail"
        }
    }
}