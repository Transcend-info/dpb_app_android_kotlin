package com.transcend.bcr.view

import android.content.Context
import android.graphics.PorterDuff
import android.text.InputType
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.RelativeLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.transcend.bcr.R
import com.transcend.bcr.constant.AppConst
import kotlin.math.roundToInt
import android.graphics.Color
import androidx.core.content.res.ResourcesCompat
import com.transcend.bcr.data.Colors


open class WifiPasswordView(context: Context): LinearLayout(context){
    private val MP = ViewGroup.LayoutParams.MATCH_PARENT
    private val WC = ViewGroup.LayoutParams.WRAP_CONTENT

    interface OnEditListener {
        fun onEditChanged(valid: Boolean)
    }

    private var iconSsid: ImageView? = null
    private var iconPass: ImageView? = null
    private var textViewSsid: TextView? = null
    private var editPass: EditView? = null

    private var colors: Colors? = null
    private var listener: OnEditListener? = null
    private var isPass = false

    init {
        initChildren()
    }

    fun setOnEditListener(listener: OnEditListener?) {
        this.listener = listener
    }

    fun setSsid(ssid: CharSequence) {
        textViewSsid?.text = ssid
        textViewSsid?.setTextColor(ContextCompat.getColor(context, R.color.textColor))
    }

    fun setPass(pass: CharSequence) {
        editPass?.setText(pass)
        editPass?.setSelection(pass.length)
        editPass?.setTextColor(ContextCompat.getColor(context, R.color.textColor))
    }

    fun getSsid(): String? {
        return textViewSsid?.text.toString().trim()
    }

    fun getPass(): String? {
        return editPass?.text.toString().trim()
    }

    private fun initChildren() {
        colors = Colors(ContextCompat.getColor(context, R.color.dialogPrimaryColor), Color.LTGRAY)
        orientation = VERTICAL
        addSsidView(this)
        addPassView(this)
    }

    private fun addSsidView(parent: LinearLayout) {
        val layout = RelativeLayout(context)
        parent.addView(layout, MP, WC)
        val lp = layout.layoutParams as LayoutParams
        lp.weight = 1f
        addSsidIcon(layout)
        addSsidTextView(layout)
    }

    private fun addSsidIcon(parent: RelativeLayout) {
        val margin = getMargin(R.dimen.layout_margin)
        iconSsid = ImageView(context)
        if (iconSsid != null) {
            iconSsid?.id = iconSsid.hashCode()
            iconSsid?.setImageDrawable(ResourcesCompat.getDrawable(resources, R.drawable.ic_action_wifi_ssid, null))
            iconSsid?.setColorFilter(
                ContextCompat.getColor(context, R.color.dialogPrimaryColor),
                PorterDuff.Mode.SRC_ATOP
            )
            parent.addView(iconSsid, WC, WC)
            val lp = iconSsid?.layoutParams as RelativeLayout.LayoutParams
            lp.addRule(RelativeLayout.ALIGN_PARENT_LEFT)
            lp.addRule(RelativeLayout.CENTER_VERTICAL)
            lp.rightMargin = margin / 3
            lp.leftMargin = lp.rightMargin
        }
    }

    private fun addSsidTextView(parent: RelativeLayout) {
        textViewSsid = TextView(context)
        parent.addView(textViewSsid, MP, WC)
        iconSsid?.apply {
            val lp = textViewSsid?.layoutParams as RelativeLayout.LayoutParams
            lp.addRule(RelativeLayout.RIGHT_OF, this.id)
            lp.addRule(RelativeLayout.CENTER_VERTICAL)
        }
    }

    private fun addPassView(parent: LinearLayout) {
        val layout = RelativeLayout(context)
        parent.addView(layout, MP, WC)
        val lp = layout.layoutParams as LayoutParams
        lp.weight = 1f
        addPassIcon(layout)
        addPassEdit(layout)
    }

    private fun addPassIcon(parent: RelativeLayout) {
        val margin = getMargin(R.dimen.layout_margin)
        iconPass = ImageView(context)
        if (iconPass != null) {
            iconPass?.id = iconPass.hashCode()
            iconPass?.setImageDrawable(ResourcesCompat.getDrawable(resources, R.drawable.ic_action_wifi_pass, null))
            parent.addView(iconPass, WC, WC)
            val lp = iconPass?.layoutParams as RelativeLayout.LayoutParams
            lp.addRule(RelativeLayout.ALIGN_PARENT_LEFT)
            lp.addRule(RelativeLayout.CENTER_VERTICAL)
            lp.rightMargin = margin / 3
            lp.leftMargin = lp.rightMargin
        }
    }

    private fun addPassEdit(parent: RelativeLayout) {
        editPass = EditView(context)
        editPass?.setHint(R.string.title_edit_pass)
        editPass?.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
        editPass?.setOnTextListener(object : EditView.OnTextListener {
            override fun onTextChanged(text: CharSequence?) {
                isPass = text?.let { isValidPass(it) } == true
                onEditChanged()
            }
        })

        parent.addView(editPass, MP, WC)
        iconPass?.apply {
            val lp = editPass?.layoutParams as RelativeLayout.LayoutParams
            lp.addRule(RelativeLayout.RIGHT_OF, this.id)
            lp.addRule(RelativeLayout.CENTER_VERTICAL)
        }
    }

    private fun onEditChanged() {
        setEnabledPass(isPass)
        onEditChanged(isPass)
    }

    private fun onEditChanged(valid: Boolean) {
        listener?.onEditChanged(valid)
    }

    private fun setEnabledPass(enabled: Boolean) {
        colors?.apply {
            if (enabled) setEnabled(iconPass, this.primary) else setEnabled(iconPass, this.secondary)
        }
    }

    private fun setEnabled(icon: ImageView?, color: Int) {
        icon?.setColorFilter(color, PorterDuff.Mode.SRC_IN)
    }

    private fun isValidPass(pass: CharSequence): Boolean {
        return if (isEmpty(pass)) false
                else isWithin(pass, AppConst.PASSWORD_MIN_LENGTH, AppConst.PASSWORD_MAX_LENGTH) && !hasInvalidChar(pass)
    }

    private fun isEmpty(s: CharSequence?): Boolean {
        return null == s || s.isEmpty()
    }

    private fun isWithin(s: CharSequence, min: Int, max: Int): Boolean {
        return s.length in min..max
    }

    private fun hasInvalidChar(s: CharSequence): Boolean {
        return(s.contains("^") || s.contains("\\"))
    }

    private fun getMargin(resId: Int): Int {
        val margin: Float = context.resources.getDimension(resId)
        return margin.roundToInt()
    }
}