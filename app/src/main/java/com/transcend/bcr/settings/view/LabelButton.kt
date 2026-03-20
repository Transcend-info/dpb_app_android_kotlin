package com.transcend.bcr.settings.view

import android.content.Context
import android.view.ViewGroup
import android.widget.LinearLayout
import com.transcend.bcr.data.Colors

class LabelButton(context: Context): LinearLayout(context) {
    private val MP = ViewGroup.LayoutParams.MATCH_PARENT

    private var labelView: LabelView? = null
    private val colors: Colors = Colors(-0x111112)

    init {
        initChildren()
    }

    private fun initChildren() {
        setBackgroundColor(colors.primary)
        addLabelView(this)
    }

    private fun addLabelView(parent: LinearLayout) {
        labelView = LabelView(context)
        parent.addView(labelView, MP, MP)
    }

    fun getUID(): Int? {
        return labelView?.getUID()
    }

    fun setUID(uid: Int) {
        labelView?.setUID(uid)
    }

    fun setText(text: CharSequence?) {
        labelView?.setText(text)
    }

    fun setOnTapListener(listener: OnClickListener) {
        labelView?.setOnClickListener(listener)
    }

    fun setEnabled() {
        labelView?.setEnabled()
        setBackgroundColor(colors.primary)
    }

    fun setDisabled() {
        labelView?.setDisabled()
        setBackgroundColor(colors.secondary)
    }

    fun setLabelVisibility(show: Int) {
        //labelView?.visibility = show
    }
}