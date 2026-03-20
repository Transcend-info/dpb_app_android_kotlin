package com.transcend.bcr.firmware

import android.os.Bundle
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Observer
import androidx.lifecycle.ViewModelProvider
import androidx.navigation.fragment.findNavController
import com.transcend.bcr.R
import com.transcend.bcr.constant.AppConst
import com.transcend.bcr.constant.Time
import com.transcend.bcr.home.BaseFragment
import com.transcend.bcr.home.MainViewModel
import com.transcend.bcr.preference.AppPref
import com.transcend.bcr.utils.NetworkUtils

class FirmwareSyncFragment : BaseFragment() {
    private var viewModel: FirmwareSyncViewModel? = null
    private val mainViewModel: MainViewModel by activityViewModels()

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        viewModel = ViewModelProvider(this).get(FirmwareSyncViewModel::class.java)
        return inflater.inflate(R.layout.fragment_firmware_sync, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        if (hasOuterNetwork() && hasConnectedDevice() && !isFwUpdatePostponed()) {
            getViewModel()?.needDownloadFw?.observe(viewLifecycleOwner, Observer {
                if (it) {
                    var bundle = Bundle()
                    bundle.putStringArrayList(AppConst.KEY_DOWNLOAD_FW_LIST, getUpdateList())
                    gotoDownloadFirmware(bundle)
                } else {
                    launchHomePage()
                }
            })
            syncFirmwareCloudInfo()
            autoLaunchHomePage()
        } else {
            launchHomePage()
        }
    }

    private fun autoLaunchHomePage() {
        android.os.Handler(Looper.getMainLooper()).postDelayed({
            if (getViewModel()?.needDownloadFw?.value == null) {
                context?.apply { gotoDeviceHistory() }
            }
        }, Time.TIMEOUT_SYNC_DATA)
    }

    override fun onResume() {
        super.onResume()
        activity?.let {
            mainViewModel.updateStatusBarColor(R.color.splashBackground)
            (it as AppCompatActivity).supportActionBar?.hide()
        }
        try {
            (activity as AppCompatActivity)?.supportActionBar?.hide()
        } catch (e: NullPointerException) { }
    }

    override fun onPause() {
        super.onPause()
        try {
            activity?.apply {
                mainViewModel.updateStatusBarColor(R.color.transcend_red)
            }
            (activity as AppCompatActivity)?.supportActionBar?.show()
        } catch (e: NullPointerException) {}
    }

    private fun launchHomePage() {
        android.os.Handler(Looper.getMainLooper()).postDelayed({
            context?.apply {
                if (!isEULAAccepted()) {
                    gotoWelcomePage()
                } else if (hasConnectedDevice()) {
                    gotoDeviceHistory()
                } else {
                    gotoProductList()
                }
            }
        }, Time.TIMEOUT_SPLASH)
    }

    private fun hasConnectedDevice(): Boolean {
        return getViewModel()?.hasConnectedDevice()?: false
    }

    private fun hasOuterNetwork(): Boolean {
        return context?.let { NetworkUtils.isOuterNetworkConnected(it) }?: false
    }

    private fun syncFirmwareCloudInfo() {
        getViewModel()?.syncFirmwareInfo()
    }

    private fun getUpdateList(): ArrayList<String> {
        return getViewModel()?.updateList?: ArrayList()
    }

    private fun isFwUpdatePostponed(): Boolean {
        return getViewModel()?.isFwUpdatePostponed()?: false
    }

    private fun isEULAAccepted() : Boolean {
        return AppPref.getEULAAccepted(requireContext())
    }

    private fun getViewModel(): FirmwareSyncViewModel? {
        return viewModel
    }

    private fun gotoWelcomePage() {
        findNavController().navigate(R.id.nav_welcome)
    }

    private fun gotoDownloadFirmware(bundle: Bundle) {
        findNavController().navigate(R.id.nav_fw_download, bundle)
    }

    private fun gotoDownloadEpo(bundle: Bundle) {
        findNavController().navigate(R.id.nav_epo_download, bundle)
    }
}