package com.transcend.bcr.settings

import com.transcend.bcr.R
import com.transcend.bcr.command.Command


class SettingItem (val id: String,
                   var options: ArrayList<String>) {
    val nameRes =
        when (id) {
            Command.RESOLUTION            -> R.string.settings_entry_resolution
            Command.VIDEO_LENGTH          -> R.string.settings_entry_video_length
            Command.MICROPHONE            -> R.string.settings_entry_microphone
            Command.LOOP_RECORD           -> R.string.settings_entry_video_looping
            Command.LIGHT_FREQUENCY       -> R.string.settings_entry_light_frequency
            Command.AUTO_RECORD           -> R.string.default_recording_mode
            Command.AUTO_TRIGGER          -> R.string.default_recording_mode
            Command.BUFFER_LENGTH         -> R.string.buffered_video_length
            Command.VIDEO_STAMP           -> R.string.settings_entry_video_stamp
            Command.VIDEO_LABEL           -> R.string.settings_entry_video_label
            Command.DATE_FORMAT           -> R.string.settings_entry_date_time_format
            Command.WATERMARK             -> R.string.settings_entry_watermark
            Command.EIS                   -> R.string.settings_entry_eis
            Command.STEALTH_MODE          -> R.string.settings_entry_stealth_mode
            Command.AUTO_IR               -> R.string.settings_entry_infrared_led
            Command.WIFI_BAND             -> R.string.settings_entry_wifi_band
            Command.WIFI_SSID             -> R.string.settings_entry_wifi_pass_ssid
            //Command.WIFI_PASSWORD         -> R.string.settings_entry_wifi_pass_ssid
            Command.TIME_SYNC             -> R.string.settings_entry_synctime
            Command.FIRMWARE_VERSION      -> R.string.firmware_version
            Command.LED_INDICATOR         -> R.string.settings_entry_led
            Command.BUZZER                -> R.string.settings_entry_buzzer
            Command.RESET                 -> R.string.settings_reset
            Command.TIME_LAPSE            -> R.string.settings_time_lapse
            Command.SHAKE_START           -> R.string.settings_shake_stare
            else                          -> R.string.NULL
        }
}