package com.transcend.bcr.settings.config

import com.transcend.bcr.constant.Model
import com.transcend.bcr.command.Command
import com.transcend.bcr.constant.ProductName

class DPB5032 : BaseConfig() {
    override var productName          = ProductName.DPB30
    override var model                = Model.DPB5032
    override var fileDirRoot          = productName
    override var is720P60FPSHidden    = true
    override var checkBattery         = true
    override val resolutionOptions    = arrayListOf("1080P/60FPS", "1080P/30FPS", "720P/60FPS", "720P/30FPS", "480P/30FPS")
    override var fwUpgradeTime        = 170 * 1000L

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
    override fun support20min(setting: Int): Boolean {
        if(setting==3){
            videoLengthOptions = arrayListOf("three_minutes", "five_minutes", "ten_minutes" , "ten2_minutes")

        }
        return true
    }
}