package com.transcend.bcr.home

import android.annotation.SuppressLint
import android.app.Activity
import android.content.*
import android.content.pm.PackageManager
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.storage.StorageManager
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.MenuItem
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.annotation.RequiresApi

import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.documentfile.provider.DocumentFile
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import androidx.navigation.fragment.findNavController
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.wearable.Wearable
import com.transcend.bcr.CommandManager
import com.transcend.bcr.DeviceInfo
import com.transcend.bcr.R
import com.transcend.bcr.command.Firebase
import com.transcend.bcr.constant.AppConst.TAG
import com.transcend.bcr.preference.AppPref
import com.transcend.bcr.utils.DataUtils
import com.transcend.bcr.WifiSocket
import com.transcend.bcr.command.Command
import com.transcend.bcr.constant.*
import com.transcend.bcr.utils.Constant
import com.transcend.bcr.utils.LogUtils
import com.transcend.bcr.utils.UsbUtils
import com.transcend.bcr.utils.WearOSSupport.isSupportWearOS
import com.transcend.bcr.view.Toast
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import org.json.JSONObject
import java.util.ArrayList

abstract class BaseFragment : Fragment() {
    companion object {
        var isAutoRecord = false
        var lastWifiOnTime = 0L
    }
    var title = AppConst.EMPTY
    private var eventReceiver: BroadcastReceiver? = null
    private var isDialogShowing = false
    var connectedList = ArrayList<DeviceInfo>()
    private val mainViewModel: MainViewModel by activityViewModels()

    open fun onDisconnected() {
        resetDPBInfo()
        gotoDeviceHistory()
        updateDrawer()
        toastStatus(R.string.disconnect_device)
    }
    open fun onWifiConnected() {
        addLog(com.transcend.bcr.home.TAG.EVENT, "onWifiConnected")
    }
    open fun onOSConnected() {
        addLog(com.transcend.bcr.home.TAG.EVENT, "onOSConnected")
    }
    open fun onBluetoothConnected() {
        addLog(com.transcend.bcr.home.TAG.EVENT, "onBluetoothConnected")
    }
    open fun onWifiDisconnected() {
        addLog(com.transcend.bcr.home.TAG.EVENT, "onWifiDisconnected")
    }
    open fun onBluetoothReady() {}
    open fun onBleScanResult(result: String) {}
    open fun onfastPairScanResult(result: String) {}
    open fun onLoopWiFi() {}

    open fun onStartRec() {}
    open fun onStopRec() {}
    open fun onBatteryStatus(status: String) {}
    open fun onStorageStatus(status: String) {}
    open fun onFwUpgradeStatus(status: String) {}
    open fun onNowModeStatus(status: String) {
        CommandManager.writeCache(Command.NOW_MODE, status)
    }
    open fun onStealthModeStatus(status: String) {
        CommandManager.writeCache(Command.STEALTH_MODE, status)
    }
    open fun onMicrophoneStatus(status: String) {
        CommandManager.writeCache(Command.MICROPHONE, status)
    }
    open fun onBackPressed() {}
    open fun onStreamRecState(status: String) {}
    open fun onSnapShot() {}
    open fun onStorage(status: String) {}
    open fun onModeChange(status: String) {
        if (!isAutoRecord) {
            (activity as? MainActivity)?.onModeChange(status)
        }
        var mode = if (status == State.MODE_CHANGE_BUFFER) "Buffer" else "Record"
        Log.d(TAG, "onModeChange [$mode Mode]")
        addLog(com.transcend.bcr.home.TAG.EVENT, "onModeChange $status")
    }

    open fun onDPBWifiOn() {
        val currentTime = System.currentTimeMillis()
        /** Drop duplicate call back event */
        if (currentTime - lastWifiOnTime > Time.INTERVAL_MIN_OPEN_DPB_WIFI) {
            if(!DPBInfo.isFullStorageOpenLoop){
                lastWifiOnTime = currentTime
            }
            if (DPBInfo.password == AppConst.EMPTY) {
                DPBInfo.password = AppConst.DEFAULT_PASSWORD
            }
            if (DPBInfo.name == AppConst.EMPTY) {
                if(DPBInfo.model==Model.DPB5071|| DPBInfo.model==Model.DPB5070){
                    if(!DPBInfo.isFullStorage || DPBInfo.isFullStorageOpenBrowser){
                        connectDPB(DPBInfo.name, DPBInfo.password)
                    }else{
                        DPBInfo.isFullStorage = false
                        DPBInfo.isFullStorageOpenLoop = false
                    }
                }else{
                    if(!DPBInfo.isFullStorage|| DPBInfo.isFullStorageOpenBrowser){
                        CommandManager.execute(Command.WIFI_SSID) { value, status ->
                            if (status == State.SUCCESS && value.length >= 6) {
                                try {
                                    val dpbSSID = value.substring(0, 12) //SSID length of DPB with BLE is 12
                                    if (dpbSSID.substring(5, 6) == "_") {
                                        DPBInfo.name = dpbSSID
                                    }
                                } catch (e: Exception) {
                                    if (value.substring(5, 6) == "_") {
                                        DPBInfo.name = value
                                    }
                                }
                                connectDPB(DPBInfo.name, DPBInfo.password)
                            }
                        }
                    }else{
                        DPBInfo.isFullStorage = false
                        DPBInfo.isFullStorageOpenLoop = false
                    }
                }
            } else {
                if(!DPBInfo.isFullStorage|| DPBInfo.isFullStorageOpenBrowser){
                    connectDPB(DPBInfo.name, DPBInfo.password)
                }else{
                    DPBInfo.isFullStorage = false
                    DPBInfo.isFullStorageOpenLoop = false
                }
            }
        }

        Firebase.addInfo(Firebase.KEY_WIFI_OPEN, true)
        addLog(com.transcend.bcr.home.TAG.EVENT, "DPB Wifi on")
    }
    open fun onConnectFail() {
        resetDPBInfo()
        gotoDeviceHistory()
        updateDrawer()
        toastStatus(R.string.disconnect_device)
        addLog(com.transcend.bcr.home.TAG.EVENT, "onConnectFail")
    }
    open fun onWritePermissionGranted() {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setHasOptionsMenu(true)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        activity?.onBackPressedDispatcher?.addCallback(viewLifecycleOwner, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                onBackPressed()
            }
        })
    }

    override fun onStart() {
        super.onStart()
        registerReceiver()
    }

    override fun onResume() {
        super.onResume()
        setToolbarTitle()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            activity?.window?.setHideOverlayWindows(true)
        }
    }
    
    override fun onStop() {
        super.onStop()
        unregisterReceiver()
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == R.id.action_help) {
            gotoHelp()
        }
        return true
    }

    fun setupBluetooth() {
        (activity as? MainActivity)?.setupBluetooth()
    }

    fun gotoSystemWifi(ssid: String? = AppConst.EMPTY) {
        if (ssid != null && ssid != AppConst.EMPTY) {
            (activity as? MainActivity)?.showHintNotification(ssid)
        }
        (activity as? MainActivity)?.gotoSystemWifiSetting()
    }

    fun startPairDPB() {
        (activity as? MainActivity)?.startPairDPB()
    }

    fun connectDPB(target: String, password: String = AppConst.EMPTY): Boolean {
        return (activity as MainActivity).connectDPB(target, password)
    }

    private fun registerReceiver() {
        context?.let {
            eventReceiver = object : BroadcastReceiver() {
                override fun onReceive(contxt: Context?, intent: Intent?) {
                    if (intent != null && intent?.action == AppConst.DPB_EVENT) {
                        var event = intent?.getStringExtra(AppConst.EVENT)
                        var value = intent?.getStringExtra(AppConst.VALUE)
                        //Log.d(TAG, "onReceive $event")
                        when (event) {
                            Event.START_REC                  -> onStartRec()
                            Event.STOP_REC                   -> onStopRec()
                            Event.WIFI_CONNECT               -> onWifiConnected()
                            Event.WEAR_CONNECT               -> onOSConnected()
                            Event.WIFI_ON                    -> onDPBWifiOn()
                            Event.BLUETOOTH_READY            -> onBluetoothReady()
                            Event.BLUETOOTH_CONNECT          -> onBluetoothConnected()
                            Event.BLUETOOTH_DISCONNECT       -> onDisconnected()
                            Event.WIFI_SOCKET_STORAGE_STATUS -> onStorageStatus(value.toString())
                            Event.WIFI_SOCKET_BATTERY_STATUS -> onBatteryStatus(value.toString())
                            Event.WIFI_SOCKET_REC_STATUS     -> onStreamRecState(value.toString())
                            Event.WIFI_DISCONNECT            -> onDisconnected()
                            Event.BACK_HOME                  -> backHome()
                            Event.CONNECT_FAIL               -> onConnectFail()
                            Event.BLUETOOTH_NEED_ENABLE      -> onBluetoothDisabled()
                            Event.LOCATION_NEED_ENABLE       -> onLocationDisabled()
                            Event.GOTO_SYSTEM_WIFI           -> gotoSystemWifi(value)
                            Event.PERMISSION_GRANTED_STORAGE -> onWritePermissionGranted()
                        }
                        //Log.d(TAG, "onReceive event: $event")
                        var action = intent?.getStringExtra(BLEConst.ACTION)
                        when (action) {
                            BLEConst.ACTION_CHANGE_NOTIFICATION -> {
                                var uuid = intent?.getStringExtra(BLEConst.UUID)
                                var value = intent?.getByteArrayExtra(BLEConst.VALUE)
                                Log.d(TAG, "Receive notification: ${LogUtils.getCharacteristicName(uuid)}(${uuid?.substring(4, 8)})")
                                if (value != null) {
                                    val response = if(tmpDPBInfo.productName==Model.DPB40){
                                        value.toString(Charsets.UTF_8)
                                    }else{
                                        if (uuid != null && DataUtils.isStringType(uuid)) {
                                            DataUtils.byteArrayToStr(value)
                                        } else {
                                            value[2].toString()
                                        }
                                    }
                                    var index: String
                                    if(response!!.length>4&&!uuid!!.contains("2a19")&&!uuid!!.contains("fe01")&&!uuid!!.contains("fc06")){
                                        if(response.substring(0..1)=="00"){
                                            index = response.substring(4..5)
                                            when (index) {
                                                "05" -> {
                                                    onMicrophoneStatus(response.last().toString())
                                                }
                                                "11" -> {
                                                    onModeChange(response)
                                                }
                                                "10" -> {
                                                    onDPBWifiStatus(response.last().toString())
                                                }
                                                "0F" -> {
                                                    onSnapShot()
                                                }
                                                "12" -> {
                                                    onNowModeStatus(response.last().toString())
                                                }
                                                "06" -> {
                                                    onStealthModeStatus(response.last().toString())
                                                }
                                            }
                                        }
                                    }
                                    if(uuid!!.contains("2a19")&&tmpDPBInfo.productName==Model.DPB40){
                                        onBatteryStatus(response)
                                    }
                                    if(uuid!!.contains("fe01")&&tmpDPBInfo.productName==Model.DPB40){
                                        onStorageStatus(response)
                                    }

                                        if (tmpDPBInfo.productName!=Model.DPB40) {
                                            when (uuid) {
                                                BLEConst.UUID_STORAGE_CAPACITY -> onStorageStatus(response)
                                                BLEConst.UUID_BATTERY_LEVEL    -> onBatteryStatus(response)
                                                BLEConst.UUID_NOW_MODE         -> onNowModeStatus(response)
                                                BLEConst.UUID_STEALTH_MODE     -> onStealthModeStatus(response)
                                                BLEConst.UUID_MICROPHONE       -> onMicrophoneStatus(response)
                                                BLEConst.UUID_MODE_CHANGE      -> onModeChange(response)
                                                BLEConst.UUID_WIFI             -> onDPBWifiStatus(response)
                                                BLEConst.UUID_SNAPSHOT         -> onSnapShot()
                                                BLEConst.UUID_DEVICE_STORAGE   -> onStorageStatus(response)
                                                BLEConst.UUID_FW_UPGRADE_STATUS -> onFwUpgradeStatus(response)

                                            }
                                        }
                                }
                            }
                        }
                    } else if (intent != null && intent?.action == AppConst.SCAN_RESULT) {
                        val result = intent?.getStringExtra(AppConst.VALUE)
                        if (result != null) {
                            var list = AppPref.getConnectedHistory(context!!)
                            var isNewDevice = true
                            var deviceNameList = result.replace("[", "").replace("]", "")
                            var deviceNames = deviceNameList.split(",")
                            for(j in deviceNames.indices){
                                isNewDevice = true
                                if(list!!.contains(deviceNames[j].trim())){
                                    isNewDevice = false
                                }
                                if(isNewDevice){
                                    onfastPairScanResult(deviceNames[j].trim())
                                }
                            }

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

    private fun onDPBWifiStatus(status: String) {
        /** 0:off, 1:on */
        when (status) {
            State.WIFI_OFF    -> onWifiDisconnected()
            State.WIFI_ON     -> {
                if(!DPBInfo.deleteFile){
                    onDPBWifiOn()
                }
            }
        }
    }

    fun setToolbarTitle() {
        (activity as? MainActivity)?.setToolbarTitle(title)
    }

    fun resetDPBInfo() {
        Log.d(TAG, "resetDPBInfo")
        DPBInfo = DeviceInfo(AppConst.EMPTY)
        DPBInfo.productName = AppConst.EMPTY
        DPBInfo.isInit = false
        DPBInfo.isSecond = true
        CommandManager.reset(context)
        CommandManager.disconnectBle()
        WifiSocket.releaseSocket()
        AppPref.setFullStorage(requireContext(), false)
    }

    /**
     *  JsonUtils use for "DrivePro Body WiFi connected whitelist(abbr. DPB_WIFI_WHITELIST)".
     *
     *  The format of DPB_WIFI_WHITELIST is "OuterTag":{"DPB_WIFI_SSID":"ssid","DPB_WIFI_PASSWORD":"password"}.
     *  eg. "DPB20/DriveProBody20":{"DPB_WIFI_SSID":"DriveProBody20","DPB_WIFI_PASSWORD":"12345678"} or
     *        "DPB30/DPB30_5EC3B4":{"DPB_WIFI_SSID":"DPB30_5EC3B4","DPB_WIFI_PASSWORD":"12345678","NOTIFY_WIFI_PASS_NEED_CHANGE":"true"}
     */
    fun addDevice(deviceInfo: DeviceInfo) {
        context?.apply {
            var deviceList = try {
                JSONObject(AppPref.getConnectedHistory(this))
            } catch (e: Exception) {
                JSONObject()
            }
            var newDeviceObj = JSONObject()
            newDeviceObj.put(AppConst.TAG_DPB_WIFI_SSID, deviceInfo.name)
            newDeviceObj.put(AppConst.TAG_DPB_WIFI_PASSWORD, deviceInfo.password)
            newDeviceObj.put(AppConst.TAG_DPB_MAC_ADDRESS, deviceInfo.macAddress)
            if (DPBInfo.pid != AppConst.EMPTY) {
                newDeviceObj.put(AppConst.TAG_DPB_PID, deviceInfo.pid)
            }
            val fwVersion = if (deviceInfo.fwVersion == AppConst.FW_MIN_VERSION) AppConst.EMPTY else deviceInfo.fwVersion
            newDeviceObj.put(AppConst.TAG_DPB_FW_VER, fwVersion)
            newDeviceObj.put(AppConst.TAG_LAST_CONNECT_TIME, System.currentTimeMillis().toString())
            newDeviceObj.put(AppConst.TAG_EPO_UPGRADE_TIME, getEpoState())
            val key = "${deviceInfo.model}/${deviceInfo.name}"
            if (deviceInfo.name != AppConst.EMPTY && deviceInfo.model!= AppConst.EMPTY) {
                if (deviceList.has(key)) {
                    var deviceObj = deviceList.getJSONObject(key)
                    deviceObj.put(AppConst.TAG_LAST_CONNECT_TIME, System.currentTimeMillis().toString())
                    deviceList.put(key, deviceObj)
                } else {
                    deviceList.put(key, newDeviceObj)
                }

                AppPref.setConnectedHistory(this, deviceList.toString())
                var listGet = AppPref.getConnectedHistory(this)
                var toDeviceList = JSONObject(listGet)
                val keysToRemove = mutableListOf<String>()
                toDeviceList.keys().forEach { key ->
                    val model = key.substringBefore("/")
                    if (isSupportWearOS(model)) {
                        keysToRemove.add(key)
                    }
                }
                keysToRemove.forEach { key -> toDeviceList.remove(key) }
                sendStateToWear("device", toDeviceList)
            }
            if (deviceInfo.model!=Model.DPB10C && deviceInfo.hasBluetooth) {
                AppPref.setConnectedBleDevice(this, true)
            }
        }
    }

    private fun sendStateToWear(state: String, value: JSONObject) {
        Log.d("WearOS_all", "=$value")

        CoroutineScope(Dispatchers.IO).launch {
            try {
            val nodes = Wearable.getNodeClient((activity as MainActivity)).connectedNodes.await()
            for (node in nodes) {
                val jsonBytes = value.toString().toByteArray(Charsets.UTF_8)

                Wearable.getMessageClient((activity as MainActivity))
                    .sendMessage(node.id, state, jsonBytes)
                    .await()
            }
            } catch (e: ApiException) {
                Log.e("WearOS_all", "ApiException when sending message to wear: $e")
            } catch (e: Exception) {
                Log.e("WearOS_all", "Unexpected exception: $e")
            }
        }
    }
    private fun getEpoState():Long {
        context?.apply {
            val list = AppPref.getConnectedHistory(this)
            if(list!=AppConst.EMPTY){
                val deviceList = JSONObject(list!!)
                deviceList.keys().forEach { key ->
                    val deviceObj = deviceList.get(key) as JSONObject
                    if(deviceObj.getString(AppConst.TAG_DPB_WIFI_SSID).equals(DPBInfo.name)){
                        return try {
                            deviceObj.getString(AppConst.TAG_EPO_UPGRADE_TIME).toLong()
                        } catch (e: java.lang.Exception) {
                            AppConst.FIRST_EPO
                        }
                    }
                }
            }
        }
        return AppConst.FIRST_EPO
    }

    fun toastStatus(msgId: Int) {
        var toast = Toast()
        context?.apply { toast.show(this, this.resources.getString(msgId)) }
    }

    fun gotoBleHome() {
        findNavController().navigate(R.id.action_global_to_home)
    }

    open fun backHome() {
        gotoHome()
    }

    fun gotoHome() {
        if (!isInTutorial()) {
            if(DPBInfo.model==Model.DPB10C||DPBInfo.model==Model.DPB10D){
                checkDevice()
//                findNavController().navigate(R.id.nav_home_scsi)

            } else if (DPBInfo.model != AppConst.EMPTY && DPBInfo.hasBluetooth) {
                findNavController().navigate(R.id.action_global_to_home)
            } else {
                findNavController().navigate(R.id.nav_home_wifi)
            }
        }
    }


    fun checkDevice() {
        val isFindDevice = UsbUtils.isOtgDeviceExist((activity as MainActivity))
        if (isFindDevice) {
            if (UsbUtils.usbDevice != null) {
                if (UsbUtils.devices!!.isNotEmpty()&& UsbUtils.devices!![0].usbDevice.productName.toString().contains("DPB10")) {
                    if (UsbUtils.hasUSBPermission()){
                        if (UsbUtils.checkOTGPermission((activity as MainActivity))){
                            findNavController().navigate(R.id.nav_home_scsi)
                        }else{
                            dialogPermission()
                        }
                    }else{
                        UsbUtils.doUSBRequestPermission(requireContext())
                    }
                }
            }
        }
    }
    private val REQUEST_SAF = 1337
    fun dialogPermission(){
        val builder = AlertDialog.Builder(requireContext(),R.style.MyAlertTheme)
        builder.setTitle(activity?.getString(R.string.fw_remind_title))
        builder.setView(R.layout.dialog_ask_exit)
        builder.setNegativeButton(activity?.getString(R.string.cancel), null)
        builder.setPositiveButton(activity?.getString(R.string.confirm), null)
        builder.setCancelable(false)
        val dialog = builder.show()
        val tv = dialog.findViewById<TextView>(R.id.message)
        tv?.setText(activity?.getString(R.string.q_otg_permission_remind))
        val posBtn = dialog.getButton(DialogInterface.BUTTON_POSITIVE)
        posBtn.setOnClickListener {
            try {
                val storageManager = activity?.getSystemService(
                    StorageManager::class.java)!!
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    startActivityForResult(
                        storageManager.primaryStorageVolume.createOpenDocumentTreeIntent(),
                        REQUEST_SAF
                    )
                }
//                val storageManager = activity?.getSystemService(
//                    StorageManager::class.java)!!
//                startActivityForResult(
//                    storageManager.primaryStorageVolume.createOpenDocumentTreeIntent(),
//                    REQUEST_SAF
//                )
            } catch (e: ActivityNotFoundException) {
//                        FirebaseAnalyticsFactory().getInstance().cLogNonFatalException(e)
            } catch (e: NullPointerException){
//                        FirebaseAnalyticsFactory().getInstance().cLogNonFatalException(e)
            } catch (e: java.lang.Exception){
//                        FirebaseAnalyticsFactory().getInstance().cLogNonFatalException(e)
            }
            dialog.dismiss()
        }
        posBtn.textSize = 18f
        val negBtn = dialog.getButton(DialogInterface.BUTTON_NEGATIVE)
        negBtn.setOnClickListener {
            dialog.dismiss()
        }
        negBtn.textSize = 18f
        posBtn.setTextColor(requireActivity().getColor(R.color.colorTsRedLightBlue))
        negBtn.setTextColor(requireActivity().getColor(R.color.colorDialogBtnDisable))

    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(
        requestCode: Int,
        resultCode: Int,
        data: Intent?
    ) {
        try {
            val uri = data?.data
            if(checkOTG(uri!!)){
                (activity as MainActivity).contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
                AppPref.setOTGKey((activity as MainActivity), UsbUtils.usbDevice?.serialNumber, uri.toString())
                UsbUtils.doUSBRequestPermission((activity as MainActivity))
                if(UsbUtils.devices!![0].usbDevice.productName.toString().trim()=="DPB10C"){
                    DPBInfo.model = Model.DPB10C
                    DPBInfo.name = "DPB10C"
                }else{
                    DPBInfo.model = Model.DPB10D
                    DPBInfo.name = "DPB10D"
                }
                addDevice(DPBInfo)
                (activity as MainActivity).updateDrawer()
//            openSomeActivityForResult()
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R ||
                    (Environment.isExternalStorageManager() && Build.VERSION.SDK_INT <= Build.VERSION_CODES.S_V2)) {
                    if (ContextCompat.checkSelfPermission((activity as MainActivity), android.Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
                        ActivityCompat.requestPermissions((activity as MainActivity), arrayOf(android.Manifest.permission.WRITE_EXTERNAL_STORAGE), Constant.onHOMEPERMISSIONS_REQUEST_WRITE_STORAGE)
                    }
                }
            }else{
                dialogPermission()
            }
        }catch (e:NullPointerException){
            gotoHelpDpb10c()
        }
    }
    fun checkOTG( uri: Uri): Boolean {
        if (!uri.toString().contains("primary")) {
            val rootDir = DocumentFile.fromTreeUri(activity as MainActivity, uri!!)
            return !(rootDir != null && !rootDir.isDirectory)
        }else
            return false
    }
    private var isLowBatteryStorageDialogShowed = false

    private fun setIsLowBatteryStorageDialogShowed(showed: Boolean) {
        isLowBatteryStorageDialogShowed = showed
    }

     fun isLowBatteryStorageDialogShowed(): Boolean {
        return isLowBatteryStorageDialogShowed
    }

     fun showAskBatteryLowDialog() {
        val dialog = context?.let { AlertDialog.Builder(it, R.style.AppAlertDialog) }
        dialog?.setTitle(context?.getString(R.string.title_battery_is_exhausted_wifi_disconnect))
        dialog?.setMessage(context?.getString(R.string.battery_is_low))
        dialog?.setPositiveButton(context?.getString(R.string.confirm)){ _, _ -> disableWiFi() }
        dialog?.show()
        setIsLowBatteryStorageDialogShowed(true)
    }

    private fun disableWiFi() {
        val wifiManager = context?.getSystemService(Context.WIFI_SERVICE) as WifiManager
        wifiManager.setWifiEnabled(false)
    }

    fun showAutoShutdownDialog() {
        val dialog = context?.let { AlertDialog.Builder(it, R.style.AppAlertDialog) }
        val customTitle = TextView(context).apply {
            text = context?.getString(R.string.title_memory_is_exhausted_auto_shutdown)
            gravity = Gravity.CENTER
            textAlignment = View.TEXT_ALIGNMENT_CENTER
            textSize = 20f
            setTextColor(ContextCompat.getColor(requireContext(), R.color.black))
            setPadding(16, 16, 16, 16) // 設置間距
        }
        dialog?.setCustomTitle(customTitle)
        dialog?.setMessage(context?.getString(R.string.msg_memory_is_exhausted_auto_shutdown))
        dialog?.setPositiveButton(context?.getString(R.string.confirm)){ _, _ -> }
        setIsLowBatteryStorageDialogShowed(true)
        val alertDialog = dialog?.create()
        alertDialog?.show()
        alertDialog?.findViewById<TextView>(android.R.id.message)?.apply {
            gravity = Gravity.CENTER
            textAlignment = View.TEXT_ALIGNMENT_CENTER
        }
    }

    fun showLiveViewDisabledDialog(){
        val dialog = context?.let { AlertDialog.Builder(it, R.style.AppAlertDialog) }
        dialog?.setTitle(context?.getString(R.string.title_memory_is_exhausted_no_liveview))
        dialog?.setMessage(context?.getString(R.string.msg_memory_is_exhausted_no_liveview))
        dialog?.setPositiveButton(context?.getString(R.string.confirm)){ _, _ -> }
        dialog?.show()
        setIsLowBatteryStorageDialogShowed(true)
    }

    open fun onBluetoothDisabled() {
        val dialog = context?.let { AlertDialog.Builder(it, R.style.AppAlertDialog) }
        dialog?.setTitle(context?.getString(R.string.please_enable_bluetooth))
        dialog?.setPositiveButton(context?.getString(R.string.confirm)){ _, _ ->
            isDialogShowing = false
        }
        if (!isDialogShowing) {
            dialog?.show()
            isDialogShowing = true
        }
    }

    open fun onLocationDisabled() {
        val dialog = context?.let { AlertDialog.Builder(it, R.style.AppAlertDialog) }
        dialog?.setTitle(context?.getString(R.string.for_search_around_device_request_location_permission))
        dialog?.setPositiveButton(context?.getString(R.string.confirm)){ _, _ ->
            isDialogShowing = false
            try {
                var intent = Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS);
                startActivity(intent)
            } catch (e: java.lang.Exception) {}
        }
        dialog?.show()
    }

    fun sendFailConnectEvent() {
        (activity as? MainActivity)?.sendFailConnectEvent()
    }

    fun setUpSystemUI() {
        activity?.apply {
            (activity as AppCompatActivity)?.supportActionBar?.show()
            mainViewModel.updateStatusBarColor(R.color.colorAccent)
            showSystemBar(this)
        }
    }

    private fun showSystemBar(activity: Activity) {
        val decorView = activity.window.decorView
        val uiOptions = (View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN)
        decorView.systemUiVisibility = uiOptions
    }

    private fun updateDrawer() {
        (activity as? MainActivity)?.updateDrawer()
    }

    fun addLog(tag: String, msg: String) {
        (activity as? MainActivity)?.addLog(tag, msg)
    }

    fun logScreenView(screenName: String) {
        context?.let { Firebase.logScreenView(it, screenName) }
    }

    private fun isInTutorial(): Boolean {
        return getCurPageID() == R.id.nav_tutorial_ble_on ||
                getCurPageID() == R.id.nav_tutorial_ble_pair ||
                getCurPageID() == R.id.nav_tutorial_wifi_on||
                getCurPageID() == R.id.nav_tutorial_type_c
                //getCurPageID() == R.id.nav_tutorial_wifi_pair
    }

    private fun getCurPageID(): Int? {
        return (activity as MainActivity).getCurPageID()
    }

    fun gotoProductList() {
        findNavController().navigate(R.id.nav_product_list)
    }

    fun gotoDeviceHistory() {
        findNavController().navigate(R.id.nav_history)
    }

    private fun gotoHelp() {
        val bundle = Bundle()
        bundle.putString("url", "https://help.transcendcloud.com/DriveProBody/index.html?os=Android")
        findNavController().navigate(R.id.nav_help)
    }
    private fun gotoHelpDpb10c() {
        val bundle = Bundle()
        bundle.putString("url", "https://help.transcendcloud.com/DriveProBody/index.html?page=dpb10c&section=1_3")
        findNavController().navigate(R.id.nav_help)
    }
}