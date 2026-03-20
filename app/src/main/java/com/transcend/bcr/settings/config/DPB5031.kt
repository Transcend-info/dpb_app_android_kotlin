package com.transcend.bcr.settings.config

import com.transcend.bcr.constant.Model
import com.transcend.bcr.command.Command
import com.transcend.bcr.constant.ProductName

class DPB5031 : BaseConfig() {
    override var productName          = ProductName.DPB30
    override var model                = Model.DPB5031
    override var fileDirRoot          = productName
    override var is720P60FPSHidden    = true
    override val resolutionOptions    = arrayListOf("1080P/60FPS", "1080P/30FPS", "720P/60FPS", "720P/30FPS", "480P/30FPS")
    override var recordDelay          = 300L
    override var fwUpgradeTime        = 40 * 1000L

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
            Command.AUTO_IR,
            Command.WIFI_SSID,
            Command.WIFI_PASSWORD
        )
    }
}