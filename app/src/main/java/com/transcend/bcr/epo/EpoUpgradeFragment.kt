package com.transcend.bcr.epo


import android.app.ProgressDialog
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.util.Log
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
import com.transcend.bcr.databinding.FragmentEpoUpgradeBinding
import com.transcend.bcr.home.BaseFragment
import com.transcend.bcr.home.DPBInfo
import com.transcend.bcr.home.MainActivity
import com.transcend.bcr.preference.AppPref
import com.transcend.bcr.utils.PermissionUtils
import com.transcend.bcr.utils.SDKUtils
import com.transcend.bcr.utils.UsbUtils
import com.transcend.bcr.utils.VersionUtils
import java.lang.Exception
import java.text.SimpleDateFormat

class EpoUpgradeFragment: BaseFragment() {

    private var viewModel: EpoUpgradeViewModel? = null
    private var binding: FragmentEpoUpgradeBinding? = null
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
        viewModel = ViewModelProvider(this).get(EpoUpgradeViewModel::class.java)
        binding = FragmentEpoUpgradeBinding.inflate(inflater, container,false)
        binding?.viewModel = viewModel
        binding?.lifecycleOwner = this

        binding?.tvFwReleaseNote?.text = context?.resources?.getString(R.string.epo_upgrade_description_content)!!

        binding?.btnUpgrade?.setOnClickListener {
            if (isWifiConnected() == true) {
                upgrade()
            } else{
                openDPBWifi()
            }
        }
        binding?.btnNotNow?.setOnClickListener {
            setDelayUpgradeEpo()
            gotoHome()
        }
        binding?.btnUpgradeDone?.setOnClickListener {
            disconnect()
            (activity as MainActivity).updateDrawer()
            gotoHistory()
        }

        updateActionBar(context?.resources?.getString(R.string.epo_upgrade_title)!!)

        return binding?.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        observeUIData()
    }

    override fun onStart() {
        super.onStart()
    }

    override fun onStop() {
        super.onStop()
    }

    override fun onDPBWifiOn() {
//        loadingDialog?.dismiss()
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
        getViewModel()?.isUpgrading!!.postValue(true)
        upgrade()
    }

    override fun onDisconnected() {
        getViewModel()?.onDisconnected()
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

    private fun upgrade() {
        getViewModel()?.prepareUpgrade()
    }


    private fun setDelayUpgradeEpo() {
        getViewModel()?.updateEpoState(DPBInfo, Time.DELAY_HOUR_EPO_DOWNLOAD)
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
//            getViewModel()?.onUpgradeFail()
        }
    }

    private fun getViewModel(): EpoUpgradeViewModel? {
        return viewModel
    }

    private fun gotoHistory() {
        findNavController().navigate(R.id.nav_history)
    }

    private fun disconnect() {
        resetDPBInfo()
    }
}