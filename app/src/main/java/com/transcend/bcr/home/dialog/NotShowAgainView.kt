package com.transcend.bcr.home.dialog

import android.content.Context
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import com.transcend.bcr.R
import kotlin.math.roundToInt
import android.graphics.Color
import android.widget.*
import com.transcend.bcr.data.Colors
import com.transcend.bcr.preference.AppPref


open class NotShowAgainView(context: Context): LinearLayout(context){
    private val MP = ViewGroup.LayoutParams.MATCH_PARENT
    private val WC = ViewGroup.LayoutParams.WRAP_CONTENT

    private var checkBox: CheckBox? = null
    private var textView: TextView? = null

    private var colors: Colors? = null

    init {
        initChildren()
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
        addCheckbox(layout)
        addText(layout)
    }

    private fun addCheckbox(parent: RelativeLayout) {
        val margin = getMargin(R.dimen.layout_margin)
        checkBox = CheckBox(context)
        parent.addView(checkBox, WC, WC)
        val lp = checkBox?.layoutParams as RelativeLayout.LayoutParams
        lp.addRule(RelativeLayout.ALIGN_PARENT_LEFT)
        lp.addRule(RelativeLayout.CENTER_VERTICAL)
        lp.rightMargin = margin / 3
        lp.leftMargin = lp.rightMargin
        checkBox?.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked) {
                AppPref.setAlwaysRemindGPSFromPhone(context, false)
            } else {
                AppPref.setAlwaysRemindGPSFromPhone(context, true)
            }
         }
    }

    private fun addText(parent: RelativeLayout) {
        textView = TextView(context)
        parent.addView(textView, MP, WC)
        val lp = textView?.layoutParams as RelativeLayout.LayoutParams
        checkBox?.id?.let {
            lp.addRule(RelativeLayout.RIGHT_OF, it)
            lp.addRule(RelativeLayout.CENTER_VERTICAL)
        }
        lp.leftMargin = 100
        textView?.text = context.getString(R.string.sync_gps_dialog_not_show_again)
    }

    private fun getMargin(resId: Int): Int {
        val margin: Float = context.resources.getDimension(resId)
        return margin.roundToInt()
    }
}