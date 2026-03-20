package com.transcend.bcr.home

import android.app.ProgressDialog
import android.content.pm.ActivityInfo
import android.graphics.Color
import android.graphics.PorterDuff
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.*
import android.view.animation.AlphaAnimation
import android.view.animation.Animation
import android.view.animation.LinearInterpolator
import androidx.lifecycle.Observer
import androidx.lifecycle.ViewModelProvider
import androidx.navigation.fragment.findNavController
import com.transcend.bcr.R
import com.transcend.bcr.command.Firebase
import com.transcend.bcr.constant.AppConst
import com.transcend.bcr.constant.State
import com.transcend.bcr.constant.Time
import com.transcend.bcr.databinding.FragmentHomeWifiBinding
import com.transcend.bcr.preference.AppPref.setFullStorage
import com.transcend.bcr.utils.NetworkUtils
import com.transcend.bcr.utils.StatusMemory
import kotlinx.coroutines.*

class WifiHomeFragment : BaseFragment() {

    private var viewModel: WifiHomeViewModel?= null
    private var binding: FragmentHomeWifiBinding?= null
    private var scope = CoroutineScope(Dispatchers.Main)
    private var loadingDialog : ProgressDialog? = null
    private var getBattery : Boolean = false
    private var getStorage : Boolean = false
    private var getRec : Boolean = false
    private var memoryState : Int? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setHasOptionsMenu(true)
        logUserInfo()
        title = if (DPBInfo.name == AppConst.EMPTY) getString(R.string.drawer_home) else DPBInfo.name
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        viewModel = ViewModelProvider(this).get(WifiHomeViewModel::class.java)
        viewModel?.addLog(TAG.PAGE, "WiFi Home")
        binding = FragmentHomeWifiBinding.inflate(inflater, container,false)
        binding?.viewModel = viewModel
        binding?.lifecycleOwner = this
        return binding?.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        observeUIData()
        setupBtn()
        if (NetworkUtils.hasVPN()) {
            (activity as MainActivity).popDisableVPNDialog()
        } else {
            setupSocket()
        }
    }

    override fun onResume() {
        super.onResume()
        title = DPBInfo.name
        setUpSystemUI()
    }

    override fun onDestroy() {
        super.onDestroy()
        loadingDialog?.dismiss()
    }

    override fun onCreateOptionsMenu(menu: Menu, inflater: MenuInflater) {
        menu.clear()
        inflater.inflate(R.menu.menu_home, menu)
        super.onCreateOptionsMenu(menu, inflater)
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == R.id.action_add_new_device) {
            gotoDeviceHistory()
        }
        return true
    }

    override fun onStartRec() {
        super.onStartRec()
        if (!NetworkUtils.hasVPN()) {
            getViewModel()?.getDPBInfo()
            checkSocket()
        } else {
            loadingDialog?.dismiss()
            if (DPBInfo.model == AppConst.EMPTY) {
                gotoDeviceHistory()
            }
        }
    }

    private fun checkSocket() {
        Looper.myLooper()?.let {
            Handler(it).postDelayed({
                if (!getBattery && isAdded) {
                    setupSocket()
                }
            }, Time.DELAY_CHECK_SOCKET)
        }
    }

    override fun onBatteryStatus(status: String) {
        getBattery = true
        val imageResID = when (Integer.valueOf(status)) {
            5    -> R.drawable.img_dpb_charging
            4    -> R.drawable.img_dpb_homepag_batteryoutline
            3    -> R.drawable.img_dpb_batterylow
            2    -> R.drawable.img_dpb_batterylhalf
            1    -> R.drawable.img_dpb_homepage_high_battery
            0    -> R.drawable.img_dpb_batteryfull
            else -> R.drawable.img_dpb_homepag_batteryoutline
        }
        binding?.ivBattery?.setImageResource(imageResID)
        var isLoopRec = getViewModel()?.isLoopRec?.value
        if (getBattery && (getStorage || isLoopRec == true) && getRec) {
            viewModel?.isLoading?.postValue(false)
        }
        if (Integer.valueOf(status) == AppConst.BATTERY_EMPTY_LEVEL ||
            Integer.valueOf(status) == AppConst.BATTERY_EXHAUSTED_LEVEL &&
            !isLowBatteryStorageDialogShowed()) {
            showAskBatteryLowDialog()
        }
        showBatteryInfo()
        getViewModel()?.onBatteryStatus(status)
    }

    override fun onStorageStatus(status: String) {
        memoryState = status.toInt()
        try {
            if (getViewModel()?.isLoopRec?.value == false) {
                val hour = status.toInt() / 3600
                val min = (status.toInt() - (hour * 3600)) / 60
                getViewModel()?.isStorage?.postValue(hour.toString() + context?.getString(R.string.hr) + " " +
                        min.toString() + context?.getString(R.string.min))
            }
            getStorage = true
        } catch (e: Exception) {}
        if (getBattery && getStorage && getRec) {
            viewModel?.isLoading?.postValue(false)
        }
        if (status.toInt() < 360) {
            if (!isLowBatteryStorageDialogShowed()) {
                showAutoShutdownDialog()
            }
            setFullStorage(requireContext(), true)
        } else {
            setFullStorage(requireContext(), false)
        }
        getViewModel()?.onStorageStatus(status)
    }

    override fun onStreamRecState(state: String) {
        getRec = true
        if (state == State.RECORD_MODE_PAUSE_RECORD) {
            getViewModel()?.isRecording?.postValue(false)
        } else {
            getViewModel()?.isRecording?.postValue(true)
        }
        var isLoopRec = getViewModel()?.isLoopRec?.value
        if (getBattery && (getStorage || isLoopRec == true) && getRec) {
            viewModel?.isLoading?.postValue(false)
        }
    }

    private fun setupBtn() {
        binding?.ivLiveview?.setOnClickListener {
            if (memoryState != null) {
                val memory = StatusMemory(memoryState!!)
                if (memory.isExhausted && getViewModel()?.isLoopRec?.value == false) {
                    showLiveViewDisabledDialog()
                } else {
                    gotoLiveView()
                }
            } else {
                gotoLiveView()
            }
        }
        binding?.ivBrowser?.setOnClickListener { gotoBrowser() }
    }

    private fun observeUIData() {
        loadingDialog = ProgressDialog(context, R.style.AppAlertDialog)
        loadingDialog?.setMessage(context?.getString(R.string.msg_please_wait))
        getViewModel()?.isLoading?.observe(viewLifecycleOwner, Observer { isLoading ->
            if (isLoading) {
                loadingDialog?.show()
            } else {
                loadingDialog?.dismiss()
            }
        })
        getViewModel()?.battery?.observe(viewLifecycleOwner) { batteryState ->
            when (batteryState) {
                5 -> binding?.ivBattery?.setImageResource(R.drawable.img_dpb_charging)
                4 -> binding?.ivBattery?.setImageResource(R.drawable.img_dpb_homepag_batteryoutline)
                3 -> binding?.ivBattery?.setImageResource(R.drawable.img_dpb_batterylow)
                2 -> binding?.ivBattery?.setImageResource(R.drawable.img_dpb_batterylhalf)
                1 -> binding?.ivBattery?.setImageResource(R.drawable.img_dpb_homepage_high_battery)
                0 -> binding?.ivBattery?.setImageResource(R.drawable.img_dpb_batteryfull)
            }
        }
        getViewModel()?.isLoopRec?.observe(viewLifecycleOwner) { isLoopRec ->
            if (isLoopRec) {
                binding?.textRemainingTime?.visibility = View.INVISIBLE
                binding?.textLoopRecording?.visibility = View.VISIBLE
            } else {
                binding?.textRemainingTime?.visibility = View.VISIBLE
                binding?.textLoopRecording?.visibility = View.GONE
            }
        }
        getViewModel()?.isRecording?.observe(viewLifecycleOwner) { isRecording ->
            if (isRecording) {
                binding?.ivRecordingDot?.setColorFilter(Color.RED, PorterDuff.Mode.SRC_IN)
                binding?.ivRecordingDot?.animation = dotAnimation()
            } else {
                binding?.ivRecordingDot?.setColorFilter(Color.GRAY, PorterDuff.Mode.SRC_OUT)
                binding?.ivRecordingDot?.animation = dotAnimation()
            }
        }
        getViewModel()?.ssid?.observe(viewLifecycleOwner) { ssid ->
            (activity as? MainActivity)?.setToolbarTitle(ssid)
        }
        getViewModel()?.statusText?.observe(viewLifecycleOwner) { statusText ->
            binding?.textBleCmdNotification?.visibility = View.VISIBLE
            binding?.textBleCmdNotification?.text = statusText
            scope.launch {
                delay(Time.DURATION_COMMAND_STATUS_HINT)
                binding?.textBleCmdNotification?.visibility = View.INVISIBLE
            }
        }
        getViewModel()?.isGetInfoDone?.observe(viewLifecycleOwner) { isGetInfoDone ->
            if (isGetInfoDone) {
                addDevice(DPBInfo)
                DPBInfo.isInit = true
                (activity as MainActivity).updateDrawer()
                logDeviceInfo()
            } else {
                loadingDialog?.dismiss()
                gotoHistory()
            }
        }
        getViewModel()?.isSocketError?.observe(viewLifecycleOwner) { isSocketError ->
            if (isSocketError && !getBattery) {
                setupSocket()
            }
        }
    }

    override fun onWifiConnected() {
        getViewModel()?.getDPBInfo()
    }

    private fun setupSocket() {
        (activity as MainActivity).setupSocket()
    }

    private fun showBatteryInfo() {
        binding?.ivBattery?.visibility = View.VISIBLE
        binding?.tvBattery?.visibility = View.VISIBLE
    }

    private fun dotAnimation(): Animation? {
        val animation: Animation = AlphaAnimation(1f, 0f) // Change alpha from fully visible to invisible
        animation.duration = 700 // duration - half a second
        animation.interpolator = LinearInterpolator() // do not alter animation rate
        animation.repeatCount = Animation.INFINITE // Repeat animation infinitely
        animation.repeatMode = Animation.REVERSE // Reverse animation at the end so the button will fade back in
        return animation
    }

    private fun getViewModel() : WifiHomeViewModel?  {
        return viewModel
    }

    private fun gotoHistory() {
        findNavController().navigate(R.id.nav_history)
    }

    private fun gotoBrowser() {
        findNavController().navigate(R.id.action_global_to_browser)
    }

    private fun gotoLiveView() {
        findNavController().navigate(R.id.nav_liveview)
    }

    private fun logUserInfo() {
        logScreenView("Home")
        context?.apply {
            Firebase.analyzeDailyActiveUsers(this)
        }
    }

    private fun logDeviceInfo() {
        context?.apply {
            Firebase.logInfo("Model", DPBInfo.model)
            Firebase.logInfo("WiFi SSID", DPBInfo.name)
            Firebase.logInfo("FwVersion", DPBInfo.fwVersion)
        }
    }
}