package com.transcend.bcr.view

import android.content.Context
import android.content.DialogInterface
import android.widget.Button
import androidx.appcompat.app.AlertDialog
import com.transcend.bcr.R
import com.transcend.bcr.constant.AppConst

abstract class WifiPasswordDialog(var context: Context): BaseDialog() {
    abstract fun onApply(wifi: WifiSsidPass)
    abstract fun onCancel()
    private var dialog: AlertDialog? = null
    private var wifiPasswordView: WifiPasswordView? = null
    private var button: Button? = null

    init {
        initChildren()
    }

    fun show(wifi: WifiSsidPass) {
        if (wifi.pass == AppConst.EMPTY) {
            dialog?.setTitle(context.resources.getString(R.string.please_enter_wifi_password, AppConst.DEFAULT_PASSWORD))
        } else {
            dialog?.setTitle(context.resources.getString(R.string.wifi))
        }
        button = dialog?.getButton(DialogInterface.BUTTON_POSITIVE)
        wifiPasswordView?.setSsid(wifi.ssid)
        wifiPasswordView?.setPass(wifi.pass)
        dialog?.show()
    }

    fun dismiss() {
        dialog?.dismiss()
    }

    private fun initChildren() {
        dialog = buildDialog()
        addwifiPasswordView(dialog)
    }

    private fun buildDialog(): AlertDialog? {
        val builder = AlertDialog.Builder(context,R.style.AppAlertDialog)
        dialog = builder.create()
        dialog?.setButton(
            DialogInterface.BUTTON_POSITIVE, context.resources.getString(R.string.confirm)
        ) { dialog, _ ->
            getWifiSsidPass()?.let { onApply(it) }
            dialog.dismiss()
        }
        dialog?.setButton(
            DialogInterface.BUTTON_NEGATIVE, context.resources.getString(R.string.cancel)
        ) { dialog, _ ->
            dialog.cancel()
            onCancel()
        }
        dialog?.setCanceledOnTouchOutside(false)
        dialog?.setCancelable(true)
        return dialog
    }

    private fun addwifiPasswordView(dlg: AlertDialog?) {
        val dx = getSize(context, 20)
        val dy = dx / 2
        wifiPasswordView = WifiPasswordView(context)
        wifiPasswordView?.setOnEditListener(object : WifiPasswordView.OnEditListener {
            override fun onEditChanged(valid: Boolean) {
                button?.isEnabled = valid
            }
        })
        dlg?.setView(wifiPasswordView, dx, dy, dx, dy)
    }

    private fun getWifiSsidPass(): WifiSsidPass? {
        val ssid: String = wifiPasswordView?.getSsid()?: "DriveProBody"
        val pass: String = wifiPasswordView?.getPass()?: AppConst.DEFAULT_PASSWORD
        return WifiSsidPass(ssid, pass)
    }

    class WifiSsidPass(var ssid: String, var pass: String)
}