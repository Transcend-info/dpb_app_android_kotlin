package com.transcend.bcr.settings.dialog

import android.content.Context
import android.content.DialogInterface
import android.widget.Button
import androidx.appcompat.app.AlertDialog
import com.transcend.bcr.R
import com.transcend.bcr.constant.AppConst
import com.transcend.bcr.settings.view.EditWifiView

abstract class WiFiSettingDialog(var context: Context): BaseDialog() {
    abstract fun onApply(wifi: WifiSsidPass)

    private var dialog: AlertDialog? = null
    private var editWifiView: EditWifiView? = null
    private var button: Button? = null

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
            DialogInterface.BUTTON_POSITIVE, context.resources.getString(R.string.confirm)
        ) { dialog, _ ->
            getWifiSsidPass()?.let { onApply(it) }
            dialog.dismiss()
        }
        dialog?.setButton(
            DialogInterface.BUTTON_NEGATIVE, context.resources.getString(R.string.cancel)
        ) { dialog, _ -> dialog.cancel() }
        dialog?.setCanceledOnTouchOutside(false)
        dialog?.setCancelable(true)
        return dialog
    }

    private fun addEditWifiView(dlg: AlertDialog?) {
        val dx = getSize(context, 20)
        val dy = dx / 2
        editWifiView = EditWifiView(context,false)
        editWifiView?.setOnEditListener(object : EditWifiView.OnEditListener {
            override fun onEditChanged(valid: Boolean) {
                button?.isEnabled = valid
            }
        })
        dlg?.setView(editWifiView, dx, dy, dx, dy)
    }

    private fun getWifiSsidPass(): WifiSsidPass? {
        val ssid: String = editWifiView?.getSsid()?: AppConst.EMPTY
        val pass: String = editWifiView?.getPass()?: AppConst.EMPTY
        return WifiSsidPass(ssid, pass)
    }

    class WifiSsidPass(var ssid: String, var pass: String)
}