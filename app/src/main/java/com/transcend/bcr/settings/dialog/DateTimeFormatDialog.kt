package com.transcend.bcr.settings.dialog

import android.content.Context
import android.content.DialogInterface
import androidx.appcompat.app.AlertDialog
import com.transcend.bcr.R
import com.transcend.bcr.data.DateTime
import com.transcend.bcr.settings.view.DateTimeFormatView


abstract class DateTimeFormatDialog(val context: Context, var options: ArrayList<String>): BaseDialog() {
    abstract fun onApply(index: DateTime)
    private var dialog: AlertDialog? = null
    private var formatView: DateTimeFormatView? = null

    init {
        initChildren()
    }

    fun show(index: DateTime?) {
        dialog?.show()
        if (index != null) {
            formatView?.currentPosition = index
        }
    }

    private fun initChildren() {
        dialog = buildDialog()
        addFormatView(dialog)
    }

    private fun buildDialog(): AlertDialog? {
        val builder = AlertDialog.Builder(context,R.style.AppAlertDialog)
        dialog = builder.create()
        dialog?.setTitle(context.resources.getString(R.string.settings_entry_date_time_format))
        dialog?.setButton(DialogInterface.BUTTON_POSITIVE, context.resources.getString(R.string.confirm)) { dialog, _ ->
            formatView?.currentPosition?.let { onApply(it) }
            dialog.dismiss()
        }
        dialog?.setButton(DialogInterface.BUTTON_NEGATIVE, context.resources.getString(R.string.cancel)) { dialog, which -> dialog.cancel() }
        dialog?.setCanceledOnTouchOutside(false)
        dialog?.setCancelable(true)
        return dialog
    }

    private fun addFormatView(dlg: AlertDialog?) {
        val dx = getSize(context, 20)
        val dy = dx / 2
        formatView = DateTimeFormatView(context)
        formatView?.setLabels(options[0], options[1], options[2], options[3], options[4])
        dlg?.setView(formatView, dx, dy, dx, dy)
    }
}