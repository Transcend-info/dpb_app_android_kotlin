package com.transcend.bcr.utils

import java.nio.ByteBuffer

data class TimeLapse(
    val startHour: Int,
    val endHour: Int,
    val weekdays: List<Boolean>, // 星期日~星期六
    val index: Int
)

fun parseSchedule(buffer: ByteBuffer): TimeLapse {
    buffer.rewind()
    val bytes = buffer.array()
    if (bytes.size != 4) throw IllegalArgumentException("ByteBuffer 必須長度為 4")

    // 將 4 Bytes 組成 32-bit 整數，低位在右
    val combined = bytes.reversedArray().fold(0) { acc, b -> (acc shl 8) or (b.toInt() and 0xFF) }

    // 解析 index (bit0~3)
    val index = combined and 0b1111

    // 星期 bit8~14 (星期日~星期六)
    val weekdaysBits = (combined shr 8) and 0b1111111
    val weekdays = (0..6).map { i ->
        ((weekdaysBits shr i) and 1) == 1
    }

    // 開始時間 bit15~19
    val startHour = (combined shr 15) and 0b11111

    // 結束時間 bit20~24
    val endHour = (combined shr 20) and 0b11111

    return TimeLapse(
        startHour = startHour,
        endHour = endHour,
        weekdays = weekdays,
        index = index
    )
}

fun timeLapseToInt(timeLapse: TimeLapse): Int {
    var result = 0

    // index bit0~3
    result = result or (timeLapse.index and 0b1111)

    // 星期 bit8~14 (星期日~星期六)
    var weekBits = 0
    timeLapse.weekdays.forEachIndexed { i, enabled ->
        if (enabled) weekBits = weekBits or (1 shl i)
    }
    result = result or ((weekBits and 0b1111111) shl 8)

    // 開始時間 bit15~19
    result = result or ((timeLapse.startHour and 0b11111) shl 15)

    // 結束時間 bit20~24
    result = result or ((timeLapse.endHour and 0b11111) shl 20)

    return result
}


