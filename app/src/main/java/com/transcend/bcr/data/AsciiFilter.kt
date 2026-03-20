package com.transcend.bcr.data

import android.text.InputFilter
import android.text.Spanned

class AsciiFilter: InputFilter {
    override fun filter(
        source: CharSequence,
        start: Int,
        end: Int,
        dest: Spanned?,
        dstart: Int,
        dend: Int
    ): CharSequence? {
        return if (filterByAcceptingAsciiCode(source, start, end)) "" else null
    }

    private fun filterByAcceptingAsciiCode(source: CharSequence, start: Int, end: Int): Boolean {
        for (index in start until end) if (without(source, index)) return true
        return false
    }

    private fun without(source: CharSequence, index: Int): Boolean {
        return !within(source, index)
    }

    private fun within(source: CharSequence, index: Int): Boolean {
        val asciiCode = Character.codePointAt(source, index)
        return asciiTable.start <= asciiCode && asciiCode <= asciiTable.end
    }

    private val asciiTable = Range(0, 255) // [0, 255]


    private class Range(val start: Int, val end: Int)
}