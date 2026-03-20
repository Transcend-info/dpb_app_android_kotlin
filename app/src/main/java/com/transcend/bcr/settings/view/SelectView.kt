package com.transcend.bcr.settings.view

import android.content.Context
import android.graphics.Color
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import com.transcend.bcr.utils.ToolUtils.getSize
import java.util.*

class SelectView(context: Context, private val labels: ArrayList<String>): LinearLayout(context) {
    private val MP = ViewGroup.LayoutParams.MATCH_PARENT
    private val WC = ViewGroup.LayoutParams.WRAP_CONTENT

    private val btnList = ArrayList<LabelButton>()
    private var position = 0
    private var disableBtnId = -1

    init {
        initChildren()
    }

    fun setCurrentPosition(position: Int) {
        setCurrentButton(position)
    }

    fun getCurrentPosition(): Int {
        return position
    }

    fun disableFirstButton(value: Boolean) {
        disableBtnId = if (value) {
            0
        } else {
            -1
        }
    }

    private fun initChildren() {
        for (i in 0 until labels.size) {
            if (i != 0) {
                addSplit(this)
            }
            var btn = addLabelButton(this, i)
            btn?.setText(labels[i])
            if (btn != null) {
                btnList.add(btn)
            }
        }
    }

    private fun addLabelButton(parent: LinearLayout, id: Int): LabelButton? {
        val btn = LabelButton(context)
        btn.setOnTapListener(object : OnClickListener {
            override fun onClick(view: View) {
                if (disableBtnId != null && disableBtnId == id) {

                } else {
                    setCurrentButton(getUID(view))
                }
            }

            private fun getUID(view: View): Int {
                return view.id
            }
        })
        btn.setUID(id)
        parent.addView(btn, MP, WC)
        val lp = btn.layoutParams as LayoutParams
        lp.weight = 1f
        return btn
    }

    private fun addSplit(parent: LinearLayout): View? {
        val split = View(context)
        split.setBackgroundColor(Color.TRANSPARENT)
        parent.addView(split, 1, MP)
        val lp = split.layoutParams as LayoutParams
        lp.rightMargin = getSize(context, 2)
        lp.leftMargin = lp.rightMargin
        return split
    }

    private fun setCurrentButton(uid: Int) {
        position = uid
        refreshButtons(uid)
    }

    private fun refreshButtons(uid: Int) {
        for (btn in btnList) {
            if (btn.getUID() === uid) btn.setEnabled() else btn.setDisabled()
        }
    }
}
