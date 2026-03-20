package com.transcend.bcr.settings.dialog

import android.content.Context
import android.content.DialogInterface
import android.widget.Button
import androidx.appcompat.app.AlertDialog
import com.transcend.bcr.R
import com.transcend.bcr.settings.view.EditVideoLabelView


abstract class VideoLabelDialog(var context: Context): BaseDialog() {
    abstract fun onApply(label: String)

    private var dialog: AlertDialog? = null
    private var editView: EditVideoLabelView? = null
    private var button: Button? = null

    init {
        initChildren()
    }

    fun show(label: String) {
        dialog?.show()
        editView?.setText(label)
        button = dialog?.getButton(DialogInterface.BUTTON_POSITIVE)
    }

    private fun initChildren() {
        dialog = buildDialog()
        addEditView(dialog)
    }

    private fun buildDialog(): AlertDialog? {
        val builder = AlertDialog.Builder(context,R.style.AppAlertDialog)
        dialog = builder.create()
        dialog?.setTitle(context.resources.getString(R.string.video_label))
        dialog?.setMessage(context.getString(R.string.settings_video_label_subtitle))
        dialog?.setButton(
            DialogInterface.BUTTON_POSITIVE, context.resources.getString(R.string.confirm)
        ) { dialog, _ ->
            editView?.getLabel()?.let { onApply(it) }
            dialog.dismiss()
        }
        dialog?.setButton(
            DialogInterface.BUTTON_NEGATIVE, context.resources.getString(R.string.cancel)
        ) { dialog, _ -> dialog.cancel() }
        dialog?.setCanceledOnTouchOutside(false)
        dialog?.setCancelable(true)
        return dialog
    }

    private fun addEditView(dlg: AlertDialog?) {
        val dx = getSize(context, 20)
        val dy = dx / 2
        editView = EditVideoLabelView(context)
        editView?.setOnEditListener(object : EditVideoLabelView.OnEditListener {
            override fun onEditChanged(valid: Boolean) {
                button?.isEnabled = valid
            }
        })
        dlg?.setView(editView, dx, dy, dx, dy)
    }
}