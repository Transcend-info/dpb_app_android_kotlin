package com.transcend.bcr.utils

import com.transcend.bcr.command.BleModelCommand
import com.transcend.bcr.command.Command
import java.lang.Exception
import java.text.DecimalFormat

object DataUtils {
    fun hexStrToByteArray(s: String): ByteArray? {
        val len = s.length
        val data = ByteArray(len / 2)
        var i = 0
        while (i < len) {
            data[i / 2] = ((Character.digit(s[i], 16) shl 4) + Character.digit(s[i + 1], 16)).toByte()
            i += 2
        }
        return data
    }

    fun hexToString(s: String): Int? {
        val data = (Character.digit(s[0], 16) shl 4) + Character.digit(s[0 + 1], 16)
        return data
    }

    fun StrToByteArray(s: String): ByteArray? {
        val data = s.toByteArray()
        return data
    }

    fun getAsciiFromString(packetID: Int, input: String, totalLength: Int): String {
        val builder = StringBuilder("")
        if (packetID == 0) {
            builder.append("00")
            builder.append(String.format("%02x", totalLength))
        } else {
            builder.append("0$packetID")
        }
        for (byte in input.toByteArray()) {
            builder.append(String.format("%02x", byte))
        }
        return builder.toString()
    }

    fun getHexString(value: String): String {
        return try {
            if (value.toInt() < 10) {
                "00010$value"
            } else if(value.toInt() in 10..15) {
                "00010" + "%X".format(value.toInt())
            } else {
                "0001" + "%X".format(value.toInt())
            }
        } catch (e: Exception) {
            "000100"
        }
    }

    fun byteArrayToStr(data: ByteArray): String? {
        if (data.size < 3) {
            return ""
        }
        val length = data[1].toInt()
        val strArray = ByteArray(length)
        for (i in 0 until length) {
            if ((2 + i) >= data.size) {
                return null
            }
            strArray[i] = data[2 + i]
        }
        return String(strArray)
    }

    fun isStringType(uuid: String): Boolean {
        return uuid == BleModelCommand.getCommand(Command.VIDEO_LABEL).getCmd ||
                uuid == BleModelCommand.getCommand(Command.DATE_TIME).getCmd ||
                uuid == BleModelCommand.getCommand(Command.WIFI_SSID).getCmd ||
                uuid == BleModelCommand.getCommand(Command.WIFI_PASSWORD).getCmd ||
                uuid == BleModelCommand.getCommand(Command.DEVICE_NAME).getCmd ||
                uuid == BleModelCommand.getCommand(Command.GPS_DATA).getCmd ||
                uuid == BleModelCommand.getCommand(Command.DEVICE_MODEL).getCmd ||
                uuid == BleModelCommand.getCommand(Command.FIRMWARE_VERSION).getCmd ||
                uuid == BleModelCommand.getCommand(Command.SDCARD_AVAILABLE).getCmd ||
                uuid == BleModelCommand.getCommand(Command.WO_INFO).getCmd ||
                uuid == BleModelCommand.getCommand(Command.PID).getCmd ||
                uuid == BleModelCommand.getCommand(Command.BATTERY_STATUS).getCmd
    }

    fun getByte(number: Long): String {
        val KB: Long = 1000 // 1024
        val MB = KB * KB
        val GB = MB * KB
        val TB = GB * KB
        val dividers = longArrayOf(TB, GB, MB, KB, 1)
        val units = arrayOf("TB", "GB", "MB", "KB", "B")
        for (i in dividers.indices) {
            if (number >= dividers[i]) {
                val result = number.toDouble() / dividers[i].toDouble()
                val df = DecimalFormat("#,##0.##")
                df.applyPattern("0.00")
                return df.format(result) + " " + units[i]
            }
        }
        return "0B"
    }

    fun textToUnicode(text: String): String {
        val inputLength = text.length
        val uniNumStr = if (inputLength < 16) {
            "0" + Integer.toHexString(inputLength)
        } else {
            Integer.toHexString(inputLength) + ""
        }
        var output = uniNumStr + stringToUnicode(text)
        output = output.replace("\\\\u".toRegex(), "")
        return output
    }

    fun unicodeToText(text: String): String {
        val rawText = text.substring(2, text.length)
        var newText = ""
        val length = rawText.length / 4
        for (i in 0 until length) {
            if (length > 0) {
                newText = newText + "\\u" + rawText.substring(i * 4, i * 4 + 4)
            }
        }
        newText = multiUnicodeToString(newText)
        return newText
    }

    private fun multiUnicodeToString(all: String): String {
        val temp = all.replace("\\u", " ").trim { it <= ' ' }.split(" ").toTypedArray()
        val uts = java.lang.StringBuilder()
        for (i in temp.indices) {
            uts.append(singleUnicodeToString(temp[i]))
        }
        return uts.toString()
    }

    private fun singleUnicodeToString(un: String): String? {
        val s = try {
            un.replace("\\u", "").toInt(16).toChar()
        } catch (ex: Exception) {
            return ""
        }
        return Character.toString(s)
    }

    private fun stringToUnicode(s: String): String {
        val temp = s.toCharArray()
        val un = java.lang.StringBuilder()
        for (t in temp) {
            un.append(charToUnicode(t))
        }
        return un.toString()
    }

    private fun charToUnicode(c: Char): String? {
        val i = c.toInt()
        val temp = Integer.toHexString(i)
        val un = java.lang.StringBuilder(temp)
        while (un.length < 4) {
            un.insert(0, 0)
        }
        un.insert(0, "\\u")
        return un.toString()
    }
}