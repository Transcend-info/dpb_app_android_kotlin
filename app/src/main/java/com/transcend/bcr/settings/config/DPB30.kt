package com.transcend.bcr.settings.config

import com.transcend.bcr.command.Command
import com.transcend.bcr.constant.Model

class DPB30 : BaseConfig() {
    override var productName          = Model.DPB30
    override var fileDirRoot          = productName
    override var recordDelay          = 300L
    override var fwUpgradeTime        = 50 * 1000L

    init {
        init()
    }

    override fun getSettings(): ArrayList<String> {
        return arrayListOf(
            /** Video **/
            Command.RESOLUTION,
            Command.VIDEO_LENGTH,
            Command.MICROPHONE,
            Command.LOOP_RECORD,
            Command.LIGHT_FREQUENCY,
            Command.AUTO_RECORD,
            Command.BUFFER_LENGTH,
            /** Video Stamp **/
            Command.VIDEO_STAMP,
            Command.VIDEO_LABEL,
            Command.DATE_FORMAT,
            Command.TIME_FORMAT,
            Command.WATERMARK,
            /** Device **/
            Command.EIS,
            Command.STEALTH_MODE,
            Command.AUTO_IR,
            Command.WIFI_SSID,
            Command.LOCK,
            Command.WIFI_PASSWORD
        )
    }
}