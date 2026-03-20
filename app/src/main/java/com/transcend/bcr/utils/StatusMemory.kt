package com.transcend.bcr.utils

class StatusMemory {
    val value: Int
    var max: Int = RecordTime.MAX_DPB20_FHD

    constructor(value: Int) {
        this.value = value
    }

    constructor(value: Int, max: Int) {
        this.value = value
        this.max = max
    }

    val isExhausted: Boolean
        get() = value <= 361

    //return 361 < value && value <= 1441;
    val isLow: Boolean
        get() =//return 361 < value && value <= 1441;
            361 < value && value <= max * 0.25

    val isMedium: Boolean
        get() = max * 0.25 < value && value <= max * 0.7

    val isHigh: Boolean
        get() = value > max * 0.7
}