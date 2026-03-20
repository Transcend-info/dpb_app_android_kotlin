package com.transcend.bcr.settings.dialog

import android.content.Context
import android.content.DialogInterface
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import com.transcend.bcr.R
import com.transcend.bcr.settings.view.EnterPasswordView


abstract class PasswordDialog(var context: Context,var state:Boolean): BaseDialog() {
    abstract fun onApply(label: String)

    private var dialog: AlertDialog? = null
    private var editView: EnterPasswordView? = null
    private var button: Button? = null

    init {
        initChildren()
    }

    fun show() {
        dialog?.show()
        button = dialog?.getButton(DialogInterface.BUTTON_POSITIVE)
        button?.isEnabled = false
    }

    private fun initChildren() {
        dialog = buildDialog()
        addEditView(dialog)
    }

    private fun buildDialog(): AlertDialog? {
        val builder = AlertDialog.Builder(context,R.style.AppAlertDialog)
        dialog = builder.create()
        dialog?.setTitle(context.resources.getString(R.string.unlock_device))
        if(state){
            dialog?.setMessage(context.resources.getString(R.string.incorrect_password))
        }else{
            dialog?.setMessage(context.resources.getString(R.string.password_hint))
        }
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
        editView = EnterPasswordView(context)
        editView?.setOnEditListener(object : EnterPasswordView.OnEditListener {
            override fun onEditChanged(valid: Boolean) {
                button?.isEnabled = editView?.isValid()!!
            }
        })
        dlg?.setView(editView, dx, dy, dx, dy)
    }
}