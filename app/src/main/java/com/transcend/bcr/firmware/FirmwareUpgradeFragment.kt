package com.transcend.bcr.firmware

import android.app.ProgressDialog
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.ViewModelProvider
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import androidx.navigation.fragment.findNavController
import com.transcend.bcr.R
import com.transcend.bcr.constant.AppConst
import com.transcend.bcr.constant.Model
import com.transcend.bcr.constant.Time
import com.transcend.bcr.databinding.FragmentFirmwareUpgradeBinding
import com.transcend.bcr.home.BaseFragment
import com.transcend.bcr.home.DPBInfo
import com.transcend.bcr.home.MainActivity
import com.transcend.bcr.preference.AppPref
import com.transcend.bcr.utils.PermissionUtils
import com.transcend.bcr.utils.SDKUtils
import com.transcend.bcr.utils.UsbUtils
import com.transcend.bcr.utils.VersionUtils
import java.lang.Exception

class FirmwareUpgradeFragment: BaseFragment() {

    private var viewModel: FirmwareUpgradeViewModel? = null
    private var binding: FragmentFirmwareUpgradeBinding? = null
    private var loadingDialog : ProgressDialog? = null
    private var model = ""
    private var productName = ""
    private var eventReceiver: BroadcastReceiver? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        model = arguments?.getString(AppConst.KEY_UPGRADE_MODEL, "")?: ""
        productName = arguments?.getString(AppConst.KEY_PRODUCT_NAME, "")?: ""
        logScreenView("Upgrade Firmware")
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        viewModel = ViewModelProvider(this).get(FirmwareUpgradeViewModel::class.java)
        binding = FragmentFirmwareUpgradeBinding.inflate(inflater, container,false)
        binding?.viewModel = viewModel
        binding?.lifecycleOwner = this

        binding?.tvFwVersion?.text = context?.let { context ->
            val version = VersionUtils.getDoubleDigitVersion(AppPref.getCloudFwVersion(context, model))
            productName + " - " + context.resources.getString(R.string.firmware_version) + " " + version
        }
        binding?.tvFwReleaseNote?.text = context?.let { context ->
            var note = AppPref.getCloudFwReleaseNote(context, model)
            note.replace(", -", "\n-")
        }
        if(DPBInfo.model== Model.DPB10C){
            UsbUtils.doUSBRequestPermission(activity as MainActivity)
        }
        binding?.btnUpgrade?.setOnClickListener {
            if (isWifiConnected() == true) {
                upgrade(model)
            } else if(DPBInfo.model== Model.DPB10C){
                upgrade_typec()
            }
            else{
                openDPBWifi()
            }
        }
        binding?.btnNotNow?.setOnClickListener {
            setDelayUpgradeFw()
            gotoHome()
        }
        binding?.btnUpgradeDone?.setOnClickListener {
            disconnect()
            (activity as MainActivity).updateDrawer()
            gotoHistory()
        }

        updateActionBar(context?.resources?.getString(R.string.upgrade_firmware)?: "")

        return binding?.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        observeUIData()
    }

    override fun onStart() {
        super.onStart()
        registerReceiver()
    }

    override fun onStop() {
        super.onStop()
        unregisterReceiver()
    }

    override fun onDPBWifiOn() {
        loadingDialog?.dismiss()
        if (SDKUtils.isOverQ() && context != null && !AppPref.isAlwaysDirectToWiFiSettings(context)) {
            try {
                getViewModel()?.connectDPBWifi(DPBInfo.name, DPBInfo.password)
            } catch (e: Exception) {
                (activity as? MainActivity)?.showHintNotification(DPBInfo.name)
                (activity as? MainActivity)?.gotoSystemWifiSetting()
            }
        } else {
            (activity as? MainActivity)?.showHintNotification(DPBInfo.name)
            (activity as? MainActivity)?.gotoSystemWifiSetting()
        }
    }

    override fun onWifiConnected() {
        upgrade(model)
    }

    override fun onDisconnected() {
        getViewModel()?.onDisconnected()
    }

    override fun onFwUpgradeStatus(status: String) {
        if (status == "1") {
            getViewModel()?.onUpgradeNotify()
        }
    }

    private fun observeUIData() {
        loadingDialog = ProgressDialog(context, R.style.AppAlertDialog)
        loadingDialog?.setMessage(context?.getString(R.string.msg_please_wait))

        getViewModel()?.isLoading?.observe(viewLifecycleOwner, { isLoading ->
            if (isLoading) {
                loadingDialog?.show()
            } else {
                loadingDialog?.dismiss()
            }
        })

        getViewModel()?.isDPBWifiOn?.observe(viewLifecycleOwner, { isDPBWifiOn ->
            if (isDPBWifiOn) {
                loadingDialog?.dismiss()
            }
        })

        getViewModel()?.isConnectFail?.observe(viewLifecycleOwner, { isConnectFail ->
            if (isConnectFail) {
                gotoSystemWifi(DPBInfo.name)
            }
        })

        getViewModel()?.startCheckUpgrade?.observe(viewLifecycleOwner, { startCheckUpgrade ->
            if (startCheckUpgrade) {
                if (DPBInfo.hasBluetooth) {
                    startScanNearbyDevices()
                }
            }
        })
    }

    private fun upgrade(model: String) {
        getViewModel()?.prepareUpgrade(model)
    }
    private fun upgrade_typec() {
        getViewModel()?.prepareUpgrade()
    }
    private fun setDelayUpgradeFw() {
        getViewModel()?.setDelayUpgradeFw(false, Time.DELAY_HOUR_FIRMWARE_UPGRADE)
    }

    private fun updateActionBar(titleStr: String) {
        title = titleStr
        (activity as AppCompatActivity)?.supportActionBar?.setDisplayHomeAsUpEnabled(false)
    }

    private fun openDPBWifi() {
        getViewModel()?.openDPBWifi()
    }

    private fun isWifiConnected(): Boolean? {
        return getViewModel()?.isWifiConnected()
    }

    private fun startScanNearbyDevices() {
        if (SDKUtils.isOverS()) {
            if (!PermissionUtils.isBLEPermissionGranted(requireActivity())) {
                return
            }
        }
        (activity as MainActivity).startScanNearbyDevices(3000)
    }
    /** Firmware upgrade takes time, if DPB is immediately detected after sending upgrade command
     *  We consider it as failed to upgrade firmware
     * */
    override fun onBleScanResult(result: String) {
        if (result.contains(DPBInfo.name)) {
            getViewModel()?.onUpgradeFail()
        }
    }

    private fun registerReceiver() {
        context?.let {
            eventReceiver = object : BroadcastReceiver() {
                override fun onReceive(contxt: Context?, intent: Intent?) {
                    if (intent != null && intent?.action == AppConst.SCAN_RESULT) {
                        val result = intent?.getStringExtra(AppConst.VALUE)
                        if (result != null) {
                            onBleScanResult(result)
                        }
                    }
                }
            }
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

    private fun getViewModel(): FirmwareUpgradeViewModel? {
        return viewModel
    }

    private fun gotoHistory() {
        findNavController().navigate(R.id.nav_history)
    }

    private fun disconnect() {
        resetDPBInfo()
    }
}