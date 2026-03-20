package com.transcend.bcr.data

import com.transcend.bcr.view.ToolUtils

class Colors {
    val primary: Int
    val secondary: Int

    constructor(primary: Int, secondary: Int) {
        this.primary = primary
        this.secondary = secondary
    }

    constructor(primary: Int) {
        this.primary = primary
        secondary = ToolUtils.dimColor(primary)
    }
}