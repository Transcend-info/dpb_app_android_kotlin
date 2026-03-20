package com.transcend.bcr.command

import com.transcend.bcr.constant.AppConst

object BleModelCommand {
    const val type = AppConst.CMD_BLE
    fun getCommand(cmdName: String): CommandObj {
        return when (cmdName) {
            /** Setting service */
            Command.FA99                -> CommandObj(type,true, "fa99", "fa99")
            Command.RESOLUTION          -> CommandObj(type,true, "fa01", "fa01")
            Command.LOOP_RECORD         -> CommandObj(type,true, "fa02", "fa02")
            Command.VIDEO_LENGTH        -> CommandObj(type,true, "fa03", "fa03")
            Command.BUFFER_LENGTH       -> CommandObj(type,true, "fa04", "fa04")
            Command.MICROPHONE          -> CommandObj(type,true, "fa05", "fa05")
            Command.STEALTH_MODE        -> CommandObj(type,true, "fa06", "fa06")
            Command.AUTO_IR             -> CommandObj(type,true, "fa07", "fa07")
            Command.VIDEO_STAMP         -> CommandObj(type,true, "fa08", "fa08")
            Command.VIDEO_LABEL         -> CommandObj(type,true, "fa09", "fa09", AppConst.PARAMS_STRING)
            Command.LIGHT_FREQUENCY     -> CommandObj(type,true, "fa0a", "fa0a")
            Command.EIS                 -> CommandObj(type,true, "fa0b", "fa0b")
            Command.DATE_TIME           -> CommandObj(type,true, "fa0c", "fa0c", AppConst.PARAMS_STRING)
            Command.DATE_FORMAT         -> CommandObj(type,true, "fa0d", "fa0d")
            Command.TIME_FORMAT         -> CommandObj(type,true, "fa0e", "fa0e")
            Command.WIFI_SSID           -> CommandObj(type,true, "fa0f", "fa0f", AppConst.PARAMS_STRING)
            Command.WIFI_PASSWORD       -> CommandObj(type,true, "fa10", "fa10", AppConst.PARAMS_STRING)
            Command.WATERMARK           -> CommandObj(type,true, "fa11", "fa11")
            Command.AUTO_RECORD         -> CommandObj(type,true, "fa17", "fa17")
            Command.DEVICE_NAME         -> CommandObj(type,true, "fa18", "fa18", AppConst.PARAMS_STRING)
            Command.AUTO_TRIGGER        -> CommandObj(type,true, "fa22", "fa22")
            Command.CGA_PASSWORD        -> CommandObj(type,true, "fa23", "fa23", AppConst.PARAMS_STRING)
            Command.FIND_DEVICE         -> CommandObj(type,false, "fa24", "fa24")

            /** Control service */
            Command.RECORDING_MODE      -> CommandObj(type,false, "fb01", "fb01")
            Command.SNAPSHOT            -> CommandObj(type,true, "fb02", "fb02")
            Command.WIFI                -> CommandObj(type,false, "fb03", "fb03")
            Command.GPS_DATA            -> CommandObj(type,true, "fb04", "fb04", AppConst.PARAMS_STRING)
            Command.MODE_CHANGE         -> CommandObj(type,false, "fb05", "fb05")
            Command.WIFI_BAND           -> CommandObj(type,true, "fb06", "fb06")
            /** Status service */
            Command.DEVICE_MODEL        -> CommandObj(type,true, "fc01", "fc01", AppConst.PARAMS_STRING)
            Command.FIRMWARE_VERSION    -> CommandObj(type,true, "fc02", "fc02", AppConst.PARAMS_STRING)
            Command.SDCARD_AVAILABLE    -> CommandObj(type,false, "fc06", "fc06", AppConst.PARAMS_STRING)
            Command.NOW_MODE            -> CommandObj(type,false, "fc08", "fc08")
            Command.WO_INFO             -> CommandObj(type,true, "fc09", "fc09", AppConst.PARAMS_STRING)
            Command.PID                 -> CommandObj(type,true, "fc0a", "fc0a", AppConst.PARAMS_STRING)
            Command.BATTERY_INFO        -> CommandObj(type,true, "fc0c", "fc0c", AppConst.PARAMS_STRING)
            Command.DEVICE_STORAGE      -> CommandObj(type,true, "fe01", "fe01", AppConst.PARAMS_STRING)
            /** Pairing service */
            Command.PAIR                -> CommandObj(type,true, "fd01", "fd01")
            /** Battery service */
            Command.BATTERY_STATUS      -> CommandObj(type,true, "2a19", "2a19", AppConst.PARAMS_STRING)
            /** Wifi Command */
            Command.GET_FILE_THUMB      -> CommandObj(AppConst.CMD_WIFI,false, "6002", "6002")
            Command.DELETE_FILE         -> CommandObj(AppConst.CMD_WIFI,false, "6003", "")
            Command.CLEAR_DIR           -> CommandObj(AppConst.CMD_WIFI,true, "6004", "6004")
            Command.UPGRADE_FIRMWARE    -> CommandObj(AppConst.CMD_WIFI,true, "6005", "6005")
            Command.GET_FILE_LIST_FAST  -> CommandObj(AppConst.CMD_WIFI,false, "6006", "6006")
            Command.SET_RTSP            -> CommandObj(AppConst.CMD_WIFI,true, "6008", "6008")
            Command.LOCK                -> CommandObj(type,false, "fc0d", "fc0d")
            Command.STORAGE_STATUS      -> CommandObj(type,true, "fc0e", "fc0e")
            else                        -> CommandObj(type,true, "fa01", "fa01")
        }
    }
}
