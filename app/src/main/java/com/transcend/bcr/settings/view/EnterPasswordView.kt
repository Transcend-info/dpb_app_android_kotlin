package com.transcend.bcr.settings.view

import android.content.Context
import android.graphics.Color
import android.graphics.PorterDuff
import android.text.InputType
import android.text.SpannableString
import android.text.Spanned
import android.text.style.AbsoluteSizeSpan
import android.view.ViewGroup
import android.widget.*
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import com.transcend.bcr.R
import com.transcend.bcr.command.Command
import com.transcend.bcr.data.Colors
import com.transcend.bcr.data.VideoLabelFilter
import com.transcend.bcr.view.EditView
import kotlin.math.roundToInt


class EnterPasswordView(context: Context): LinearLayout(context){
    private val MP = ViewGroup.LayoutParams.MATCH_PARENT
    private val WC = ViewGroup.LayoutParams.WRAP_CONTENT

    interface OnEditListener {
        fun onEditChanged(valid: Boolean)
    }

    private var icon: ImageView? = null
    private var editView: EditView? = null
    private var textView: TextView? = null

    private var colors: Colors? = null
    private var listener: OnEditListener? = null
    var type : String = Command.VIDEO_LABEL

    init {
        initChildren()
    }

    fun setOnEditListener(listener: OnEditListener?) {
        this.listener = listener
    }

    fun isValid() : Boolean{
        return isValidWord
    }

    fun setText(ssid: CharSequence) {
        editView?.setText(ssid)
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
        addIcon(layout)
        addEditView(layout)
    }

    private fun addIcon(parent: RelativeLayout) {
        val margin = getMargin(R.dimen.layout_margin)
        icon = ImageView(context)
        icon?.id = icon.hashCode()
        icon?.setImageDrawable(ResourcesCompat.getDrawable(resources, R.drawable.ic_wifi_lock_grey, null))
        icon?.setColorFilter(
            ContextCompat.getColor(context, R.color.dialogPrimaryColor),
            PorterDuff.Mode.SRC_ATOP
        )
        parent.addView(icon, WC, WC)
        val lp = icon?.layoutParams as RelativeLayout.LayoutParams
        lp.addRule(RelativeLayout.ALIGN_PARENT_LEFT)
        lp.addRule(RelativeLayout.CENTER_VERTICAL)
        lp.rightMargin = margin / 3
        lp.leftMargin = lp.rightMargin
    }
    var isValidWord = false
    private fun addEditView(parent: RelativeLayout) {
        editView = EditView(context)
        editView?.inputType = InputType.TYPE_CLASS_TEXT
        editView?.setOnTextListener(object : EditView.OnTextListener {
            override fun onTextChanged(text: CharSequence?) {
                if (!isValid(text)) {
                    isValidWord = false
                    onEditChanged(false)
                } else {
                    isValidWord = true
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
        editView?.filters =  arrayOf(VideoLabelFilter())
    }

    private fun onEditChanged(valid: Boolean) {
        if (null != listener) listener?.onEditChanged(valid)
    }

    private fun isValid(label: CharSequence?): Boolean {
        return if (isEmpty(label)) false else isWithin(label, 8, 16)
    }

    private fun isEmpty(s: CharSequence?): Boolean {
        return null == s || s.isEmpty()
    }

    private fun isWithin(s: CharSequence?, min: Int, max: Int): Boolean {
        return s?.length in min..max
    }

    private fun getMargin(resId: Int): Int {
        val margin: Float = context.resources.getDimension(resId)
        return margin.roundToInt()
    }
}