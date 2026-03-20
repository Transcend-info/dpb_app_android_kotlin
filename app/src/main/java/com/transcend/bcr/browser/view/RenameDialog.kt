package com.transcend.bcr.browser.view

import android.content.Context
import android.content.DialogInterface
import android.widget.Button
import androidx.appcompat.app.AlertDialog
import com.transcend.bcr.R


abstract class RenameDialog(var context: Context): BaseDialog() {
    abstract fun onConfirm(label: String)

    private var dialog: AlertDialog? = null
    private var editView: RenameFileView? = null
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
        dialog?.setTitle(context.resources.getString(R.string.rename_file))
        dialog?.setButton(
            DialogInterface.BUTTON_POSITIVE, context.resources.getString(R.string.download)
        ) { dialog, _ ->
            editView?.getLabel()?.let { onConfirm(it) }
            dialog.dismiss()
        }
        dialog?.setCanceledOnTouchOutside(false)
        dialog?.setCancelable(true)
        return dialog
    }

    private fun addEditView(dlg: AlertDialog?) {
        val dx = getSize(context, 20)
        val dy = dx / 2
        editView = RenameFileView(context)
        editView?.setOnEditListener(object : RenameFileView.OnEditListener {
            override fun onEditChanged(valid: Boolean) {
                button?.isEnabled = valid
            }
        })
        dlg?.setView(editView, dx, dy, dx, dy)
    }
}