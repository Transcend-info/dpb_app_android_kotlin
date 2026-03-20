package com.transcend.bcr.data

import android.text.InputFilter
import android.text.Spanned

class VideoLabelFilter: InputFilter {
    override fun filter(
        source: CharSequence,
        start: Int,
        end: Int,
        dest: Spanned?,
        dstart: Int,
        dend: Int
    ): CharSequence? {
        for (index in start until end) if (!isNumber(source, index)) return ""
        return null
    }

    private fun isNumber(source: CharSequence, index: Int): Boolean {
        val asciiCode = Character.codePointAt(source, index)
        return asciiCode in 65..90 ||
                asciiCode in 97..122 ||
                asciiCode in 48..57 ||
                asciiCode == 95 ||
                asciiCode == 32
    }
}