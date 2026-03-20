package com.transcend.bcr.command

import com.transcend.bcr.constant.AppConst


object WifiModelCommand {
    const val type = AppConst.CMD_WIFI
    fun getCommand(cmdName: String): CommandObj {
        return when (cmdName) {
            Command.RESOLUTION          -> CommandObj(type,true, "5001", "5002")
            Command.VIDEO_STAMP         -> CommandObj(type,true, "5005", "5006")
            Command.VIDEO_LABEL         -> CommandObj(type,true, "5007", "5008", AppConst.PARAMS_STRING)
            Command.MICROPHONE          -> CommandObj(type,true, "5009", "5010")
            Command.DATE                -> CommandObj(type,true, "5011", "5012", AppConst.PARAMS_STRING)
            Command.TIME                -> CommandObj(type,true, "5013", "5014", AppConst.PARAMS_STRING)
            Command.DATE_FORMAT         -> CommandObj(type,true, "5015", "5016")
            Command.TIME_FORMAT         -> CommandObj(type,true, "5017", "5018")
            Command.WIFI_SSID           -> CommandObj(type,true, "5021", "5022", AppConst.PARAMS_STRING)
            Command.WIFI_PASSWORD       -> CommandObj(type,true, "5023", "5024", AppConst.PARAMS_STRING)
            Command.CLEAR_DIR           -> CommandObj(type,true, "5026", "5026")
            Command.UPGRADE_FIRMWARE    -> CommandObj(type,true, "5027", "5027")
            Command.FIRMWARE_VERSION    -> CommandObj(type,true, "5028", "5028", AppConst.PARAMS_STRING)
            Command.SDCARD_CAPACITY     -> CommandObj(type,true, "5029", "5029")
            Command.SDCARD_AVAILABLE    -> CommandObj(type,false, "5030", "5030")
            Command.LIGHT_FREQUENCY     -> CommandObj(type,true, "5031", "5032")
            Command.LOOP_RECORD         -> CommandObj(type,true, "5035", "5036")
            Command.VIDEO_LENGTH        -> CommandObj(type,true, "5037", "5038")
            Command.VIDEO_LABEL_UNICODE -> CommandObj(type,true, "5039", "5040", AppConst.PARAMS_STRING)

            Command.GET_FILE_THUMB      -> CommandObj(type,false, "6002", "6002")
            Command.DELETE_FILE         -> CommandObj(type,false, "6003", "6003")
            Command.GET_FILE_LIST_FAST  -> CommandObj(type,false, "6003", "6003")

            Command.GET_DEVICE          -> CommandObj(type,true, "7001", "7001")
            Command.RECORDING_MODE      -> CommandObj(type,true, "7002", "7002")
            Command.GET_REC_STATUS      -> CommandObj(type,true, "7003", "7003")

            else                        -> CommandObj(type,true, "7001", "7001")
        }
    }
}
