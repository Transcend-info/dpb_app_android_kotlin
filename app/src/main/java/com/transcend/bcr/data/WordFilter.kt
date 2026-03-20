package com.transcend.bcr.data

import android.text.InputFilter
import android.text.Spanned

class WordFilter: InputFilter {
    override fun filter(
        source: CharSequence,
        start: Int,
        end: Int,
        dest: Spanned?,
        dstart: Int,
        dend: Int
    ): CharSequence? {
        return if (filterByAcceptingWord(source, start, end)) "" else null
    }

    private fun filterByAcceptingWord(source: CharSequence, start: Int, end: Int): Boolean {
        for (index in start until end) {
            if (!isAccept(source, index)) return true
        }
        return false
    }

    private fun isAccept(source: CharSequence, index: Int): Boolean {
        val asciiCode = Character.codePointAt(source, index)
        return asciiCode == 32 ||
                asciiCode in 48..57 ||
                asciiCode in 64..95 ||
                asciiCode in 97..122 ||
                asciiCode == 126
    }
}