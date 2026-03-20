package com.transcend.bcr.settings.dialog

import android.content.Context
import android.content.DialogInterface
import android.widget.Button
import androidx.appcompat.app.AlertDialog
import com.transcend.bcr.R
import com.transcend.bcr.settings.view.EditWifiView


abstract class EditWifiDialog(var context: Context): BaseDialog() {
    abstract fun onApply(wifi: WifiSsidPass)

    private var dialog: AlertDialog? = null
    private var editWifiView: EditWifiView? = null
    private var button: Button? = null
//    var initPassword = false

    init {
        initChildren()
    }

    fun show(wifi: WifiSsidPass) {
        dialog?.show()
        button = dialog?.getButton(DialogInterface.BUTTON_POSITIVE)
        editWifiView?.setSsid(wifi.ssid)
        editWifiView?.setPass(wifi.pass)
    }

    private fun initChildren() {
        dialog = buildDialog()
        addEditWifiView(dialog)
    }

    private fun buildDialog(): AlertDialog? {
        val builder = AlertDialog.Builder(context,R.style.AppAlertDialog)
        dialog = builder.create()
        dialog?.setTitle(context.resources.getString(R.string.wifi))
        dialog?.setButton(
            DialogInterface.BUTTON_POSITIVE, context.resources.getString(R.string.ok)
        ) { dialog, _ ->
            getWifiSsidPass()?.let { onApply(it) }
            dialog.dismiss()
        }
        dialog?.setMessage(context.resources.getString(R.string.change_password))
        dialog?.setCanceledOnTouchOutside(false)
        dialog?.setCancelable(false)

        return dialog
    }

    private fun addEditWifiView(dlg: AlertDialog?) {
        val dx = getSize(context, 20)
        val dy = dx / 2
        editWifiView = EditWifiView(context,true)
        editWifiView?.setOnEditListener(object : EditWifiView.OnEditListener {
            override fun onEditChanged(valid: Boolean) {
                button?.isEnabled = valid
            }
        })
        dlg?.setView(editWifiView, dx, dy, dx, dy)
    }

    private fun getWifiSsidPass(): WifiSsidPass? {
        val ssid: String = editWifiView?.getSsid()?: "DrivePro"
        val pass: String = editWifiView?.getPass()?: "12345678"
        return WifiSsidPass(ssid, pass)
    }

    class WifiSsidPass(var ssid: String, var pass: String)
}