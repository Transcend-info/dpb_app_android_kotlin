package com.transcend.bcr.home

import android.app.ProgressDialog
import android.content.pm.ActivityInfo
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.*
import androidx.lifecycle.Observer
import androidx.lifecycle.ViewModelProvider
import androidx.navigation.fragment.findNavController
import com.transcend.bcr.DeviceInfo
import com.transcend.bcr.R
import com.transcend.bcr.command.Firebase
import com.transcend.bcr.constant.AppConst
import com.transcend.bcr.constant.Model
import com.transcend.bcr.constant.Time
import com.transcend.bcr.databinding.FragmentHomeScsiBinding
import com.transcend.bcr.utils.UsbUtils
import com.transcend.bcr.utils.UsbUtils.isOtgDeviceExist
import kotlinx.coroutines.*
import pl.droidsonroids.gif.GifDrawable

class ScsiHomeFragment : BaseFragment() {

    private var viewModel: ScsiHomeViewFragment?= null
    private var binding: FragmentHomeScsiBinding?= null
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
        viewModel = ViewModelProvider(this).get(ScsiHomeViewFragment::class.java)
//        viewModel?.addLog(TAG.PAGE, "TYPEC Home")
        binding = FragmentHomeScsiBinding.inflate(inflater, container,false)
        binding?.viewModel = viewModel
        binding?.lifecycleOwner = viewLifecycleOwner

        return binding?.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
            initLoadingDialog()
            viewModel?.isMSDCLoading?.postValue(true)
            observeUIData()
            setupBtn()
                val isFindDevice = isOtgDeviceExist(requireContext())
                if(isFindDevice){
                    if(DPBInfo.model==Model.DPB10D){
                        DPBInfo = DeviceInfo("DPB5014")
                        DPBInfo.name = "DPB10D"
                    }else{
                        DPBInfo = DeviceInfo("DPB5013")
                        DPBInfo.name = "DPB10C"
                    }
                    DPBInfo.initSetting()
                    getViewModel()?.getSetting()
                    (activity as MainActivity).waitMSDC(true)
                    viewModel?.isMsdcOn!!.postValue(false)
                }
                DPBInfo.isMSDC = false
    }
    private fun initLoadingDialog() {
        val dialog = ProgressDialog(context, R.style.AppAlertDialog)
        dialog.setMessage(context?.getString(R.string.please_wait))
        dialog.setCancelable(false)
//        dialog.setButton(
//            DialogInterface.BUTTON_NEGATIVE, context?.getString(R.string.cancel)
//        ) { _, _ -> }
        getViewModel()?.isMSDCLoading?.observe(viewLifecycleOwner, Observer { isLoading->
            if (isLoading) {
                dialog.show()
            } else {
                dialog.dismiss()
            }
        })

        getViewModel()?.batteryState?.observe(viewLifecycleOwner, Observer { battery->
            onBatteryStatus(battery)
        })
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

    override fun onBatteryStatus(status: String) {
        getBattery = true
        if(status!=""){
            if (status=="0") {
                binding?.ivBattery?.setImageResource(R.drawable.full)
            } else {
                if(Integer.valueOf(status)==4){
                    binding?.ivBattery?.setImageResource(R.drawable.img_dpb_homepag_batteryoutline)
                }else{
                    val gifDrawable = when (Integer.valueOf(status)) {
                        3    -> GifDrawable(requireContext().resources, R.drawable.low2helf)
                        2    -> GifDrawable(requireContext().resources, R.drawable.helf2high)
                        1    -> GifDrawable(requireContext().resources, R.drawable.high2full)
                        0    -> GifDrawable(requireContext().resources, R.drawable.full)
                        else -> GifDrawable(requireContext().resources, R.drawable.img_dpb_homepag_batteryoutline)
                    }
                    binding?.ivBattery?.setImageDrawable(gifDrawable)
                }
            }


            var isLoopRec = getViewModel()?.isLoopRec?.value
            if (getBattery && (getStorage || isLoopRec == true) && getRec) {
                viewModel?.isLoading?.postValue(false)
            }
            showBatteryInfo()
        }

    }

    private fun setupBtn() {
        binding?.ivLiveview?.setOnClickListener {
            if(viewModel?.isMsdcOn!!.value==true){
                gotoSettings()
            }
        }
        binding?.ivBrowser?.setOnClickListener {
            if(viewModel?.isMsdcOn!!.value==true){
                gotoBrowser()
            }
        }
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
        getViewModel()?.ssid?.observe(viewLifecycleOwner) { ssid ->
            (activity as? MainActivity)?.setToolbarTitle("DPB10C")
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
                DPBInfo.isInit = true
                logDeviceInfo()
                loadingDialog?.dismiss()
            } else {
                loadingDialog?.dismiss()
                gotoHistory()
            }
        }
        getViewModel()?.isMSDCDone?.observe(viewLifecycleOwner) { isMSDCDone ->
            if (!isMSDCDone) {
                viewModel?.waitMSDC()
            }else{
                (activity as MainActivity).waitMSDC(false)
                viewModel?.isMsdcOn!!.postValue(true)
                viewModel?.timer(false)
                DPBInfo.isMSDC = false
                UsbUtils.needMSDC = false
            }
        }

    }

    private fun showBatteryInfo() {
        binding?.ivBattery?.visibility = View.VISIBLE
        binding?.tvBattery?.visibility = View.VISIBLE
    }

    private fun getViewModel() : ScsiHomeViewFragment?  {
        return viewModel
    }

    private fun gotoHistory() {
        findNavController().navigate(R.id.nav_history)
    }

    private fun gotoBrowser() {
        if(UsbUtils.needMSDC && !DPBInfo.isMSDC){
            GlobalScope.launch(Dispatchers.Main) {
                DPBInfo.isMSDC = true
                viewModel?.isMSDCLoading?.postValue(true)
                viewModel?.reOpenMSDC()
                Handler(Looper.getMainLooper()).postDelayed(Runnable {
                    viewModel?.isMSDCLoading?.postValue(false)
                    findNavController().navigate(R.id.nav_dpb10)
                }, DPBInfo.waitTime.toLong())
            }
        }else{
            if(!DPBInfo.isMSDC){
                findNavController().navigate(R.id.nav_dpb10)
            }
        }
    }
    private var progressDialog: ProgressDialog? = null
    private var countDownTimer = Runnable {
        progressDialog?.setCancelable(true)
    }

    private fun gotoSettings() {
        if(!DPBInfo.isMSDC){
            findNavController().navigate(R.id.nav_settings)
        }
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
            Firebase.setUserProperty(this, Firebase.PROPERTY_MODEL_KEY, DPBInfo.model)

        }
    }
}