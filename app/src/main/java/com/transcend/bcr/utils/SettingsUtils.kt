package com.transcend.bcr.utils

import android.content.Context
import com.transcend.bcr.R
import com.transcend.bcr.command.Command
import com.transcend.bcr.command.UsbCommandObj
import com.transcend.bcr.command.UsbModelCommand.type


object SettingsUtils {
    fun getSection(context: Context, id: String): String  {
        var resource = context.resources
        return when (id) {
            Command.RESOLUTION            -> resource.getString(R.string.video)
            Command.VIDEO_LENGTH          -> resource.getString(R.string.video)
            Command.MICROPHONE            -> resource.getString(R.string.video)
            Command.LOOP_RECORD           -> resource.getString(R.string.video)
            Command.LIGHT_FREQUENCY       -> resource.getString(R.string.video)
            Command.AUTO_RECORD           -> resource.getString(R.string.video)
            Command.AUTO_TRIGGER          -> resource.getString(R.string.video)
            Command.BUFFER_LENGTH         -> resource.getString(R.string.video)
            Command.VIDEO_STAMP           -> resource.getString(R.string.video_stamp)
            Command.VIDEO_LABEL           -> resource.getString(R.string.video_stamp)
            Command.DATE_FORMAT           -> resource.getString(R.string.video_stamp)
            Command.WATERMARK             -> resource.getString(R.string.video_stamp)
            Command.EIS                   -> resource.getString(R.string.device)
            Command.STEALTH_MODE          -> resource.getString(R.string.device)
            Command.AUTO_IR               -> resource.getString(R.string.device)
            Command.WIFI_BAND             -> resource.getString(R.string.device)
            Command.WIFI_SSID             -> resource.getString(R.string.device)
            Command.LED_INDICATOR         -> resource.getString(R.string.device)
            //Command.WIFI_PASSWORD       -> resource.getString(R.string.device)
            Command.BUZZER                -> resource.getString(R.string.device)
            Command.TIME_LAPSE            -> resource.getString(R.string.device)
            Command.SHAKE_START           -> resource.getString(R.string.device)
            Command.TIME_SYNC             -> resource.getString(R.string.system)
            Command.FIRMWARE_VERSION      -> resource.getString(R.string.system)
            Command.RESET                 -> resource.getString(R.string.system)
            else                          -> resource.getString(R.string.system)
        }
    }

    fun getIcon(id: String): Int {
        return when(id) {
            Command.RESOLUTION            -> R.drawable.ic_setting_resolution_grey
            Command.VIDEO_LENGTH          -> R.drawable.ic_settings_video_length_grey
            Command.MICROPHONE            -> R.drawable.ic_settings_microphone_grey
            Command.LOOP_RECORD           -> R.drawable.ic_setting_lr_grey
            Command.LIGHT_FREQUENCY       -> R.drawable.ic_settings_light_frequency_grey
            Command.AUTO_RECORD           -> R.drawable.ic_setting_recording_grey
            Command.AUTO_TRIGGER          -> R.drawable.ic_setting_recording_grey
            Command.BUFFER_LENGTH         -> R.drawable.ic_setting_bl_grey
            Command.VIDEO_STAMP           -> R.drawable.ic_settings_videostamp_grey
            Command.VIDEO_LABEL           -> R.drawable.ic_settings_videotext_grey
            Command.DATE_FORMAT           -> R.drawable.ic_settings_date_grey
            Command.WATERMARK             -> R.drawable.ic_setting_wm_grey
            Command.EIS                   -> R.drawable.ic_setting_eis_grey
            Command.STEALTH_MODE          -> R.drawable.ic_setting_stealthmode_grey
            Command.AUTO_IR               -> R.drawable.ic_setting_ir_grey
            Command.WIFI_BAND             -> R.drawable.ic_setting_wifi_grey
            Command.WIFI_SSID             -> R.drawable.ic_setting_password_grey
            Command.LED_INDICATOR         -> R.drawable.ic_setting_led_grey

            //Command.WIFI_PASSWORD       -> R.drawable.ic_setting_wifi_grey
            Command.TIME_SYNC             -> R.drawable.ic_setting_timesync_grey
            Command.FIRMWARE_VERSION      -> R.drawable.ic_settings_upgrade_firmware
            Command.BUZZER                -> R.drawable.ic_settings_volume
            Command.RESET                 -> R.drawable.ic_setting_reset
            Command.TIME_LAPSE            -> R.drawable.ic_setting_timelapse_gray
            Command.SHAKE_START           -> R.drawable.ic_setting_shake_black
            else                          -> R.drawable.ic_setting_resolution_grey
        }
    }

    fun isMultiLanguageOptions(id: String): Boolean {
        return id == Command.VIDEO_LENGTH ||
                id == Command.AUTO_RECORD ||
                id == Command.AUTO_TRIGGER ||
                id == Command.AUTO_IR ||
                id == Command.DATE_FORMAT ||
                id == Command.BUFFER_LENGTH
    }
}