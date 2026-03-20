package com.transcend.bcr.command

import com.transcend.bcr.constant.AppConst
import com.transcend.bcr.constant.Model
import com.transcend.bcr.home.DPBInfo

object UsbModelCommand {
    const val type = AppConst.CMD_USB
    fun getCommand(cmdName: String): UsbCommandObj {
        if(DPBInfo.model==Model.DPB10D){
            return when (cmdName) {
                /** Setting service */
                Command.RESOLUTION          -> UsbCommandObj(type,true, 0x00)
                Command.BUFFER_LENGTH       -> UsbCommandObj(type,true, 0x03)
                Command.LOOP_RECORD         -> UsbCommandObj(type,true, 0x01)
                Command.VIDEO_LENGTH        -> UsbCommandObj(type,true, 0x02)
                Command.MICROPHONE          -> UsbCommandObj(type,true, 0x04)
                Command.STEALTH_MODE        -> UsbCommandObj(type,true, 0x05)
                Command.AUTO_IR             -> UsbCommandObj(type,true, 0x06)
                Command.VIDEO_STAMP         -> UsbCommandObj(type,true, 0x07)
                Command.VIDEO_LABEL         -> UsbCommandObj(type,true, 0x08)
                Command.LIGHT_FREQUENCY     -> UsbCommandObj(type,true, 0x09)
                Command.GET_DEVICE          -> UsbCommandObj(type,true, 0x0E)
                Command.DATE_TIME           -> UsbCommandObj(type,true, 0x0B)
                Command.DATE_FORMAT         -> UsbCommandObj(type,true, 0x0C)
                Command.TIME_FORMAT         -> UsbCommandObj(type,true, 0x0D)
                Command.WATERMARK           -> UsbCommandObj(type,true, 0x12)
                Command.LED_INDICATOR       -> UsbCommandObj(type,true, 0x2F)
                Command.BUZZER              -> UsbCommandObj(type,true, 0x30)
                Command.FIRMWARE_VERSION    -> UsbCommandObj(type,true, 0x11)
                Command.RESET               -> UsbCommandObj(type,true, 0x46)
                Command.EIS                 -> UsbCommandObj(type,true, 0x0A)
                Command.TIME_LAPSE          -> UsbCommandObj(type,true, 0x51)
                Command.SHAKE_START         -> UsbCommandObj(type,true, 0x50)
                Command.AUTO_MODE           -> UsbCommandObj(type,true, 0x50)
                Command.TIME_SYNC           -> UsbCommandObj(type,true, 0x0B)
                Command.AUTO_TRIGGER        -> UsbCommandObj(type,true, 0x37)
                else                        -> UsbCommandObj(type,true, 0x00)
            }
        }else{
            return when (cmdName) {
                /** Setting service */
                Command.RESOLUTION          -> UsbCommandObj(type,true, 0x00)
                Command.LOOP_RECORD         -> UsbCommandObj(type,true, 0x01)
                Command.VIDEO_LENGTH        -> UsbCommandObj(type,true, 0x02)
                Command.MICROPHONE          -> UsbCommandObj(type,true, 0x04)
                Command.AUTO_IR             -> UsbCommandObj(type,true, 0x06)
                Command.VIDEO_STAMP         -> UsbCommandObj(type,true, 0x07)
                Command.VIDEO_LABEL         -> UsbCommandObj(type,true, 0x08)
                Command.LIGHT_FREQUENCY     -> UsbCommandObj(type,true, 0x09)
                Command.GET_DEVICE          -> UsbCommandObj(type,true, 0x0E)
                Command.DATE_TIME           -> UsbCommandObj(type,true, 0x0B)
                Command.DATE_FORMAT         -> UsbCommandObj(type,true, 0x0C)
                Command.TIME_FORMAT         -> UsbCommandObj(type,true, 0x0D)
                Command.WATERMARK           -> UsbCommandObj(type,true, 0x12)
                Command.LED_INDICATOR       -> UsbCommandObj(type,true, 0x21)
                Command.BUZZER              -> UsbCommandObj(type,true, 0x22)
                Command.FIRMWARE_VERSION    -> UsbCommandObj(type,true, 0x11)
                else                        -> UsbCommandObj(type,true, 0x00)
            }
        }

    }
}