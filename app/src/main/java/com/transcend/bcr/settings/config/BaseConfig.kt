package com.transcend.bcr.settings.config

import com.transcend.bcr.constant.AppConst
import com.transcend.bcr.command.Command
import com.transcend.bcr.utils.VersionUtils

open class BaseConfig {
    open var isTmpFileAvailable        = false // Some model provide videos with lower resolution for browsing performance
    open var hasMultiWifiChannel       = false
    open var is720P60FPSHidden         = false
    open var supportAutoTrigger        = false // Default mode_change status setting after DPB booting
    open var hasEmrVideos              = false // Some model provide emergency videos
    open var hasBufferLengthLimitation = false // Only support 30s & 60s buffer length in 1440P/480P
    open var hasEisLimitation          = false // EIS is only available in certain resolution
    open var disableGPSin1080P60FPS    = false // Disable writing gps data in 1080P/60FPS
    open var checkBattery              = false // Only DPB5032 support FC0C command
    open var isFileNameEditable        = true
    open var productName               = AppConst.DPB
    open var model                     = AppConst.EMPTY
    open var fileDirRoot               = productName
    open var streamProtocol            = AppConst.HTTP // HTTP/RTSP
    open var recordDelay               = 0L    // Delay for commands after record status change in some DPB models
    open var fwUpgradeTime             = 70 * 1000L
    open var isTypeCAvailable          = false
    open var settingList = arrayListOf<String>()
    var optionsMap = LinkedHashMap<String, ArrayList<String>>()

    open val resolutionOptions = arrayListOf("1080P", "720P", "480P")
    open var videoLengthOptions = arrayListOf("three_minutes", "five_minutes", "ten_minutes" )
    open val microphoneOptions = arrayListOf("false", "true")
    open val loopRecOptions = arrayListOf("false", "true")
    open val lightFrequencyOptions = arrayListOf("50 Hz", "60 Hz")
    open val recordModeOptions = arrayListOf("buffering_mode", "recording_mode")
    open val autoTriggerOptions = arrayListOf("buffering_mode", "recording_mode")
    open val bufferLengthOptions = arrayListOf("30", "60", "90", "120" )
    open val videoStampOptions = arrayListOf("false", "true")
    open val videoLabelOptions = arrayListOf("")
    open val dateFormatOptions = arrayListOf("y_m_d 24HR", "y_m_d AM/PM", "m_d_y 24HR", "m_d_y AM/PM", "d_m_y 24HR", "d_m_y AM/PM")
    open val timeFormatOptions = arrayListOf("y_m_d 24HR", "y_m_d AM/PM", "m_d_y 24HR", "m_d_y AM/PM", "d_m_y 24HR", "d_m_y AM/PM")
    open val watermarkOptions = arrayListOf("false", "true")
    open val eisOptions = arrayListOf("false", "true")
    open val stealthModeOptions = arrayListOf("false", "true")
    open val shakeOpenOptions = arrayListOf("false", "true")
    open val buzzerModeOptions = arrayListOf("false", "true")
    open val ledInfraredOptions = arrayListOf("false", "true")
    open val infraredLedOptions = arrayListOf("manual", "auto")
    open val wifiSSIDOptions = arrayListOf("DriveProBody")
    open val wifiPassOptions = arrayListOf("12345678")
    open val wifiBandOptions = arrayListOf("5G", "2.4G")
    open val timeSyncOptions = arrayListOf("")
    open val fwOptions = arrayListOf("")
    open val powerOptions = arrayListOf("false", "true")
    open val autoOptions = arrayListOf("false", "true")
    open var timeLapseOptions = arrayListOf("off", "second5", "min1", "min5", "min10", "min60" )

    open var isTypeC = false
    fun init() {
        addSettings()
        addSystemSettings()
        initSettingsOptions()
    }

    private fun initSettingsOptions() {
        settingList.forEach { setting ->
            when (setting) {
                Command.RESOLUTION            -> optionsMap[setting] = resolutionOptions
                Command.VIDEO_LENGTH          -> optionsMap[setting] = videoLengthOptions
                Command.MICROPHONE            -> optionsMap[setting] = microphoneOptions
                Command.LOOP_RECORD           -> optionsMap[setting] = loopRecOptions
                Command.LIGHT_FREQUENCY       -> optionsMap[setting] = lightFrequencyOptions
                Command.AUTO_RECORD           -> optionsMap[setting] = recordModeOptions
                Command.AUTO_TRIGGER          -> optionsMap[setting] = autoTriggerOptions
                Command.BUFFER_LENGTH         -> optionsMap[setting] = bufferLengthOptions
                Command.VIDEO_STAMP           -> optionsMap[setting] = videoStampOptions
                Command.VIDEO_LABEL           -> optionsMap[setting] = videoLabelOptions
                Command.DATE_FORMAT           -> optionsMap[setting] = dateFormatOptions
                Command.TIME_FORMAT           -> optionsMap[setting] = timeFormatOptions
                Command.WATERMARK             -> optionsMap[setting] = watermarkOptions
                Command.EIS                   -> optionsMap[setting] = eisOptions
                Command.STEALTH_MODE          -> optionsMap[setting] = stealthModeOptions
                Command.AUTO_IR               -> optionsMap[setting] = infraredLedOptions
                Command.WIFI_BAND             -> optionsMap[setting] = wifiBandOptions
                Command.WIFI_SSID             -> optionsMap[setting] = wifiSSIDOptions
                Command.WIFI_PASSWORD         -> optionsMap[setting] = wifiPassOptions
                Command.TIME_SYNC             -> optionsMap[setting] = timeSyncOptions
                Command.FIRMWARE_VERSION      -> optionsMap[setting] = fwOptions
                Command.LED_INDICATOR         -> optionsMap[setting] = ledInfraredOptions
                Command.BUZZER                -> optionsMap[setting] = buzzerModeOptions
                Command.RESET                 -> optionsMap[setting] = timeSyncOptions
                Command.TIME_LAPSE            -> optionsMap[setting] = timeLapseOptions
                Command.SHAKE_START           -> optionsMap[setting] = shakeOpenOptions
            }
        }
    }

    fun getSettingOptions(id: String) : ArrayList<String> {
        return when (id) {
            Command.RESOLUTION   -> resolutionOptions
            Command.VIDEO_LENGTH -> videoLengthOptions
            Command.MICROPHONE   -> microphoneOptions
            Command.TIME_LAPSE   -> timeLapseOptions
            else                 -> resolutionOptions
        }
    }

    private fun addSettings() {
        getSettings().forEach {
            addSetting(it)
        }
    }

    private fun addSetting(setting: String) {
        settingList.add(setting)
    }

    open fun addSystemSettings() {
        addSetting(Command.TIME_SYNC)
        addSetting(Command.FIRMWARE_VERSION)
    }

    open fun getSettings(): ArrayList<String> {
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
            Command.WIFI_SSID,
            Command.WIFI_PASSWORD,
            Command.LED_INDICATOR,
            Command.RESET,
            Command.TIME_LAPSE,
            Command.SHAKE_START,
            Command.BUZZER
        )
    }

    fun getVersion(version: String): Int {
        return VersionUtils.numberOf(version)
    }

    open fun isPlayTmpFile(fwVersion: String): Boolean {
        return isTmpFileAvailable
    }

    open fun useNativeAudioCommand(fwVersion: String): Boolean {
        return false
    }

    open fun useUnicode(fwVersion: String): Boolean {
        return false
    }

    open fun supportSetting(fwVersion: String, setting: String): Boolean {
        return true
    }

    open fun support20min(setting: Int): Boolean {
        if(setting==3){
            videoLengthOptions = arrayListOf("three_minutes", "five_minutes", "ten_minutes" , "ten2_minutes")
        }
        return true
    }
}
