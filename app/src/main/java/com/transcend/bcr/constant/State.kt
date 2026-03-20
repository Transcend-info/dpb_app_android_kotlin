package com.transcend.bcr.constant

object State {
    const val SUCCESS = 0
    const val FAIL = -1
    const val SOCKET_TIMEOUT = -2

    const val COMMAND_SUCCESS = "0"

    const val OFF = "0"
    const val ON = "1"

    const val ERROR = "1"

    const val RECORD_MODE_PAUSE_RECORD = "0"
    const val RECORD_MODE_START_RECORD = "1"

    const val MODE_CHANGE_RECORD = "0"
    const val MODE_CHANGE_BUFFER = "1"

    const val WIFI_OFF     = "0"
    const val WIFI_ON      = "1"
    const val WIFI_CONNECT = "2"

    const val NOW_MODE_NONE = "0"
    const val NOW_MODE_MSDC = "1"
    const val NOW_MODE_CHARGING = "2"

    const val DOWNLOAD = 0
    const val DELETE = 1
}