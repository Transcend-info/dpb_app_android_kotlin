package com.transcend.bcr.settings.config

import androidx.media3.common.C
import com.transcend.bcr.command.Command
import com.transcend.bcr.constant.Model
import com.transcend.bcr.constant.ProductName

class DPB5014 : BaseConfig() {
    override var productName          = ProductName.DPB10D
    override var isTmpFileAvailable   = true
    override var hasEmrVideos         = false
    override var hasBufferLengthLimitation = true
//    override var productName          = Model.DPB10D
//    override var model                = Model.DPB10D
//    override var fileDirRoot          = Model.DPB10D
    override var fwUpgradeTime        = 30 * 1000L
    override var isTypeCAvailable     = true
    override val resolutionOptions    = arrayListOf("1080P/60FPS", "1080P/30FPS", "720P/60FPS", "720P/30FPS")
    override val bufferLengthOptions  = arrayListOf("30", "60")

    override var isTypeC = true
    init {
        init()
    }

    override fun getSettings(): ArrayList<String> {
        return arrayListOf(
            /** Video **/
            Command.RESOLUTION,//
            Command.VIDEO_LENGTH,//
            Command.MICROPHONE,//
            Command.LOOP_RECORD,//
            Command.LIGHT_FREQUENCY,//
            Command.BUFFER_LENGTH,
            Command.AUTO_TRIGGER,
            /** Video Stamp **/
            Command.VIDEO_STAMP,//
            Command.VIDEO_LABEL,//
            Command.DATE_FORMAT,//
            Command.TIME_FORMAT,
            Command.WATERMARK,//
            Command.EIS,
            /** Device **/
//            Command.LED_INDICATOR,//
//            Command.STEALTH_MODE,
            Command.BUZZER,//
            Command.AUTO_IR,//
            Command.TIME_LAPSE,
            Command.SHAKE_START,
            Command.AUTO_MODE,
            Command.RESET
        )
    }

    override fun useNativeAudioCommand(fwVersion: String): Boolean {
        return getVersion(fwVersion) < getVersion("1.7.0")
    }

    override fun useUnicode(fwVersion: String): Boolean {
        return getVersion(fwVersion) < getVersion("1.3.0")
    }

    override fun supportSetting(fwVersion: String, setting: String): Boolean {
        return when (setting) {
            Command.VIDEO_LENGTH -> getVersion(fwVersion) >= getVersion("1.1.0")
            Command.LOOP_RECORD  -> getVersion(fwVersion) >= getVersion("1.1.0")
            else                 -> true
        }
    }
}