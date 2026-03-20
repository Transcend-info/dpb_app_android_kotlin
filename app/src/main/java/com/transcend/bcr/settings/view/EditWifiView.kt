package com.transcend.bcr.settings.view

import android.content.Context
import android.graphics.Color
import android.graphics.PorterDuff
import android.text.InputType
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.RelativeLayout
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import com.transcend.bcr.R
import com.transcend.bcr.data.Colors
import com.transcend.bcr.view.EditView
import kotlin.math.roundToInt

class EditWifiView(context: Context,var initPassword: Boolean): LinearLayout(context){
    private val MP = ViewGroup.LayoutParams.MATCH_PARENT
    private val WC = ViewGroup.LayoutParams.WRAP_CONTENT

    interface OnEditListener {
        fun onEditChanged(valid: Boolean)
    }

    private var iconSsid: ImageView? = null
    private var iconPass: ImageView? = null
    private var editSsid: EditView? = null
    private var editPass: EditView? = null

    private var colors: Colors? = null
    private var listener: OnEditListener? = null
    private var isSSid = false
    private var isPass = false

    //private val toast: JustToast = JustToast()

    init {
        initChildren()
    }

    fun setOnEditListener(listener: OnEditListener?) {
        this.listener = listener
    }

    fun setSsid(ssid: CharSequence) {
        editSsid?.setText(ssid)
        editSsid?.setSelection(ssid.length)
        editSsid?.setTextColor(ContextCompat.getColor(context, R.color.textColor))
    }

    fun setPass(pass: CharSequence) {
        editPass?.setText(pass)
        editPass?.setSelection(pass.length)
        editPass?.setTextColor(ContextCompat.getColor(context, R.color.textColor))
    }

    fun getSsid(): String? {
        return editSsid?.text.toString().trim()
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
        addSsidEdit(layout)
    }

    private fun addSsidIcon(parent: RelativeLayout) {
        val margin = getMargin(R.dimen.layout_margin)
        iconSsid = ImageView(context)
        iconSsid?.id = iconSsid.hashCode()
        iconSsid?.setImageDrawable(ResourcesCompat.getDrawable(resources, R.drawable.ic_action_wifi_ssid, null))
        iconSsid?.setOnClickListener { toast(R.string.msg_edit_ssid) }
        /*iconSsid?.setColorFilter(
            ContextCompat.getColor(context, R.color.dialogPrimaryColor),
            PorterDuff.Mode.SRC_ATOP
        )*/
        parent.addView(iconSsid, WC, WC)
        val lp = iconSsid?.layoutParams as RelativeLayout.LayoutParams
        lp.addRule(RelativeLayout.ALIGN_PARENT_LEFT)
        lp.addRule(RelativeLayout.CENTER_VERTICAL)
        lp.rightMargin = margin / 3
        lp.leftMargin = lp.rightMargin
        if(initPassword){
            iconSsid?.visibility = View.GONE
        }
    }

    private fun addSsidEdit(parent: RelativeLayout) {
        editSsid = EditView(context, true)
        editSsid?.setHint(R.string.title_edit_ssid)
        if(initPassword){
            editSsid?.visibility = View.GONE
            isSSid = true
        }else{
            editSsid?.inputType = InputType.TYPE_CLASS_TEXT
            editSsid?.setOnTextListener(object : EditView.OnTextListener {
                override fun onTextChanged(text: CharSequence?) {
                    isSSid = text?.let { isValidSsid(it) } == true
                    onEditChanged()
                }
            })
            parent.addView(editSsid, MP, WC)
            val lp = editSsid?.layoutParams as RelativeLayout.LayoutParams
            iconSsid?.apply {
                lp.addRule(RelativeLayout.RIGHT_OF, this.id)
                lp.addRule(RelativeLayout.CENTER_VERTICAL)
            }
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
        iconPass?.id = iconPass.hashCode()
        iconPass?.setImageDrawable(ResourcesCompat.getDrawable(resources, R.drawable.ic_action_wifi_pass, null))
        iconPass?.setOnClickListener { toast(R.string.msg_edit_pass) }
        parent.addView(iconPass, WC, WC)
        val lp = iconPass?.layoutParams as RelativeLayout.LayoutParams
        lp.addRule(RelativeLayout.ALIGN_PARENT_LEFT)
        lp.addRule(RelativeLayout.CENTER_VERTICAL)
        lp.rightMargin = margin / 3
        lp.leftMargin = lp.rightMargin
    }

    private fun addPassEdit(parent: RelativeLayout) {
        editPass = EditView(context)
        editPass?.setHint(R.string.title_edit_pass)
        editPass?.setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD)
        editPass?.setOnTextListener(object : EditView.OnTextListener {
            override fun onTextChanged(text: CharSequence?) {
                isPass = text?.let { isValidPass(it) } == true
                onEditChanged()
            }
        })

        parent.addView(editPass, MP, WC)
        val lp = editPass?.layoutParams as RelativeLayout.LayoutParams
        iconPass?.apply {
            lp.addRule(RelativeLayout.RIGHT_OF, this.id)
            lp.addRule(RelativeLayout.CENTER_VERTICAL)
        }
    }

    private fun onEditChanged() {
        setEnabledSsid(isSSid)
        setEnabledPass(isPass)
        onEditChanged(isSSid && isPass)
    }

    private fun onEditChanged(valid: Boolean) {
        if (null != listener) listener?.onEditChanged(valid)
    }

    private fun setEnabledSsid(enabled: Boolean) {
        colors?.apply {
            if (enabled) setEnabled(iconSsid, this.primary) else setEnabled(iconSsid, this.secondary)
        }
    }

    private fun setEnabledPass(enabled: Boolean) {
        colors?.apply {
            if (enabled) setEnabled(iconPass, this.primary) else setEnabled(iconPass, this.secondary)
        }
    }

    private fun setEnabled(icon: ImageView?, color: Int) {
        icon?.setColorFilter(color, PorterDuff.Mode.SRC_IN)
    }

    private fun isValidSsid(ssid: CharSequence): Boolean {
        return if (isEmpty(ssid)) false else isWithin(ssid, 1, 16)
    }

    private fun isValidPass(pass: CharSequence): Boolean {
        return if (isEmpty(pass)) false else isWithin(pass, 8, 16)
    }

    private fun isEmpty(s: CharSequence?): Boolean {
        return null == s || s.isEmpty()
    }

    private fun isWithin(s: CharSequence, min: Int, max: Int): Boolean {
        return s.length in min..max
    }

    private fun getMargin(resId: Int): Int {
        val margin: Float = context.resources.getDimension(resId)
        return margin.roundToInt()
    }

    private fun toast(strId: Int) {
        //toast.show(getContext(), strId)
    }
}