package com.transcend.bcr.settings.config

import com.transcend.bcr.command.Command
import com.transcend.bcr.constant.AppConst
import com.transcend.bcr.constant.Model
import com.transcend.bcr.constant.ProductName

class DPB5071 : BaseConfig() {

    override var productName               = ProductName.DPB40
    override var model                     = Model.DPB5071
    override var fileDirRoot               = productName
    override var streamProtocol            = AppConst.RTSP
    override var supportAutoTrigger        = true
    override var hasBufferLengthLimitation = true
    override var disableGPSin1080P60FPS    = true
    override var fwUpgradeTime             = 210 * 1000L

    override val resolutionOptions    = arrayListOf("1440P/60FPS", "1440P/30FPS","1080P/30FPS", "720P/30FPS")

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
//            Command.EIS,
            Command.STEALTH_MODE,
            Command.AUTO_IR,
            Command.WIFI_SSID,
            Command.AUTO_MODE,
            Command.POWER_SAVING_MODE,
            Command.WIFI_PASSWORD
        )
    }
}