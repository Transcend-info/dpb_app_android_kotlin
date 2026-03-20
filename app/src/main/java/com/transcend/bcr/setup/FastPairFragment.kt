package com.transcend.bcr.setup

import android.annotation.SuppressLint
import android.app.Dialog
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.transcend.bcr.R
import com.transcend.bcr.command.Firebase
import com.transcend.bcr.constant.AppConst
import com.transcend.bcr.constant.Event
import com.transcend.bcr.constant.Model
import com.transcend.bcr.constant.Time
import com.transcend.bcr.home.MainActivity
import com.transcend.bcr.utils.PermissionUtils
import com.transcend.bcr.utils.SDKUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import pl.droidsonroids.gif.GifDrawable
import pl.droidsonroids.gif.GifImageView
import java.lang.Exception

class FastPairFragment : BottomSheetDialogFragment() {

    private val DPB60   = "DPB60"
    private var productName = Model.DPB30
    private var deviceName = AppConst.EMPTY
    private var tvTitle: TextView? = null
    private var tvStatus: TextView? = null
    private var btnPair: TextView? = null
    private var eventReceiver: BroadcastReceiver? = null
    private var scope = CoroutineScope(Dispatchers.Main)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        productName = arguments?.getString(AppConst.KEY_SELECT_PRODUCT)?: Model.DPB30
        deviceName = arguments?.getString(AppConst.KEY_DEVICE_NAME)?: "DPB30_Active"
        setStyle(STYLE_NORMAL, R.style.FastPairDialog)
    }

    @SuppressLint("RestrictedApi")
    override fun setupDialog(dialog: Dialog, style: Int) {
        try {
            val contentView = View.inflate(context, R.layout.fragment_fast_pair, null)
            val ivModel = contentView.findViewById<GifImageView>(R.id.iv_model)
            btnPair = contentView.findViewById(R.id.btn_pair)
            tvStatus = contentView.findViewById(R.id.tv_status)
            tvTitle = contentView.findViewById(R.id.tv_title)
            if (context != null) {
                try {
                    val gifDrawable = if (deviceName.contains(DPB60)) {
                        GifDrawable(context!!.resources, R.drawable.pair_tutorial_step1_dpb60)
                    } else if (deviceName.contains(Model.DPB70)) {
                        GifDrawable(context!!.resources, R.drawable.pair_tutorial_step1_dpb70)
                    } else if (deviceName.contains(Model.DPB40)) {
                        GifDrawable(context!!.resources, R.drawable.pair_tutorial_step1_dpb40)
                    }else {
                        GifDrawable(context!!.resources, R.drawable.pair_tutorial_step1_dpb30)
                    }
                    ivModel.setImageDrawable(gifDrawable)
                } catch (e: Exception) {}
            }
            btnPair?.setOnClickListener {
                if (context != null) {
                    try {
                        setPairingUI()
                        val gifDrawable = if (deviceName.contains(DPB60)) {
                            GifDrawable(context!!.resources, R.drawable.pair_tutorial_step2_dpb60)
                        } else if (deviceName.contains(Model.DPB70)) {
                            GifDrawable(context!!.resources, R.drawable.pair_tutorial_step2_dpb70)
                        } else if (deviceName.contains(Model.DPB40)) {
                            GifDrawable(context!!.resources, R.drawable.pair_tutorial_step2_dpb40)
                        }else {
                            GifDrawable(context!!.resources, R.drawable.pair_tutorial_step2_dpb30)
                        }
                        ivModel.setImageDrawable(gifDrawable)
                        startScanNearbyDevices()
                        recordEvent()
                    } catch (e: Exception) {}
                }
            }
            tvTitle?.text = context?.resources?.getString(R.string.pair_to_device, deviceName)
            dialog.setContentView(contentView)
        } catch (e: Exception) {
            this.dismiss()
        }
    }

    override fun onStart() {
        super.onStart()
        registerReceiver()
    }

    override fun onStop() {
        super.onStop()
        unregisterReceiver()
    }

    private fun setPairingUI() {
        tvTitle?.text = context?.resources?.getString(R.string.press_and_hold_button)
        tvStatus?.text = context?.resources?.getString(R.string.press_and_hold_the_side_button)
        tvStatus?.visibility = View.VISIBLE
        btnPair?.visibility = View.GONE
    }

    private fun setConnectingUI() {
        tvStatus?.text = context?.resources?.getString(R.string.connecting)
    }

    private fun startScanNearbyDevices() {
        if (SDKUtils.isOverS()) {
            if (!PermissionUtils.isBLEPermissionGranted(requireActivity())) {
                return
            }
        }
        scope.launch {
            delay(Time.DELAY_WAIT_USER_ACTIVATE_DPB)
            if (activity != null) {
                (activity as MainActivity).startPairDPB()
            }
            Firebase.addInfo(Firebase.KEY_FIRST_CONNECT, "1")
        }
    }

    private fun onBleScanResult(result: String) {
        var deviceNameList = result.replace("[", "").replace("]", "")
        if (deviceNameList.contains(AppConst.ACTIVE_DEVICE_POSTFIX)) {
            setConnectingUI()
        } else {
            dismiss()
        }
    }

    override fun dismiss() {
        if (!this.isAdded) {
            return
        }
        try {
            dismissAllowingStateLoss()
        } catch (e: Exception) {
        }
    }

    private fun registerReceiver() {
        context?.let {
            eventReceiver = object : BroadcastReceiver() {
                override fun onReceive(contxt: Context?, intent: Intent?) {
                    if (intent != null && intent?.action == AppConst.DPB_EVENT) {
                        var event = intent?.getStringExtra(AppConst.EVENT)
                        when (event) {
                            Event.BLUETOOTH_CONNECT   -> dismiss()
                            Event.CONNECT_FAIL        -> dismiss()
                            Event.BLUETOOTH_STOP_SCAN -> dismiss()
                        }
                    } else if (intent != null && intent?.action == AppConst.SCAN_RESULT) {
                        val result = intent?.getStringExtra(AppConst.VALUE)
                        if (result != null) {
                            onBleScanResult(result)
                        }
                    }
                }
            }
            LocalBroadcastManager.getInstance(it).registerReceiver(eventReceiver as BroadcastReceiver, IntentFilter(
                AppConst.DPB_EVENT)
            )
            LocalBroadcastManager.getInstance(it).registerReceiver(eventReceiver as BroadcastReceiver, IntentFilter(
                AppConst.SCAN_RESULT)
            )
        }
    }

    private fun unregisterReceiver() {
        if (context != null && eventReceiver != null) {
            LocalBroadcastManager.getInstance(requireContext()).unregisterReceiver(eventReceiver!!)
        }
    }

    private fun recordEvent() {
        context?.apply {
            Firebase.logEvent(this,"Connect_With_FastPair", Bundle())
        }
    }
}