package com.transcend.bcr.data

import android.text.InputFilter
import android.text.Spanned

class SkipSpaceFilter: InputFilter {
    override fun filter(
        source: CharSequence,
        start: Int,
        end: Int,
        dest: Spanned?,
        dstart: Int,
        dend: Int
    ): CharSequence? {
        return if (filterBySkippingSpace(source, start, end)) "" else null
    }

    private fun filterBySkippingSpace(source: CharSequence, start: Int, end: Int): Boolean {
        for (index in start until end) if (hasSpaceChar(source, index)) return true
        return false
    }

    private fun hasSpaceChar(source: CharSequence, index: Int): Boolean {
        val space = ' '
        val c = source[index]
        return if (c == space) true else false
    }
}