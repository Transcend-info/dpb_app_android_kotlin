package com.transcend.bcr.settings.config

import com.transcend.bcr.constant.Model
import com.transcend.bcr.command.Command
import com.transcend.bcr.constant.ProductName

class DPB5051 : BaseConfig() {
    override var productName          = ProductName.DPB60
    override var model                = Model.DPB5051
    override var fileDirRoot          = productName.replace("A", "")
    override var hasMultiWifiChannel  = true
    override var recordDelay          = 300L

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
            Command.STEALTH_MODE,
            Command.WIFI_BAND,
            Command.WIFI_SSID,
            Command.WIFI_PASSWORD
        )
    }
}