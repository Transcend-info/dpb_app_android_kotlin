package com.transcend.bcr.home.dialog

import android.content.Context
import android.content.DialogInterface
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import com.transcend.bcr.R
import com.transcend.bcr.view.BaseDialog

abstract class SyncGPSDialog(var context: Context): BaseDialog() {
    abstract fun onConfirm()
    abstract fun onCancel()

    private var dialog: AlertDialog? = null
    private var contentView: LinearLayout? = null
    private var notShowAgainView: NotShowAgainView? = null
    private var content: TextView? = null

    init {
        initChildren()
    }

    fun show() {
        dialog?.show()
    }

    fun dismiss() {
        dialog?.dismiss()
    }

    private fun initChildren() {
        dialog = buildDialog()
        addContentView(dialog)
    }

    private fun buildDialog(): AlertDialog? {
        val builder = AlertDialog.Builder(context,R.style.AppAlertDialog)
        dialog = builder.create()
        dialog?.setTitle(R.string.sync_gps_dialog_title)
        dialog?.setButton(
            DialogInterface.BUTTON_POSITIVE, context.resources.getString(R.string.sync_gps_dialog_enable)
        ) { dialog, _ ->
            onConfirm()
            dialog.dismiss()
        }
        dialog?.setButton(
            DialogInterface.BUTTON_NEGATIVE, context.resources.getString(R.string.cancel)
        ) { dialog, _ ->
            onCancel()
            dialog.cancel()
        }
        dialog?.setCanceledOnTouchOutside(false)
        dialog?.setCancelable(true)
        return dialog
    }

    private fun addContentView(dlg: AlertDialog?) {
        val dx = getSize(context, 26)
        val dy = dx / 2
        contentView = LinearLayout(context)
        contentView?.orientation = LinearLayout.VERTICAL
        contentView?.apply {
            addContent(this)
            addCheckboxView(this)
        }
        dlg?.setView(contentView, dx, dy, dx, dy)
    }

    private fun addContent(view: LinearLayout) {
        content = TextView(context)
        content?.text = context.resources.getString(R.string.sync_gps_dialog_content)
        content?.textSize = 16F
        view?.addView(content)
    }

    private fun addCheckboxView(view: LinearLayout) {
        notShowAgainView = NotShowAgainView(context)
        notShowAgainView?.setPadding(0, 50, 0, 0)
        view.addView(notShowAgainView)
    }
}