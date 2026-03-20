package com.transcend.bcr.constant

import android.os.Environment


object AppConst {
    const val TAG = "DPB"
    const val PACKAGE_NAME = "com.transcend.bcr"

    const val DPB = "DrivePro Body"
    const val DEVICE_NAME_PREFIX = "DPB"
    const val ACTIVE_DEVICE_POSTFIX = "_Active"

    const val EMPTY = ""
    const val COLON = ":"
    const val SPACE = " "

    const val EVENT = "EVENT"
    const val VALUE = "VALUE"

    const val DPB_EVENT = "DPB_EVENT"
    const val SCAN_RESULT = "SCAN_RESULT"

    const val IP = "192.168.1.254"
    const val SOCKET_PORT = 3333
    const val DEFAULT_MAC_ADDRESS = "02:00:00:00:00:00"
    const val HTTP = "http"
    const val RTSP = "rtsp"
    const val DIR_THUMBNAIL = "thumbnail"
    const val STREAMING_HTTP_URL = "http://192.168.1.254:8192"
    const val STREAMING_RTSP_URL = "rtsp://192.168.1.254/xxx.mov"
    const val HTTP_HOST_IP = "http://192.168.1.254"
    const val DEFAULT_PASSWORD = "12345678"
    const val FW_MIN_VERSION = "0.0"
    const val HTTP_DEL_FILE_CMD = "?del=1"
    const val KEY_SELECT_PRODUCT = "KEY_SELECT_PRODUCT"
    const val KEY_DEVICE_NAME = "KEY_DEVICE_NAME"
    const val INIT_VIDEO_TIME = "00:00"
    const val INIT_LOCATION = "0.0, 0.0"

    const val TAG_DPB_WIFI_SSID = "DPB_WIFI_SSID"
    const val TAG_DPB_WIFI_PASSWORD = "DPB_WIFI_PASSWORD"
    const val TAG_DPB_PID = "TAG_DPB_PID"
    const val TAG_DPB_MAC_ADDRESS = "TAG_DPB_MAC_ADDRESS"
    const val TAG_LAST_CONNECT_TIME = "LAST_CONNECT_TIME"
    const val TAG_DPB_FW_VER = "DPB_FW_VER"
    const val TAG_SERIAL = "SERIAL"
    const val TAG_RUN_FW_UPGRADE = "RUN_FIRMWARE_UPGRADE"
    const val TAG_EPO_UPGRADE_TIME = "TAG_EPO_UPGRADE_TIME"

    const val ACTION_SOCKET_CONNECTED = "SOCKET_CONNECTED"
    const val ACTION_SOCKET_DISCONNECTED = "SOCKET_DISCONNECTED"
    const val ACTION_CAMERA_DISCONNECT = "ACTION_CAMERA_DISCONNECT"

    const val HTML_TAG = "<(\\/?)(\\w+)[^>]*(\\/?)>+"
    const val HTML_BODY = "([-|\\w|\\.\\:\\/]+)"
    const val HTML_RAW = HTML_TAG + HTML_BODY + HTML_TAG

    const val TYPE_VIDEO_NORMAL = 0
    const val TYPE_VIDEO_EMR = 1
    const val TYPE_PHOTO = 2
    const val TYPE_AUDIO = 3
    const val TYPE_TIME_LAPSE = 4
    const val TYPE_DOWNLOAD_VIDEO = 0
    const val TYPE_DOWNLOAD_PHOTO = 1
    const val TYPE_DOWNLOAD_AUDIO = 2
    const val TYPE_DOWNLOAD_TIME_LAPSE = 3

    const val RESOLUTION_HD = 1
    const val AUTO_RECORD_ON = "1"

    const val CMD_WIFI = 0
    const val CMD_BLE = 1
    const val CMD_USB = 2

    const val PARAMS_INDEX = 0
    const val PARAMS_STRING = 1

    const val KEY_EVENT = "Event"
    const val KEY_ACTION = "action"
    const val KEY_FILE_LIST = "fileList"
    const val KEY_FILE_INFO_LIST = "fileInfoList"
    const val KEY_DOWNLOAD_FW_LIST = "download_fw_list"
    const val KEY_DOWNLOAD_EPO = "download_epo"
    const val KEY_FILE_NAME = "fileName"
    const val KEY_FILE_TYPE = "video_type"
    const val KEY_FILE_SIZE = "video_size"
    const val KEY_IS_DOWNLOAD = "isDownload"
    const val KEY_IS_TYPE_C = "isTypeC"
    const val KEY_IS_TRIM = "isTrim"
    const val KEY_UPGRADE_MODEL = "upgrade_model"
    const val KEY_PRODUCT_NAME = "product_name"
    const val KEY_BUNDLE_SAVE_STATE = "androidx.lifecycle.BundlableSavedStateRegistry.key"
    const val KEY_FILE_PATH = "filePath"
    const val DIR_VIDEO = "VIDEO"
    const val DIR_PHOTO = "PHOTO"
    const val DIR_AUDIO = "AUDIO"
    const val DIR_EMR = "_EMR"
    const val DIR_TEMP = "TEMP"

    const val CONNECTED_HISTORY_FILE_NAME = "WifiWhitelist.txt"
    const val DIR_DRIVEPROBODY = "/DrivePro Body/"
    val DOWNLOAD_ROOT = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM)

    const val EXTENSION_MP4 = ".mp4"
    const val EXTENSION_MOV = ".mov"
    const val EXTENSION_JPG = ".jpg"
    const val EXTENSION_WAV = ".wav"
    const val MIME_TYPE_MP4 = "video/mp4"
    const val MIME_TYPE_MOV = "video/quicktime"
    const val MIME_TYPE_JPG = "image/jpeg"
    const val MIME_TYPE_WAV = "audio/x-wav"

    const val BLE_STORAGE_EXHAUSTED_LEVEL = 600
    const val DEFAULT_STORAGE = "9999"
    const val DPB40_DEFAULT_STORAGE = "009999"
    const val BATTERY_LOW_VALUE       = 20  // DPB with BLE
    const val BATTERY_EXHAUSTED_VALUE = 3   // DPB with BLE
    const val BATTERY_EMPTY_LEVEL     = 3   // DPB20/52
    const val BATTERY_EXHAUSTED_LEVEL = 4   // DPB20/52
    const val WIFI_OPEN_BATTERY_MIN_LEVEL = 10

    const val DPB_AVAILABLE_RSSI = -65
    const val DPB_UNAVAILABLE_RSSI = -75

    const val MAX_RETRY_COMMAND_TIME = 3
    const val MAX_RETRY_PASSWORD_TIME = 2
    const val MAX_AUTO_RELOAD_LIVEVIEW_TIME = 2

    const val PASSWORD_MIN_LENGTH = 8
    const val PASSWORD_MAX_LENGTH = 12

    const val PARAMETER_RESOLUTION_720P60FPS_INDEX = 2

    const val VALID_BATTER_LEVEL = 50

    const val FIRST_EPO = 0L
}