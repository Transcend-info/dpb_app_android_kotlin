package com.transcend.bcr.settings.config

import com.transcend.bcr.constant.AppConst
import com.transcend.bcr.constant.Model
import com.transcend.bcr.command.Command
import com.transcend.bcr.constant.ProductName

class DPB5034 : BaseConfig() {
    override var productName               = ProductName.DPB30
    override var model                     = Model.DPB5034
    override var fileDirRoot               = productName
    override var streamProtocol            = AppConst.RTSP
    override var supportAutoTrigger        = true
    override var hasBufferLengthLimitation = true
    override var hasEisLimitation          = true // EIS is only available in 1080P/60FPS
    override var disableGPSin1080P60FPS    = true
    override var fwUpgradeTime             = 210 * 1000L

    override val resolutionOptions    = arrayListOf("1440P/30FPS", "1080P/60FPS", "1080P/30FPS", "720P/30FPS", "480P/30FPS")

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
            Command.AUTO_TRIGGER,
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
            Command.CGA_PASSWORD,
            Command.LOCK,
            Command.WIFI_PASSWORD
        )
    }
}