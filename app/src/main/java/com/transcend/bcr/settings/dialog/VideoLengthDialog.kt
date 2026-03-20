package com.transcend.bcr.settings.dialog

import android.content.Context
import android.content.DialogInterface
import androidx.appcompat.app.AlertDialog
import com.transcend.bcr.R
import com.transcend.bcr.settings.view.SelectView


abstract class VideoLengthDialog (var context: Context, var options: ArrayList<String>): BaseDialog() {
    abstract fun onApply(position: Int)

    private var dialog: AlertDialog? = null
    private var selectView: SelectView? = null

    init {
        initChildren()
    }

    fun show(position: Int) {
        dialog?.show()
        selectView?.setCurrentPosition(position)
    }

    private fun initChildren() {
        dialog = buildDialog()
        addSelectView(dialog)
    }

    private fun buildDialog(): AlertDialog? {
        val builder = AlertDialog.Builder(context,R.style.AppAlertDialog)
        dialog = builder.create()
        dialog?.setTitle(context.resources.getString(R.string.video_length))
        dialog?.setButton(
            DialogInterface.BUTTON_POSITIVE, context.resources.getString(R.string.confirm)
        ) { dialog, _ ->
            selectView?.getCurrentPosition()?.let { onApply(it) }
            dialog.dismiss()
        }
        dialog?.setButton(
            DialogInterface.BUTTON_NEGATIVE, context.resources.getString(R.string.cancel)
        ) { dialog, _ -> dialog.cancel() }
        dialog?.setCanceledOnTouchOutside(false)
        dialog?.setCancelable(true)
        return dialog
    }

    private fun addSelectView(dlg: AlertDialog?) {
        val dx: Int = getSize(context, 20)
        val dy = dx / 2
        selectView = SelectView(context, options)
        dlg?.setView(selectView, dx, dy, dx, dy)
    }
}