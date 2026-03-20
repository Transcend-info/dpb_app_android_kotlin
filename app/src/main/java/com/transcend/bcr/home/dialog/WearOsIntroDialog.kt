package com.transcend.bcr.home.dialog

import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.util.Log
import android.view.Window
import android.widget.Button
import androidx.fragment.app.DialogFragment
import androidx.viewpager2.widget.ViewPager2
import com.google.android.gms.wearable.Wearable
import com.transcend.bcr.R
import com.transcend.bcr.home.ImagePagerAdapter
import com.transcend.bcr.home.MainActivity

class WearOsIntroDialog : DialogFragment() {

    private val images = listOf(
        R.drawable.wear_step0
    )

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val dialog = Dialog(requireContext())
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.setContentView(R.layout.dialog_wear_intro)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))

        val viewPager = dialog.findViewById<ViewPager2>(R.id.viewPager)
        val closeButton = dialog.findViewById<Button>(R.id.closeButton)
        val openButton = dialog.findViewById<Button>(R.id.openWatchAppButton)
        viewPager.adapter = ImagePagerAdapter(images)

        closeButton.setOnClickListener { dismiss() }
        openButton.setOnClickListener {
            dismiss()
            try {
            val nodeClient = Wearable.getNodeClient(activity as MainActivity)
            val messageClient = Wearable.getMessageClient(activity as MainActivity)

            nodeClient.connectedNodes.addOnSuccessListener { nodes ->
                for (node in nodes) {
                    messageClient.sendMessage(node.id, "/launch_app", null)
                        .addOnFailureListener { e -> Log.e("Wear", "Failed to send", e) }
                }
            }
        } catch (e: Exception) {
            Log.w("WearIntro", "Wearable API not available: ${e.message}")
        }
        }
        return dialog
    }
}
