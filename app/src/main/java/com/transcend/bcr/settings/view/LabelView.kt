package com.transcend.bcr.settings.view

import android.content.Context
import android.graphics.Color
import android.text.TextUtils
import android.view.Gravity
import android.view.ViewGroup
import android.widget.RelativeLayout
import android.widget.TextView
import com.balysv.materialripple.MaterialRippleLayout
import com.transcend.bcr.R
import com.transcend.bcr.data.Colors
import kotlin.math.roundToInt

class LabelView(context: Context): MaterialRippleLayout(context) {
    private val MP = ViewGroup.LayoutParams.MATCH_PARENT
    private val WC = ViewGroup.LayoutParams.WRAP_CONTENT

    private var layout: RelativeLayout? = null
    private var title: TextView? = null
    private val colors = Colors(Color.BLACK)

    init {
        initChildren()
    }

    fun getUID(): Int? {
        return layout?.id
    }

    fun setUID(uid: Int) {
        layout?.id = uid
    }

    fun setText(text: CharSequence?) {
        title?.text = text
    }

    fun setEnabled() {
        title?.setTextColor(colors.primary)
    }

    fun setDisabled() {
        title?.setTextColor(colors.secondary)
    }

    fun setListener(listener: OnClickListener?) {
        title?.setOnClickListener(listener)
    }

    private fun initChildren() {
        layout = getRipple(this)
        addTitle(layout)
    }

    private fun getRipple(parent: MaterialRippleLayout): RelativeLayout? {
        val body = RelativeLayout(context)
        parent.addView(body, MP, WC)
        val margin = getMargin(R.dimen.layout_margin)
        val lp = body.layoutParams as LayoutParams
        lp.bottomMargin = margin * 2 / 3
        lp.topMargin = lp.bottomMargin
        return body
    }

    private fun addTitle(parent: RelativeLayout?) {
        title = TextView(context)
        title?.id = title.hashCode()
        title?.setTextAppearance(context, DialogTextStyle.TEXT_SUBTITLE)
        title?.ellipsize = TextUtils.TruncateAt.MARQUEE
        title?.gravity = Gravity.CENTER
        title?.setTextColor(colors.primary)
        title?.maxLines = 3
        parent?.addView(title, MP, WC)
    }

    private fun getMargin(resId: Int): Int {
        val margin: Float = context.resources.getDimension(resId)
        return margin.roundToInt()
    }
}