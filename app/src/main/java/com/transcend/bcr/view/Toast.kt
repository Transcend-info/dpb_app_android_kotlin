package com.transcend.bcr.view

import android.content.Context
import android.view.Gravity
import android.widget.Toast

class Toast {
    private var toast: Toast? = null

    fun show(context: Context, strId: Int) {
        cancelToast()
        showToast(context, strId)
    }

    fun show(context: Context, text: CharSequence?) {
        if (isEmpty(text)) return
        cancelToast()
        showToast(context, text)
    }

    private fun showToast(context: Context, strId: Int) {
        toast = newToast(context, strId)
        toast?.setGravity(Gravity.CENTER, 0, 0)
        toast?.show()
    }

    private fun showToast(
        context: Context,
        text: CharSequence?
    ) {
        toast = newToast(context, text)
        toast?.setGravity(Gravity.CENTER, 0, 0)
        toast?.show()
    }

    private fun newToast(context: Context, strId: Int): Toast? {
        return Toast.makeText(context, strId, Toast.LENGTH_SHORT)
    }

    private fun newToast(
        context: Context,
        text: CharSequence?
    ): Toast? {
        return Toast.makeText(context, text, Toast.LENGTH_SHORT)
    }

    private fun cancelToast() {
        toast?.cancel()
    }

    private fun isEmpty(text: CharSequence?): Boolean {
        return null == text || text.isEmpty()
    }
}