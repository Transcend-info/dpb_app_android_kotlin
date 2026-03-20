package com.transcend.bcr.settings.config

import com.transcend.bcr.command.Command
import com.transcend.bcr.constant.Model

class DPB20 : BaseConfig() {
    override var isTmpFileAvailable   = true
    override var hasEmrVideos         = true
    override var productName          = Model.DPB20
    override var fileDirRoot          = productName
    override var fwUpgradeTime        = 30 * 1000L

    override val resolutionOptions    = arrayListOf("1080P", "720P")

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
            /** Video Stamp **/
            Command.VIDEO_STAMP,
            Command.VIDEO_LABEL,
            Command.DATE_FORMAT,
            Command.TIME_FORMAT,
            /** Device **/
            Command.WIFI_SSID,
            Command.WIFI_PASSWORD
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