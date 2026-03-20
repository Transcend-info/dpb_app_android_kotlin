package com.transcend.bcr.home

import android.app.ProgressDialog
import android.content.Context
import android.content.pm.ActivityInfo
import android.graphics.Color
import android.graphics.PorterDuff
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.*
import android.view.animation.AlphaAnimation
import android.view.animation.Animation
import android.view.animation.LinearInterpolator
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.Observer
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.transcend.bcr.CommandManager
import com.transcend.bcr.DeviceInfo
import com.transcend.bcr.R
import com.transcend.bcr.command.Command
import com.transcend.bcr.command.Firebase
import com.transcend.bcr.constant.*
import com.transcend.bcr.databinding.FragmentHomeBleBinding
import com.transcend.bcr.home.dialog.SyncGPSDialog
import com.transcend.bcr.preference.AppPref
import com.transcend.bcr.settings.dialog.EditWifiDialog
import com.transcend.bcr.setup.WakeDeviceDialog
import com.transcend.bcr.utils.DataUtils
import com.transcend.bcr.utils.NetworkUtils
import com.transcend.bcr.utils.UsbUtils.devices
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONException
import org.json.JSONObject
import java.io.File
import java.lang.Exception

var popDefaultDeviceDialog = false

class BLEHomeFragment : BaseFragment() {

    private var viewModel: BLEHomeViewModel?= null
    private var binding: FragmentHomeBleBinding?= null
    private var scope = CoroutineScope(Dispatchers.Main)
    private var loadingDialog : ProgressDialog? = null
    private var progressDialog : ProgressDialog? = null
    private var queuedActionId = 0
    private var waitDisableWifi = false
    private var wakeDialog: WakeDeviceDialog? = null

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
        viewModel = ViewModelProvider(this).get(BLEHomeViewModel::class.java)
        viewModel?.addLog(TAG.PAGE, "BLE Home")
        binding = FragmentHomeBleBinding.inflate(inflater, container,false)
        binding?.viewModel = viewModel
        binding?.lifecycleOwner = this
        setupBtn()
        binding?.ivGps?.setOnClickListener {
            enableLocationUpdate()
        }
        return binding?.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        observeUIData()
        if (!DPBInfo.isInit) {
            getDPBInfo()
        }
        if(DPBInfo.model==Model.DPB5071|| DPBInfo.model==Model.DPB5070){
            getViewModel()!!.DPB40GoSetting = (activity as MainActivity).DPB40GoSetting
        }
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

    override fun onResume() {
        super.onResume()
        checkWifiStatus()
        setUpSystemUI()
    }

    override fun onPause() {
        super.onPause()
        progressDialog?.dismiss()
        loadingDialog?.dismiss()
    }

    private fun setupBtn() {
        binding?.ivLiveview?.setOnClickListener { gotoLiveView() }
        binding?.ivBrowser?.setOnClickListener { gotoBrowser() }
    }
    private fun observeUIData() {
        loadingDialog = ProgressDialog(context, R.style.AppAlertDialog)
        loadingDialog?.setMessage(context?.getString(R.string.msg_please_wait))
        getViewModel()?.isLoading?.observe(viewLifecycleOwner, Observer { isLoading ->
            if (isLoading) {
                loadingDialog?.show()
                loadingDialog?.setCancelable(false)
            } else {
                loadingDialog?.dismiss()
            }
        })
        getViewModel()?.isCharging?.observe(viewLifecycleOwner) { isCharging ->
            if (isCharging) {
                binding?.ivBattery?.setImageResource(R.drawable.img_dpb_charging)
                binding?.batteryLevel?.visibility = View.GONE
            } else {
                binding?.ivBattery?.setImageResource(R.drawable.img_dpb_homepag_batteryoutline)
                binding?.batteryLevel?.visibility = View.VISIBLE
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
        getViewModel()?.isRecordMode?.observe(viewLifecycleOwner) { isRecordMode ->
            if (isRecordMode) {
                binding?.ivRecordingDot?.setColorFilter(Color.RED, PorterDuff.Mode.SRC_IN)
                binding?.ivRecordingDot?.animation = dotAnimation()
                initModeChange(State.MODE_CHANGE_RECORD)
            }
        }
        getViewModel()?.ssid?.observe(viewLifecycleOwner) { ssid ->
            if (ssid != AppConst.EMPTY) {
                title = ssid
                setToolbarTitle()
            }
        }
        var showAutoShutdown = false
        getViewModel()?.recordingState?.observe(viewLifecycleOwner) { state ->
            if(DPBInfo.deleteFile&&!waitDisableWifi){
                waitDisableWifi = true
                if(DPBInfo.model!=Model.DPB5071&&DPBInfo.model!=Model.DPB5070){
                    getViewModel()?.disableWifi()
                }else{
                    getViewModel()?.isLoading
                }
            }else{
                if(state==context?.getString(R.string.stop_recording_mode)&&!waitDisableWifi){
                    binding?.ivRecordingDot?.setColorFilter(Color.GRAY)
                    binding?.ivCamera?.setColorFilter(Color.rgb(152, 152, 152))
                    if(!showAutoShutdown) {
                        context?.let { showStorageFullDialog(it) }
                        showAutoShutdown=true
                    }
                }else{
                    binding?.ivCamera?.colorFilter = null
                }
            }
        }
        getViewModel()?.statusText?.observe(viewLifecycleOwner) { statusText ->
            binding?.textBleCmdNotification?.visibility = View.VISIBLE
            binding?.textBleCmdNotification?.text = statusText
            scope.launch {
                delay(Time.DURATION_COMMAND_STATUS_HINT)
                binding?.textBleCmdNotification?.visibility = View.INVISIBLE
            }
        }
        getViewModel()?.isAutoRec?.observe(viewLifecycleOwner) { isAutoRec ->
            if (isAutoRec) {
                binding?.ivCamera?.setColorFilter(Color.rgb(152, 152, 152))
            }
        }
        getViewModel()?.isDPBWifiOn?.observe(viewLifecycleOwner) { isDPBWifiOn ->
            if (isDPBWifiOn) {
                onDPBWifiOn()
            }
        }
        getViewModel()?.isSDcardError?.observe(viewLifecycleOwner) { status ->
           if(status){
               sdCardErrorDialog()
           }
        }
        getViewModel()?.isGetInfoDone?.observe(viewLifecycleOwner) { isGetInfoDone ->
            if (isGetInfoDone) {
                if (!DPBInfo.isInit) {
                    DPBInfo.isInit = true
                    tmpDPBInfo.isInit = true
                    addDevice(DPBInfo)
                    context?.apply {
                        if (!AppPref.hasRemindedGPSFromPhone(context) || AppPref.isAlwaysRemindGPSFromPhone(context)) {
                            showGPSFromPhoneDialog()
                            AppPref.setRemindGPSFromPhone(requireContext(), true)
                        } else if (needUpdateGPS()) {
                            startUpdateLocation()
                        }else{
                            stopUpdateLocation()
                        }
                    }
                    logDeviceInfo()
                    (activity as MainActivity).updateDrawer()
                    if ((DPBInfo.model == Model.DPB5071 || DPBInfo.model == Model.DPB5070)
                        && getEpoState()
                        && checkCacheEpo()
                    ) {
                        checkEpoUpgrade()
                    }

                }else{
                    val supportEpoModels = setOf(
                        Model.DPB5060,
                        Model.DPB5070,
                        Model.DPB5071
                    )

                    if (DPBInfo.model in supportEpoModels
                        && getEpoState()
                        && checkCacheEpo()
                    ) {
                        checkEpoUpgrade()
                    }
                }
                binding?.textBatteryLevel?.visibility = View.VISIBLE
                title = DPBInfo.name
                var findDeviceJob: Job? = null

                val mainActivity = activity as? MainActivity
                mainActivity?.let { activity ->
                    if (activity.isBroConnect) {
                        if (wakeDialog == null) {
                            wakeDialog = WakeDeviceDialog("DrivePro Body 正在發出提示訊號") {
                                findDeviceJob?.cancel()
                            }
                        }
                        wakeDialog!!.show(activity.supportFragmentManager, "WakeDeviceDialog")

                        findDeviceJob = lifecycleScope.launch {
                            while (isActive) {
                                CommandManager.execute2(Command.FA99, "0003161") { _, status ->
                                    if (status == State.SUCCESS) {
                                        // 可在此處加一些成功提示或處理
                                    }
                                }
//                        CommandManager.execute(Command.FIND_DEVICE, Parameter.TAKE_PHOTO) { _, status ->
//                            if (status == State.SUCCESS) {
//                                // 可在此處加一些成功提示或處理
//                            }
//                        }
                                delay(3000) // 每 3 秒執行一次
                            }
                        }
                    }
                }

            }
        }
        progressDialog = ProgressDialog(context, R.style.AppAlertDialog)
        var settingsCount = getViewModel()?.cmdList?.size?: 13
        getViewModel()?.isGettingSetting?.observe(viewLifecycleOwner, Observer { isGettingSetting ->
            if (isGettingSetting) {
                progressDialog?.show()
                progressDialog?.setCancelable(false)
            } else {
                progressDialog?.dismiss()
                checkFwUpgrade()
            }
        })
        getViewModel()?.settingIndex?.observe(viewLifecycleOwner, Observer { settingIndex ->
            var progress = (settingIndex * 1.0f / settingsCount) * 100
            if (progress > 100) progress = 100f
            if (settingIndex > 1 && progress >= 30) {
                progressDialog?.setMessage(context?.getString(R.string.msg_please_wait) + " ${progress.toInt()}%")
            } else {
                progressDialog?.setMessage(context?.getString(R.string.msg_please_wait))
            }
        })
        getViewModel()?.needResetBle?.observe(viewLifecycleOwner) { needResetBle ->
            if (needResetBle) {
                gotoResetTutorial()
            }
        }
    }

    private fun checkCacheEpo():Boolean {
        val fwDir = File(requireContext().cacheDir.toURI())
            for (file in fwDir.listFiles()!!) {
                if (file.name.contains("EPO_GPS_3_1.DAT")) {
                   return true
                }
            }
        return false
    }

    private fun needUpdateGPS(): Boolean {
        return getViewModel()?.isGPSEnabled?.value == true
    }

    private fun checkDefaultDevice() {
        if (context != null && AppPref.getDefaultDevice(requireContext()) != DPBInfo.name && !popDefaultDeviceDialog) {
             try {
                 var deviceList = JSONObject(AppPref.getConnectedHistory(requireContext())!!)
                 var hasConnected = false
                 var iterator = deviceList.keys()
                 while (iterator.hasNext()) {
                     var deviceName = iterator.next().split("/")[1]
                     if (deviceName == DPBInfo.name) {
                         hasConnected = true
                         break
                     }
                 }
                 if (!hasConnected) { popDefaultDeviceDialog() }
            } catch (e: Exception) { }
        }
    }

    private fun getEpoState(): Boolean {
        context?.apply {
            val list = AppPref.getConnectedHistory(this)
            if (list.isNullOrEmpty()) {
                return false // 無歷史資料
            }

            val deviceList = try {
                JSONObject(list)
            } catch (e: JSONException) {
                e.printStackTrace()
                return false // 資料格式錯誤
            }

            deviceList.keys().forEach { key ->
                val deviceObj = deviceList.optJSONObject(key) ?: return@forEach // 避免格式錯誤
                val ssid = deviceObj.optString(AppConst.TAG_DPB_WIFI_SSID, null.toString())
                if (ssid == DPBInfo.name) {
                    val model = key.substringBefore("/")
                    val info = DeviceInfo(model)
                    return try {
                        val epoUpgradeTime = deviceObj.optString(AppConst.TAG_EPO_UPGRADE_TIME, "0").toLongOrNull() ?: 0L
                        info.epoState = epoUpgradeTime
                        info.epoState == AppConst.FIRST_EPO || !isEpoUpgradePostponed(info.epoState)
                    } catch (e: NumberFormatException) {
                        e.printStackTrace()
                        true
                    } catch (e: JSONException) {
                        e.printStackTrace()
                        true
                    }
                }
            }
        }
        return false
    }

//    private fun getEpoState():Boolean {
//        context?.apply {
//            var list = AppPref.getConnectedHistory(this)
//            var deviceList = JSONObject(list!!)
//            deviceList.keys().forEach { key ->
//                var deviceObj = deviceList.get(key) as JSONObject
//                if(deviceObj.getString(AppConst.TAG_DPB_WIFI_SSID).equals(DPBInfo.name)){
//                    val model = key.substring(0, key.indexOf("/"))
//                    var info = DeviceInfo(model)
//                    return try {
//                        info.epoState = deviceObj.getString(AppConst.TAG_EPO_UPGRADE_TIME).toLong()
//                        info.epoState == AppConst.FIRST_EPO || !isEpoUpgradePostponed(info.epoState)
//                    } catch (e: Exception) {
//                        true
//                    }
//                }
//            }
//        }
//        return false
//    }

    private fun popDefaultDeviceDialog() {
        val dialog = context?.let { AlertDialog.Builder(it, R.style.AppAlertDialog) }
        dialog?.setTitle(context?.getString(R.string.set_default_device_title))
        dialog?.setMessage(context?.getString(R.string.set_default_device_detail))
        dialog?.setPositiveButton(context?.getString(R.string.yes)) { _, _ ->
            AppPref.setDefaultDevice(requireContext(), DPBInfo.name)
        }
        dialog?.setNegativeButton(context?.getString(R.string.no)) { _, _ ->
            popDefaultDeviceDialog = true
        }
        dialog?.show()
    }

    override fun onStartRec() {
        super.onStartRec()
        if(DPBInfo.isInit){
            getDPBInfo()
        }
    }

    override fun onWifiDisconnected() {
        super.onWifiDisconnected()
        if(DPBInfo.isFullStorageOpenLoop || DPBInfo.deleteFile){
            Handler(Looper.getMainLooper()).postDelayed({
                getViewModel()?.openDPBWifi()
            },3000)

        }
    }
    private val coroutineScopeIO = CoroutineScope(Dispatchers.IO)

    override fun onWifiConnected() {
        getViewModel()?.onWifiConnected()
        checkVPN()
        val firstConnect = AppPref.getFirstConnect(context, DPBInfo.macAddress)
        if(firstConnect && DPBInfo.password==AppConst.DEFAULT_PASSWORD){
            clearQueuedAction()
            coroutineScopeIO.launch {
                Handler(Looper.getMainLooper()).postDelayed({
                        val dialog = object: EditWifiDialog(requireContext()) {
                            override fun onApply(wifi: WifiSsidPass) {
                                viewModel?.setWifi(wifi.pass)
                            }
                        }
                        val wifi = EditWifiDialog.WifiSsidPass("", "12345678")
                        dialog.show(wifi)

                },100)
            }
        }else{
            doQueuedAction()
        }
//        if(DPBInfo.model==Model.DPB5060){
//            if(getEpoState()){
//                if(checkCacheEpo()){
//                    checkEpoUpgrade()
//                }
//            }
//        }
    }

    override fun onDPBWifiOn() {
        super.onDPBWifiOn()
        if( getViewModel()?.recordingState?.value!=context?.getString(R.string.stop_recording_mode)){
            loadingDialog?.dismiss()
        }
        getViewModel()?.wifiTimer?.cancel()
    }

    override fun onStorageStatus(status: String) {
        getViewModel()?.onStorageStatus(status)
    }
    var isDialogShowing = false
    fun showStorageFullDialog(context: Context) {

        if (DPBInfo.isFullStorageOpenLoop||DPBInfo.isFullStorageOpenBrowser||isDialogShowing) return
        val inflater = LayoutInflater.from(context)
        val dialogView = inflater.inflate(R.layout.custom_dialog_layout, null)

        val btnOpenLoopRec = dialogView.findViewById<Button>(R.id.btn_open_loop_rec)
        val btnGotoBrowser = dialogView.findViewById<Button>(R.id.btn_goto_browser)

        val dialogBuilder = AlertDialog.Builder(context)
            .setView(dialogView)
            .setCancelable(false)
        val alertDialog = dialogBuilder.create()
        btnOpenLoopRec.setOnClickListener {
            DPBInfo.isFullStorageOpenLoop = true
            getViewModel()?.openLoopRec()
            alertDialog.dismiss()
            isDialogShowing = false
            val bundle = Bundle()
            bundle.putString(Firebase.EVENT_FULL_STORAGE, "LoopRec")
            Firebase.logEvent(context, Firebase.EVENT_FULL_STORAGE, bundle)
        }
        btnGotoBrowser.setOnClickListener {
            DPBInfo.isFullStorageOpenBrowser = true
            gotoBrowser()
            alertDialog.dismiss()
            isDialogShowing = false
            val bundle = Bundle()
            bundle.putString(Firebase.EVENT_FULL_STORAGE, "OpenBrowser")
            Firebase.logEvent(context, Firebase.EVENT_FULL_STORAGE, bundle)
        }
        isDialogShowing =true
        alertDialog.show()
    }
    override fun onLoopWiFi(){

    }
    override fun onBatteryStatus(status: String) {
        if(tmpDPBInfo.productName==ProductName.DPB40){
            getViewModel()?.onBatteryStatus(status.substring(4..6))

        }else{
            getViewModel()?.onBatteryStatus(status)

        }
        if(tmpDPBInfo.productName!=ProductName.DPB40&&getViewModel()?.isLoading?.value == false){
            getViewModel()?.getNowMode(true)
        }
        binding?.textBatteryLevel?.visibility = View.VISIBLE
        try {
            var isCharging = getViewModel()?.isCharging?.value
            if (isCharging == false) {
                if (isLowBattery(status.toInt())) {
                    showLowBatteryDialog(status.toInt())
                } else if (isExhaustedBattery(status.toInt())) {
                    showExhaustedBatteryDialog()
                }
            }
        } catch (e: Exception) {}
    }

    override fun onSnapShot() {
        getViewModel()?.onSnapShot()
    }

    private fun isDPBWifi(): Boolean {
        val manager = context?.getSystemService(AppCompatActivity.WIFI_SERVICE) as WifiManager
        val wifiInfo = manager.connectionInfo
        val ip = wifiInfo.ipAddress
        return NetworkUtils.isDPBWifi(ip)
    }

    override fun onNowModeStatus(status: String) {
        getViewModel()?.onNowModeStatus(status)
        if (status == State.NOW_MODE_MSDC) {
            showMSDCModeDialog()
        }
    }

    override fun onStealthModeStatus(status: String) {
        getViewModel()?.onStealthModeStatus(status)
    }

    override fun onMicrophoneStatus(status: String) {
        getViewModel()?.onMicrophoneStatus(status)
    }

    override fun onModeChange(status: String) {
        super.onModeChange(status)
        getViewModel()?.onModeChange(status)
    }

    private fun isLowBattery(battery: Int): Boolean {
        return battery < AppConst.BATTERY_LOW_VALUE
    }

    private fun isExhaustedBattery(battery: Int): Boolean {
        return battery < AppConst.BATTERY_EXHAUSTED_VALUE
    }

    private fun showLowBatteryDialog(battery: Int, showDirectly: Boolean = false) {
        /** Prevent keep showing dialog */
        if (battery % 5 == 0 || showDirectly) {
            val dialog = context?.let { AlertDialog.Builder(it, R.style.AppAlertDialog) }
            if (isDPBWifi()) {
                dialog?.setTitle(context?.getString(R.string.msg_battery_is_low))
                dialog?.setMessage(context?.getString(R.string.msg_please_turn_off_dpb_wifi))
            } else {
                dialog?.setTitle(context?.getString(R.string.msg_battery_is_low))
            }
            dialog?.setPositiveButton(context?.getString(R.string.confirm)) { _, _ -> }
            dialog?.setCancelable(true)
            dialog?.show()
        }
    }

    private fun showExhaustedBatteryDialog() {
        val dialog = context?.let { AlertDialog.Builder(it, R.style.AppAlertDialog) }
        dialog?.setTitle(context?.getString(R.string.auto_shutdown))
        dialog?.setPositiveButton(context?.getString(R.string.confirm)) { _, _ -> }
        dialog?.setCancelable(true)
        dialog?.show()
        val alertDialog = dialog?.create()
        alertDialog?.show()
        alertDialog?.findViewById<TextView>(android.R.id.message)?.apply {
            gravity = Gravity.CENTER
            textAlignment = View.TEXT_ALIGNMENT_CENTER
        }
    }

    private fun isExhaustedStorage(storage: Int): Boolean {
        return storage < AppConst.BLE_STORAGE_EXHAUSTED_LEVEL
    }

    private fun initModeChange(status: String) {
        (activity as? MainActivity)?.onModeChange(status)
    }

    private fun checkWifiStatus() {
        getViewModel()?.checkWifiStatus()
    }

    private fun dotAnimation(): Animation? {
        val animation: Animation = AlphaAnimation(1f, 0f) // Change alpha from fully visible to invisible
        animation.duration = 700 // duration - half a second
        animation.interpolator = LinearInterpolator() // do not alter animation rate
        animation.repeatCount = Animation.INFINITE // Repeat animation infinitely
        animation.repeatMode = Animation.REVERSE // Reverse animation at the end so the button will fade back in
        return animation
    }

    private fun getDPBInfo() {
        getViewModel()?.getDPBInfo()
    }

    private fun isConnectedFromSystem(): Boolean {
        return (activity as MainActivity).isConnectedFromSystem()
    }

    private fun openDPBWifi() {
        if (isReadyForOpeningWifi()|| DPBInfo.isFullStorageOpenBrowser|| DPBInfo.isFullStorageOpenLoop) {
            getViewModel()?.openDPBWifi()
        } else {
            showLowBatteryDialog(getViewModel()?.battery?.value?: 0, true)
        }
    }

    private fun isReadyForOpeningWifi(): Boolean {
        return getViewModel()?.battery?.value!! >= AppConst.WIFI_OPEN_BATTERY_MIN_LEVEL
                || getViewModel()?.isCharging?.value == true
    }

    private fun startUpdateLocation() {
        val mainActivity = activity as? MainActivity
        mainActivity?.startUpdateLocation()
    }

    private fun stopUpdateLocation() {
        val mainActivity = activity as? MainActivity
        mainActivity?.stopUpdateLocation()
    }

    private fun enableLocationUpdate() {
        var isGPSEnabled = getViewModel()?.isGPSEnabled?.value?: false
        isGPSEnabled = !isGPSEnabled
        context?.apply {
            var gpsString = this.getString(R.string.sync_gps_dialog_title) + ":"
            if (isGPSEnabled) {
                if (!AppPref.hasRemindedGPSFromPhone(context) || AppPref.isAlwaysRemindGPSFromPhone(context)) {
                    showGPSFromPhoneDialog()
                    AppPref.setRemindGPSFromPhone(requireContext(), true)
                } else {
                    getViewModel()?.statusText?.postValue(gpsString + this.getString(R.string.string_on))
                    startUpdateLocation()
                    getViewModel()?.isGPSEnabled?.postValue(true)
                    AppPref.enableGPSData(this, true)
                }
            } else {
                getViewModel()?.statusText?.postValue(gpsString + this.getString(R.string.string_off))
                stopUpdateLocation()
                getViewModel()?.isGPSEnabled?.postValue(false)
                AppPref.enableGPSData(this, false)
            }
        }
    }

    private fun checkVPN() {
        if (NetworkUtils.hasVPN()) {
            (activity as MainActivity).popDisableVPNDialog()
            Firebase.addInfo(Firebase.KEY_HAS_VPN, true)
        }
    }

    private fun checkFwUpgrade() {
        context?.apply {
            val model = AppPref.getAttemptUpgradeModel(this)
            if (DPBInfo.hasBluetooth && isNewFirmwareAvailable(DPBInfo.model, DPBInfo.fwVersion)) {
                if (isFwFileDownloaded(DPBInfo.model)) {
                    if (model == DPBInfo.model) {
                        showUpgradeFailDialog()
                        AppPref.setAttemptUpgradeModel(this, AppConst.EMPTY)
                    } else if (!isFwUpgradePostponed() && isValidBatteryLevel() &&
                        AppPref.getCloudFwVersion(this, DPBInfo.model) != AppConst.FW_MIN_VERSION) {
                        gotoFwUpgrade(DPBInfo.model)
                    }
                } else {
                    AppPref.setCacheFwVersion(this, DPBInfo.model, DPBInfo.fwVersion)
                }
            } else {
                checkDefaultDevice()
            }
        }
    }

    private fun checkEpoUpgrade() {
        context?.apply {
            gotoEpoUpgrade(DPBInfo.model)
        }
    }


    private fun isValidBatteryLevel(): Boolean {
        return getViewModel()?.isValidBatteryLevel() == true
    }

    private fun isNewFirmwareAvailable(model: String, curDpFwVer: String): Boolean {
        return if (curDpFwVer == AppConst.FW_MIN_VERSION) {
            false
        } else {
            getViewModel()?.isNewFirmwareAvailable(model, curDpFwVer)?: false
        }
    }

    private fun isFwFileDownloaded(model: String): Boolean {
        return getViewModel()?.isFwFileDownloaded(model)?: false
    }

    private fun isFwUpgradePostponed(): Boolean {
        return getViewModel()?.isFwUpgradePostponed()?: true
    }

    private fun isEpoUpgradePostponed(time:Long): Boolean {
        return getViewModel()?.isEpoUpgradePostponed(time)?: true
    }

    private fun showUpgradeFailDialog() {
        val dialog = context?.let { AlertDialog.Builder(it, R.style.AppAlertDialog) }
        dialog?.setMessage(context?.getString(R.string.upgrade_fw_by_toolbox))
        dialog?.setPositiveButton(context?.getString(R.string.confirm)) { _, _ -> }
        dialog?.setCancelable(true)
        dialog?.show()
    }

    private fun getViewModel() : BLEHomeViewModel?  {
        return viewModel
    }

    private fun gotoBrowser() {
        if(waitDisableWifi){
            DPBInfo.deleteFile = false
        }
        if(DPBInfo.isFullStorage&&!DPBInfo.isFullStorageOpenBrowser){
            showAutoShutdownDialog()
        }else{
            if (isDpbWifiConnected()) {
                findNavController().navigate(R.id.action_global_to_browser)
            } else {
                addQueuedAction(R.id.nav_browser)
                openDPBWifi()
            }
        }
    }

    private fun gotoLiveView() {
        if(DPBInfo.isFullStorage){
            showAutoShutdownDialog()
        }else{
            if (isDpbWifiConnected()) {
                if (needDisableMobileNetwork()) {
                    showTurnOffCellularDialog()
                } else {
                    if (AppPref.isLiveviewAlwaysLandscape(context)) {
                        findNavController().navigate(R.id.nav_landliveview)
                    } else {
                        findNavController().navigate(R.id.nav_liveview)
                    }
                }
            } else {
                addQueuedAction(R.id.nav_liveview)
                openDPBWifi()
            }
        }
    }

    private fun isDpbWifiConnected(): Boolean {
        return getViewModel()?.isDpbWifiConnected()?: false
    }

    private fun gotoFwUpgrade(model: String) {
        var bundle = Bundle()
        bundle.putString(AppConst.KEY_UPGRADE_MODEL, DPBInfo.model)
        bundle.putString(AppConst.KEY_PRODUCT_NAME, DPBInfo.config.productName)
        findNavController().navigate(R.id.nav_fw_upgrade, bundle)
    }

    private fun gotoEpoUpgrade(model: String) {
        var bundle = Bundle()
        bundle.putString(AppConst.KEY_UPGRADE_MODEL, model)
        bundle.putString(AppConst.KEY_PRODUCT_NAME, DPBInfo.config.productName)
        findNavController().navigate(R.id.nav_epo_upgrade, bundle)
    }

    private fun gotoResetTutorial() {
        findNavController().navigate(R.id.nav_tutorial_ble_reset)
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
            Firebase.logInfo("PID", DPBInfo.pid)
            Firebase.logInfo("WiFi SSID", DPBInfo.name)
            Firebase.logInfo("FwVersion", DPBInfo.fwVersion)
            //Firebase.logInfo("WO", "")
            Firebase.setUserProperty(this, Firebase.PROPERTY_MODEL_KEY, DPBInfo.model)
        }
    }

    private fun showTurnOffCellularDialog() {
        context?.apply {
            AlertDialog.Builder(this)
                .setMessage(R.string.turnoffcellular)
                .setPositiveButton(this.resources?.getString(R.string.confirm)) { _, _ ->
                    AppPref.setLastDisableMobileTime(this, System.currentTimeMillis())
                }
                .setCancelable(false)
                .show()
        }
    }

    private fun showMSDCModeDialog() {
        context?.apply {
            AlertDialog.Builder(this)
                .setTitle(R.string.connected_to_pc)
                .setPositiveButton(this.resources?.getString(R.string.confirm)) { _, _ ->
                    getViewModel()?.disconnect()
                }
                .setCancelable(false)
                .show()
        }
    }
    private fun sdCardErrorDialog() {
        context?.let { ctx ->
            val dialog = AlertDialog.Builder(ctx)
                .setTitle("SD card error")
                .setMessage("Use ToolBox to fix it")
                .setPositiveButton(ctx.getString(R.string.confirm)) { _, _ ->
                    getViewModel()?.disconnect()
                }
                .setCancelable(false)
                .create()

            dialog.setOnShowListener {
                dialog.getButton(AlertDialog.BUTTON_POSITIVE)?.setTextColor(
                    ContextCompat.getColor(ctx, R.color.dialogTextColor)
                )
            }

            dialog.show()
        }

    }

    private fun showGPSFromPhoneDialog() {
        var gpsString = this.getString(R.string.sync_gps_dialog_title) + ":"
        var statusOn = this.getString(R.string.string_on)
        context?.apply {
            var dialog = object: SyncGPSDialog(requireContext()) {
                override fun onConfirm() {
                    AppPref.enableGPSData(context, true)
                    getViewModel()?.isGPSEnabled?.postValue(true)
                    startUpdateLocation()
                    getViewModel()?.statusText?.postValue(gpsString + statusOn)
                }
                override fun onCancel() {
                    AppPref.enableGPSData(context, false)
                    getViewModel()?.isGPSEnabled?.postValue(false)
                }
            }
            dialog.show()
        }
    }

    private fun needDisableMobileNetwork(): Boolean {
        return context != null && isRTSP() && NetworkUtils.isConnectBothNetwork(requireContext())
                && !hasPopDisableDialog() && isDisabledPhoneModel()
    }

    private fun isRTSP(): Boolean {
        return DPBInfo.config.streamProtocol == AppConst.RTSP
    }

    private fun hasPopDisableDialog(): Boolean {
        context?.apply {
            val lastTime = AppPref.getLastDisableMobileTime(this)
            val curTime = System.currentTimeMillis()
            return lastTime != 0L && curTime - lastTime < Time.INTERVAL_MIN_REMIND_TURNOFF_MOBILE_NETWORK
        }
        return true
    }

    private fun isDisabledPhoneModel(): Boolean {
        try {
            context?.apply {
                val versionNum = Build.VERSION.SDK_INT.toString()
                val curPhone = Build.DEVICE
                val map = JSONObject(AppPref.getDisableMobileDeviceMap(this))
                val iterator: Iterator<*> = map.keys()
                while (iterator.hasNext()) {
                    val phone = iterator.next() as String
                    if (phone == curPhone) {
                        if (AppPref.isRTSPCheckAllAndroidVersion(this)) return true
                        else {
                            val versionNumbers = map.getString(phone).replace("\"", "").split(",").toTypedArray()
                            for (version in versionNumbers) {
                                if (version == versionNum || version == "all") {
                                    return true
                                }
                            }
                        }
                    }
                }
            }
        } catch (e: Exception) { }
        return false
    }

    private fun addQueuedAction(id: Int) {
        queuedActionId = id
    }

    private fun doQueuedAction() {
        if (queuedActionId != 0) {
            findNavController().navigate(queuedActionId)
            clearQueuedAction()
        }
    }

    private fun clearQueuedAction() {
        queuedActionId = 0
    }
}