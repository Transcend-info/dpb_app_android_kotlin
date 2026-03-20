package com.transcend.bcr.settings.view

import android.content.Context
import android.graphics.Color
import android.view.View
import android.view.View.OnClickListener
import android.view.ViewGroup
import android.widget.LinearLayout
import com.transcend.bcr.data.DateTime
import com.transcend.bcr.utils.ToolUtils.getSize
import java.util.*

class DateTimeFormatView(context: Context?) : LinearLayout(context) {
    companion object {
        private const val MP = ViewGroup.LayoutParams.MATCH_PARENT
        private const val WC = ViewGroup.LayoutParams.WRAP_CONTENT
    }

    private enum class Date {
        YMD, MDY, DMY
    }

    private enum class Time {
        HR24, AMPM
    }

    private var btnYMD: LabelButton? = null
    private var btnMDY: LabelButton? = null
    private var btnDMY: LabelButton? = null
    private var btnHR24: LabelButton? = null
    private var btnAMPM: LabelButton? = null
    private val dateList = ArrayList<LabelButton>()
    private val timeList = ArrayList<LabelButton>()
    private var date = 0
    private var time = 0

    init {
        initChildren()
    }

    var currentPosition: DateTime
        get() = DateTime(date, time)
        set(index) {
            setCurrentDate(index.date)
            setCurrentTime(index.time)
        }

    fun setLabels(a: CharSequence?, b: CharSequence?, c: CharSequence?, x: CharSequence?, y: CharSequence?) {
        btnYMD?.setText(a)
        btnMDY?.setText(b)
        btnDMY?.setText(c)
        btnHR24?.setText(x)
        btnAMPM?.setText(y)
    }

    private fun initChildren() {
        addStackDate(this)
        addSplit(this)
        addStackTime(this)
    }

    private fun addStackDate(parent: LinearLayout) {
        val stack = addStack(parent, 1)
        addButtonYMD(stack)
        addLine(stack)
        addButtonMDY(stack)
        addLine(stack)
        addButtonDMY(stack)
    }

    private fun addStackTime(parent: LinearLayout) {
        val stack = addStack(parent, 2)
        addButtonHR24(stack)
        addLine(stack)
        addButtonAMPM(stack)
    }

    private fun addButtonYMD(parent: LinearLayout) {
        btnYMD = addLabelDate(parent, Date.YMD)
    }

    private fun addButtonMDY(parent: LinearLayout) {
        btnMDY = addLabelDate(parent, Date.MDY)
    }

    private fun addButtonDMY(parent: LinearLayout) {
        btnDMY = addLabelDate(parent, Date.DMY)
    }

    private fun addButtonHR24(parent: LinearLayout) {
        btnHR24 = addLabelTime(parent, Time.HR24)
    }

    private fun addButtonAMPM(parent: LinearLayout) {
        btnAMPM = addLabelTime(parent, Time.AMPM)
    }

    private fun addLabelDate(parent: LinearLayout, date: Date): LabelButton {
        val btn = LabelButton(context)
        btn.setOnTapListener(OnClickListener { view -> setCurrentDate(getUID(view)) })
        btn.setUID(date.ordinal)
        btn.setText(date.name)
        parent.addView(btn, MP, WC)
        val lp = btn.layoutParams as LayoutParams
        lp.weight = 1f
        dateList.add(btn)
        return btn
    }

    private fun addLabelTime(parent: LinearLayout, time: Time): LabelButton {
        val btn = LabelButton(context)
        btn.setOnTapListener(OnClickListener { view -> setCurrentTime(getUID(view)) })
        btn.setUID(time.ordinal)
        btn.setText(time.name)
        parent.addView(btn, MP, WC)
        val lp = btn.layoutParams as LayoutParams
        lp.weight = 1f
        timeList.add(btn)
        return btn
    }

    private fun addStack(parent: LinearLayout, weight: Int): LinearLayout {
        val stack = LinearLayout(context)
        stack.orientation = VERTICAL
        parent.addView(stack, MP, WC)
        val lp = stack.layoutParams as LayoutParams
        lp.weight = weight.toFloat()
        return stack
    }

    private fun addLine(parent: LinearLayout): View {
        val line = View(context)
        line.setBackgroundColor(Color.TRANSPARENT)
        parent.addView(line, MP, 1)
        val lp = line.layoutParams as LayoutParams
        lp.bottomMargin = getSize(context,2)
        lp.topMargin = lp.bottomMargin
        return line
    }

    private fun addSplit(parent: LinearLayout) {
        val split = View(context)
        split.setBackgroundColor(Color.TRANSPARENT)
        parent.addView(split, 1, MP)
        val lp = split.layoutParams as LayoutParams
        lp.rightMargin = getSize(context, 2)
        lp.leftMargin = lp.rightMargin
    }

    private fun setCurrentDate(date: Int) {
        this.date = date
        refreshButtons(date, dateList)
    }

    private fun setCurrentTime(time: Int) {
        this.time = time
        refreshButtons(time, timeList)
    }

    private fun refreshButtons(uid: Int, btnList: List<LabelButton>) {
        for (btn in btnList) {
            if (btn.getUID() === uid) btn.setEnabled() else btn.setDisabled()
        }
    }

    private fun getUID(view: View): Int {
        return view.id
    }
}