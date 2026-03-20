package com.transcend.bcr.data


class DateTime {
    val date: Int
    val time: Int

    @JvmOverloads
    constructor(date: Int = 0, time: Int = 0) {
        this.date = date
        this.time = time
    }
}
