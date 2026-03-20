package com.transcend.bcr.browser.view

import android.content.Context
import android.graphics.Color
import android.text.InputType
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.RelativeLayout
import androidx.core.content.ContextCompat
import com.transcend.bcr.R
import com.transcend.bcr.data.Colors


class RenameFileView(context: Context): LinearLayout(context){
    private val MP = ViewGroup.LayoutParams.MATCH_PARENT
    private val WC = ViewGroup.LayoutParams.WRAP_CONTENT
    private val MAX_NAME_LENGTH = 64

    interface OnEditListener {
        fun onEditChanged(valid: Boolean)
    }

    private var icon: ImageView? = null
    private var editView: EditView? = null

    private var colors: Colors? = null
    private var listener: OnEditListener? = null


    init {
        initChildren()
    }

    fun setOnEditListener(listener: OnEditListener?) {
        this.listener = listener
    }

    fun setText(ssid: CharSequence) {
        editView?.setText(ssid)
        editView?.setSelection(ssid.length)
        editView?.setTextColor(ContextCompat.getColor(context, R.color.textColor))
    }

    fun getLabel(): String? {
        return editView?.text.toString().trim()
    }

    private fun initChildren() {
        colors = Colors(ContextCompat.getColor(context, R.color.dialogPrimaryColor), Color.LTGRAY)
        orientation = VERTICAL
        addView(this)
    }

    private fun addView(parent: LinearLayout) {
        val layout = RelativeLayout(context)
        parent.addView(layout, MP, WC)
        val lp = layout.layoutParams as LayoutParams
        lp.weight = 1f
        addEditView(layout)
    }

    private fun addEditView(parent: RelativeLayout) {
        editView = EditView(context)
        editView?.inputType = InputType.TYPE_CLASS_TEXT
        editView?.setOnTextListener(object : EditView.OnTextListener {
            override fun onTextChanged(text: CharSequence?) {
                if (isInValid(text)) {
                    onEditChanged(false)
                } else {
                    onEditChanged(true)
                }
            }
        })
        parent.addView(editView, MP, WC)
        val lp = editView?.layoutParams as RelativeLayout.LayoutParams
        icon?.apply {
            lp.addRule(RelativeLayout.RIGHT_OF, this.id)
            lp.addRule(RelativeLayout.CENTER_VERTICAL)
        }
    }

    private fun onEditChanged(valid: Boolean) {
        if (null != listener) listener?.onEditChanged(valid)
    }

    private fun isInValid(label: CharSequence?): Boolean {
        return isEmpty(label) || isOverLength(label, MAX_NAME_LENGTH)
    }

    private fun isEmpty(s: CharSequence?): Boolean {
        return null == s || s.isEmpty()
    }

    private fun isOverLength(s: CharSequence?, maxLen: Int): Boolean {
        return s?.length!! > maxLen
    }
}