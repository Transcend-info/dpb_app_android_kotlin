package com.transcend.bcr.setup

import android.app.AlertDialog
import android.app.Dialog
import android.os.Bundle
import android.view.LayoutInflater
import android.view.animation.AnimationUtils
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import androidx.fragment.app.DialogFragment
import com.transcend.bcr.R

class WakeDeviceDialog(
    private val message: String,
    private val onCancel: () -> Unit
) : DialogFragment() {

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val view = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_wake_device, null)

        view.findViewById<TextView>(R.id.tv_title)?.text = message
        view.findViewById<Button>(R.id.btn_cancel)?.setOnClickListener {
            onCancel()
            dismiss()
        }

        val icon = view.findViewById<ImageView>(R.id.iv_loading)
        val animation = AnimationUtils.loadAnimation(requireContext(), R.anim.blink)
        icon.startAnimation(animation)

        return AlertDialog.Builder(requireContext())
            .setView(view)
            .setCancelable(false)
            .create()
    }
}
