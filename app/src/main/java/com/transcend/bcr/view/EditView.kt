package com.transcend.bcr.view

import android.content.Context
import android.graphics.Color
import android.text.Editable
import android.text.TextWatcher
import androidx.core.content.ContextCompat
import com.transcend.bcr.R
import com.transcend.bcr.data.AsciiFilter
import com.transcend.bcr.data.Colors
import com.transcend.bcr.data.SkipSpaceFilter
import com.transcend.bcr.data.WordFilter

class EditView (context: Context, val isSpaceAccepted: Boolean = false): androidx.appcompat.widget.AppCompatEditText(context){
    interface OnTextListener {
        fun onTextChanged(text: CharSequence?)
    }

    private val filter = arrayOf(
        AsciiFilter(),
        WordFilter()
    )

    private val filterSkipSpace = arrayOf(
        AsciiFilter(),
        WordFilter(),
        SkipSpaceFilter()
    )

    private val colors = Colors(Color.BLACK, Color.LTGRAY)
    private var listener: OnTextListener? = null

    init {
        initChildren()
    }

    fun setOnTextListener(listener: OnTextListener) {
        this.listener = listener
    }

    private fun initChildren() {
        if (isSpaceAccepted) filters = filter else filters = filterSkipSpace
        setTextColor(ContextCompat.getColor(context, R.color.textColor))
        setHintTextColor(colors.secondary)
        setOnTextWatcher()
    }

    private fun setOnTextWatcher() {
        addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable) {
                if (null != listener) listener?.onTextChanged(s)
            }
        })
    }
}