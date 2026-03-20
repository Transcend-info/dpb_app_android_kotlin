package com.transcend.bcr.home

import android.Manifest
import android.app.ProgressDialog
import android.content.*
import android.content.Context.RECEIVER_NOT_EXPORTED
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.PorterDuff
import android.hardware.usb.UsbManager
import android.os.*
import android.os.storage.StorageManager
import android.util.Log
import android.view.*
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
//import com.github.mjdev.libaums.UsbMassStorageDevice
import com.transcend.bcr.usb.UsbMassStorageDevice
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.wearable.DataClient
import com.google.android.gms.wearable.Wearable
import com.transcend.bcr.BuildConfig
import com.transcend.bcr.CommandManager
import com.transcend.bcr.DeviceInfo
import com.transcend.bcr.R
import com.transcend.bcr.command.Command
import com.transcend.bcr.command.Firebase
import com.transcend.bcr.constant.*
import com.transcend.bcr.preference.AppPref
import com.transcend.bcr.settings.dialog.PasswordDialog
import com.transcend.bcr.setup.PermissionBottomSheetFragment
import com.transcend.bcr.setup.WakeDeviceDialog
import com.transcend.bcr.utils.*
import com.transcend.bcr.utils.WearOSSupport.isSupportWearOS
import com.transcend.bcr.view.RatingDialog
import kotlinx.coroutines.*
import kotlinx.coroutines.tasks.await
import org.json.JSONObject
import java.io.*
import java.util.*
import kotlin.concurrent.fixedRateTimer


class HistoryFragment : BaseFragment(){

    private var loadingDialog : ProgressDialog? = null
    private var deviceNotFoundDialog: AlertDialog? = null
    private var targetMacAddress = AppConst.EMPTY
//    private var connectedList = ArrayList<DeviceInfo>()
    private var historyAdapter : DeviceHistoryAdapter? = null
    private var recyclerview : RecyclerView? = null
    private var nearbyDevices = AppConst.EMPTY
    private var deviceScanner: Timer? = null
    private var isSwitchDevice = false
    private var lastConnectedDevice = AppConst.EMPTY
    private var mainScope = CoroutineScope(Dispatchers.Main)
    private var hasClicked = false
    private lateinit var dataClient: DataClient

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        setHasOptionsMenu(true)
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        val root = inflater.inflate(R.layout.fragment_history, container, false)
        title = context?.resources?.getString(R.string.select_your_camera)?: AppConst.EMPTY
        root.findViewById<TextView>(R.id.btn_add_new_device).setOnClickListener {
            resetDPBInfo()
            gotoProductList()
        }

        recyclerview = root.findViewById(R.id.device_history)
        recyclerview?.layoutManager = LinearLayoutManager(context)
        connectedList = getDeviceHistory()

        historyAdapter = context?.let { DeviceHistoryAdapter(it, connectedList) }
        recyclerview?.adapter = historyAdapter
        val itemTouchHelper = ItemTouchHelper(onItemTouchCallback)
        itemTouchHelper.attachToRecyclerView(recyclerview)
        checkEpoData()
        loadingDialog = ProgressDialog(context, R.style.AppAlertDialog)
        loadingDialog?.setMessage(context?.getString(R.string.connecting))
        if (!isLocationPermissionGranted()||!isBluetoothPermissionGranted()) {
            gotoPermissionBottomSheet()
        }
        return root
    }
    @Suppress("DEPRECATION")
    private fun gotoPermissionBottomSheet() {
        var bundle = Bundle()
        val fragment = PermissionBottomSheetFragment()
        fragment.arguments = bundle
        fragmentManager?.let { fm -> fragment.show(fm, "") }//NOSONAR
    }
    private fun isLocationPermissionGranted(): Boolean {
        val context = context ?: return false
        return ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun isBluetoothPermissionGranted(): Boolean {
        val context = context ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                context, Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }
    override fun onResume() {
        super.onResume()
        context?.apply {



            if (AppPref.hasConnectedBleDevice(this)) {
                startScanNearbyDevices()
            }
            if (NetworkUtils.isOuterNetworkConnected(this) && isTimeForRating(this)) {
                val lastVersion = AppPref.getAppVersion(this)
                val nowVersion = VersionUtils.numberOf(BuildConfig.VERSION_NAME)
                if(lastVersion != 0){
                    if(nowVersion > lastVersion){
                        showRatingDialog()
                    }
                }else{
                    AppPref.setAppVersion(this, nowVersion)
                }
            }
            val devices = UsbMassStorageDevice.getMassStorageDevices(this)
            if (devices.isNotEmpty()&& devices[0].usbDevice.productName.toString().contains("10C")&& DPBInfo.isConnect){
                if(!DPBInfo.isConnect && DPBInfo.name == AppConst.EMPTY){
                    DPBInfo = DeviceInfo("DPB5013")
                    DPBInfo.name = "DPB10C"
                    DPBInfo.pid =  Integer.toHexString(devices[0].usbDevice.productId)
                }
            }else if(devices.isNotEmpty()&& devices[0].usbDevice.productName.toString().contains("10D")&& DPBInfo.isConnect){
                if(!DPBInfo.isConnect && DPBInfo.name == AppConst.EMPTY){
                    DPBInfo = DeviceInfo("DPB5014")
                    DPBInfo.name = "DPB10D"
                    DPBInfo.pid =  Integer.toHexString(devices[0].usbDevice.productId)
                }
            }
//            else{
//                DPBInfo = DeviceInfo(AppConst.EMPTY)
//                DPBInfo.name = AppConst.EMPTY
//            }
        val filter = IntentFilter()
        filter.addAction(UsbUtils.ACTION_USB_PERMISSION)
        filter.addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED)
        filter.addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
        filter.addAction(UsbManager.EXTRA_PERMISSION_GRANTED)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    registerReceiver(usbReceiver, filter,RECEIVER_NOT_EXPORTED)
            } else {
                registerReceiver(usbReceiver, filter)
            }
        }
        historyAdapter?.notifyDataSetChanged()



    }

    override fun onPause() {
        super.onPause()
        loadingDialog?.dismiss()
        deviceNotFoundDialog?.dismiss()
        deviceScanner?.cancel()
    }

    override fun onCreateOptionsMenu(menu: Menu, inflater: MenuInflater) {
        menu.clear()
        inflater.inflate(R.menu.menu_help, menu)
        menu.findItem(R.id.action_help).icon?.setColorFilter(Color.WHITE, PorterDuff.Mode.SRC_IN)
        super.onCreateOptionsMenu(menu, inflater)
    }

    override fun onBluetoothReady() {
        super.onBluetoothReady()
        if (targetMacAddress != AppConst.EMPTY) {
            connectDPB(targetMacAddress)
        }
    }

    override fun onBluetoothDisabled() {
        super.onBluetoothDisabled()
        loadingDialog?.dismiss()
    }

    override fun onLocationDisabled() {
        super.onLocationDisabled()
        loadingDialog?.dismiss()
    }

    override fun onWifiConnected() {
        gotoHome()
    }

    private fun isEpoUpdatePostponed(): Boolean {
        return AppPref.getDelayDownloadEpo(requireContext()) > System.currentTimeMillis()
    }

    override fun onBluetoothConnected() {
        if(DPBInfo.model==Model.DPB5060){
            (activity as MainActivity).updateLocationForConnect()
        }
        if(DPBInfo.model == Model.DPB5033||DPBInfo.model == Model.DPB5060){
            getFwVersion()
        }else{
            if(DPBInfo.model==Model.DPB5071|| DPBInfo.model==Model.DPB5070){
                getSecurity()
            }else{
                gotoBleHome()
            }
        }
    }

    private fun isSupportSecurity():Boolean{
        return when (DPBInfo.model) {
            Model.DPB5033 -> {
                VersionUtils.numberOf(DPBInfo.fwVersion) >= VersionUtils.numberOf("1.6.1")
            }
            Model.DPB5060 -> {
                VersionUtils.numberOf(DPBInfo.fwVersion) >= VersionUtils.numberOf("1.4.0")
            }
            else -> false
        }
    }

    private fun getFwVersion() {
        CommandManager.execute(Command.FIRMWARE_VERSION) { value, status ->
            if (status == State.SUCCESS) {
                if (value.contains(".")) {
                    DPBInfo.fwVersion = value
                    if(isSupportSecurity()){
                        getSecurity()
                    }else{
                        gotoBleHome()
                    }
                }
            }
        }
    }
    var errorPassword = false
    private fun getSecurity(){
        if(DPBInfo.model==Model.DPB5071|| DPBInfo.model==Model.DPB5070){
            CommandManager.execute2(Command.LOCK) { value, status ->
                if (status == State.SUCCESS) {
                    try {
                        if(value.last().toString()=="1"){
                            showPasswordDialog(errorPassword)
                            logEvent(false)
                        }else{
                            var bundle = Bundle()
                            bundle.putString(AppConst.KEY_PRODUCT_NAME, DPBInfo.productName)
                            findNavController().navigate(R.id.action_global_to_home,bundle)
                            logEvent(true)
                        }
                        Log.d(AppConst.TAG, "Lock: $value")
                    } catch (e: java.lang.Exception) {
                        Log.d(AppConst.TAG, "e: "+e)
                    }
                }
            }
        }else{
            CommandManager.execute(Command.LOCK) { value, status ->
                if (status == State.SUCCESS) {
                    try {
                        if(value==BLEConst.LOCK){
                            if(errorPassword){
                                loadingDialog!!.dismiss()
                                initLoadingDialog()
                                errorPassword = false
                            }else{
                                loadingDialog!!.dismiss()
                                showPasswordDialog(errorPassword)
                            }
                            logEvent(false)
                        }else{
                            gotoBleHome()
                            logEvent(true)
                        }
                        Log.d(AppConst.TAG, "Lock: $value")
                    } catch (e: Exception) {
                        Log.d(AppConst.TAG, "e: "+e)
                    }
                }
            }
        }

    }

    private fun logEvent(result:Boolean){
        val bundle = Bundle()
        bundle.putBoolean(Firebase.KEY_SECURITY_STATE, result)
        Firebase.logEvent(requireContext(), Firebase.EVENT_SECURITY, bundle)
    }

    private fun initLoadingDialog() {
        val dialog = context?.let { AlertDialog.Builder(it, R.style.AppAlertDialog) }
        dialog?.setMessage(context?.resources?.getString(R.string.incorrect_password))
        dialog?.setPositiveButton(context?.getString(R.string.yes)) { _, _ ->

        }
        dialog?.show()
    }

    fun setSecurity(password: String) {
        if(DPBInfo.model==Model.DPB5071|| DPBInfo.model==Model.DPB5070){
            writefc0d(password)
        }else{
            CommandManager.execute(Command.LOCK, password) { _, status ->
                if (status == State.SUCCESS) {
                    Handler(Looper.getMainLooper()).postDelayed({
                        getSecurity()
                        Log.d(AppConst.TAG, "Lock: $status")
                    },1000)
                } else {

                    // todo: fail message
                }
            }
        }

    }

    private fun writefc0d(password:String) {
        val data = "00"+"0"+Integer.toHexString(password.length)+password
        CommandManager.execute2(Command.LOCK,data) { _, status ->
            if (status == State.SUCCESS) {
                getSecurity()
            }else{
                gotoBleHome()
                logEvent(true)
            }
        }
    }

    private fun showPasswordDialog(state:Boolean) {
        val dialog = object: PasswordDialog(requireContext(),state) {
            override fun onApply(label: String) {
                loadingDialog?.show()
                setSecurity(label)
                errorPassword = true
            }
        }
        dialog.show()
    }

    override fun onDisconnected() {
        resetDPBInfo()
        lastConnectedDevice = AppConst.EMPTY
    }

    override fun onConnectFail() {
        if (isSwitchDevice) {
            isSwitchDevice = false
        } else {
            loadingDialog?.dismiss()
            sendFailConnectEvent()
            showDeviceNotFoundDialog()
            startScanNearbyDevices()
        }
    }

    override fun onBleScanResult(result: String) {
        nearbyDevices = "$result,$lastConnectedDevice"
        historyAdapter?.notifyDataSetChanged()
    }

    override fun backHome() {
        if (AppPref.isTemporarilyDirectToWiFiSettings(context)) {
            loadingDialog?.show()
            /** Using one wifi command to check DPB connection status */
            CommandManager.execute(Command.WIFI_SSID) { value, status ->
                if (status == State.SUCCESS) {
                    mainScope.launch {
                        findNavController().navigate(R.id.nav_home_wifi)
                    }
                } else {
                    loadingDialog?.dismiss()
                }
            }
        }
    }

    private fun switchDevice() {
        if (DPBInfo.isInit) {
            isSwitchDevice = true
            lastConnectedDevice = DPBInfo.name
            resetDPBInfo()
        }
    }

    private fun startConnect(device: DeviceInfo) {
        Log.d(AppConst.TAG, "$device")
        switchDevice()
        deviceScanner?.cancel()
        loadingDialog?.show()
        val result = if (device.hasBluetooth) {
            tmpDPBInfo = device
            DPBInfo.password = device.password
            DPBInfo.model = device.model
            connectDPB(device.macAddress)
        } else {
            if (NetworkUtils.hasVPN()){
                loadingDialog?.dismiss()
                (activity as MainActivity).popDisableVPNDialog()
                false
            } else {
                DPBInfo = device
                connectDPB(device.name, device.password)
            }
        }
        if (!result) {
            targetMacAddress = device.macAddress
        }
        Firebase.addInfo(Firebase.KEY_FIRST_CONNECT, "0")
    }

    private fun startScanNearbyDevices() {
        deviceScanner?.cancel()
        if (connectedList.size > 0) {
            deviceScanner = fixedRateTimer("deviceScanner", false, 0, Time.DURATION_NEARBY_DEVICE_SCAN_TIME + 1000) {
                try {
                    (activity as MainActivity).startScanNearbyDevices(Time.DURATION_NEARBY_DEVICE_SCAN_TIME)
                } catch (e: Exception) {}
            }
        }
    }

    private fun checkEpoData(){
        for(deviceInfo in connectedList){
            if(deviceInfo.model==Model.DPB5060||deviceInfo.model==Model.DPB5071||deviceInfo.model==Model.DPB5070){
                if(!isEpoUpdatePostponed()){
                    val bundle = Bundle()
                    bundle.putBoolean(AppConst.KEY_DOWNLOAD_EPO, true)
                    gotoDownloadEpo(bundle)
                }
                break
            }
        }
    }

    private fun getDeviceHistory(): ArrayList<DeviceInfo> {
        val history = ArrayList<DeviceInfo>()
        try {
            context?.apply {
                var list = AppPref.getConnectedHistory(this)
                if (list == AppConst.EMPTY) {
                    list = readOldFileList()
                    if (list != null) {
                        copyOldDeviceList(list)
                        deleteOldDeviceList()
                    }
                }
                var deviceList = JSONObject(list)
                deviceList.keys().forEach { key ->
                    var deviceObj = deviceList.get(key) as JSONObject
                    var model = key.substring(0, key.indexOf("/"))
                    if(model== Model.DPB40){
                        model = if(deviceObj.getString(AppConst.TAG_DPB_PID)=="5071"){
                            Model.DPB5071
                        }else{
                            Model.DPB5070
                        }
                    }
                    var info = DeviceInfo(model)
                    info.name = deviceObj.getString(AppConst.TAG_DPB_WIFI_SSID)
                    try {
                        info.pid = deviceObj.getString(AppConst.TAG_DPB_PID)
                    } catch (e: Exception) {}
                    if(!model.contains("DPB10")&&!model.contains("DPB5014")) {
                        try {
                            var password = deviceObj.getString(AppConst.TAG_DPB_WIFI_PASSWORD)
                            info.password =
                                if (isValidPassword(password)) password else AppConst.DEFAULT_PASSWORD
                        } catch (e: Exception) {
                        }
                        try {
                            info.macAddress = deviceObj.getString(AppConst.TAG_DPB_MAC_ADDRESS)
                        } catch (e: Exception) {
                            /** Mac address is not included in device history of old java version
                             * If user has only one device, we try to get last connected device mac address
                             * */
                            if (deviceList.length() == 1) {
                                info.macAddress = getLatestBondedBleMacAddress(info.name)
                            }
                        }
                        try {
                            info.lastConnectedTime =
                                deviceObj.getString(AppConst.TAG_LAST_CONNECT_TIME).toLong()
                        } catch (e: Exception) {
                        }
                        if (info.hasBluetooth && !isValidMacAddress(info.macAddress)) {
                            /** Mac address is not included in device history of old java version
                             * Therefore, let user setup device again
                             * */
                        } else {
                            history.add(info)
                        }
                    }else{
                        history.add(info)
                    }
                }
            }
        } catch (e: Exception) {}
        history.sortWith(compareByDescending {it.lastConnectedTime})
        return history
    }


    private fun removeDevice(position: Int) {
        if (position < 0 || position >= connectedList.size) return
        var deviceInfo = connectedList[position]
        connectedList.removeAt(position)
        historyAdapter?.notifyItemRemoved(position)
        historyAdapter?.notifyItemRangeChanged(position, connectedList.size)
        context?.apply {
            try {
                var deviceList = JSONObject(AppPref.getConnectedHistory(this))
                val key = "${deviceInfo.model}/${deviceInfo.name}"
                if(AppPref.getDefaultDevice(requireContext())==deviceInfo.name){
                    AppPref.setDefaultDevice(requireContext(), AppConst.EMPTY)
                }
                deviceList.remove(key)
                AppPref.setConnectedHistory(this, deviceList.toString())

                val keysToRemove = mutableListOf<String>()
                deviceList.keys().forEach { key ->
                    val model = key.substringBefore("/")
                    if (isSupportWearOS(model)) {
                        keysToRemove.add(key)
                    }
                }
                keysToRemove.forEach { key -> deviceList.remove(key) }
                sendStateToWear("device", deviceList)

                historyAdapter?.notifyDataSetChanged()
            } catch (e: Exception) {}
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
    private fun isCurrentSearch(deviceName: String): Boolean {
        if(deviceName.contains("DPB10")){
                val devices = UsbMassStorageDevice.getMassStorageDevices(requireContext())
                if (devices.isNotEmpty()&& devices[0].usbDevice.productName.toString().contains("DPB10")){
                    val name = devices[0].usbDevice.productName.toString()
                    return devices.isNotEmpty()&& name.contains(deviceName)
                }else{
                    return false
                }
        }
        return deviceName == DPBInfo.name && DPBInfo.isInit
    }
    private fun isCurrentConnected(deviceName: String): Boolean {
        if(deviceName.contains("DPB10")){
            if(DPBInfo.isConnect){
                val devices = UsbMassStorageDevice.getMassStorageDevices(requireContext())
                if (devices.isNotEmpty()&& devices[0].usbDevice.productName.toString().contains("DPB10")){
                    val name = devices[0].usbDevice.productName.toString()
                    return devices.isNotEmpty()&& name.contains(deviceName)
                }else{
                    return false
                }
            }else{
                return false
            }

        }
        return deviceName == DPBInfo.name && DPBInfo.isInit
    }

    private fun gotoDownloadEpo(bundle: Bundle) {
        findNavController().navigate(R.id.nav_epo_download, bundle)
    }
    private var wakeDialog: WakeDeviceDialog? = null
    var deviceName = ""
    var model = ""

    private fun isNearbyDevice(device: DeviceInfo): Boolean {
        return ((!device.hasBluetooth && device.model!=Model.DPB10C && device.model!=Model.DPB10D) || (device.hasBluetooth && nearbyDevices.contains(device.name)))
    }
    var productModel = ""
    inner class DeviceHistoryAdapter(val context: Context, private val history: List<DeviceInfo>):
        RecyclerView.Adapter<DeviceHistoryAdapter.DeviceViewHolder>() {

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): DeviceViewHolder {
            val inflater = LayoutInflater.from(parent.context)
            val view = inflater.inflate(R.layout.item_device_history, parent, false)
            return DeviceViewHolder(view)
        }

        override fun onBindViewHolder(holder: DeviceViewHolder, position: Int) {
            holder.bind(position)
        }

        override fun getItemCount(): Int {
            return history.size
        }
        var searchConnect = false
        inner class DeviceViewHolder(itemView: View): RecyclerView.ViewHolder(itemView) {
            fun bind(position: Int) {
                val device = history[position]
                var productName = device.config.productName
                productModel = device.model
                itemView.findViewById<ImageView>(R.id.iv_device_model).setImageResource(getProductImage(productName, isNearbyDevice(device)))
                itemView.findViewById<TextView>(R.id.tv_ssid).text = device.name
                itemView.findViewById<TextView>(R.id.tv_connected).visibility =
                    if (isCurrentConnected(device.name)) View.VISIBLE else View.GONE
                itemView.findViewById<ImageView>(R.id.iv_tag).setOnClickListener {
                    if (context != null) {
                        if (AppPref.getDefaultDevice(context) == device.name) {
                            AppPref.setDefaultDevice(context, AppConst.EMPTY)
                        } else {
                            AppPref.setDefaultDevice(context, device.name)
                        }
                    }
                    historyAdapter?.notifyDataSetChanged()
                }
                itemView.findViewById<ImageView>(R.id.iv_radiowaves).setOnClickListener {
                    deviceName = device.name
                    model = device.model
                    var lat = 0.0
                    var lon = 0.0
                    context?.apply {
                        AppPref.getLastLocation(this, deviceName)?.apply {
                            lat = this.split(",")[0].toDouble()
                            lon = this.split(",")[1].toDouble()
                        }
                    }

                    if (wakeDialog == null) {
                        wakeDialog = WakeDeviceDialog("DrivePro Body喚醒中") {}
//                        wakeDialog?.setLocation(lat, lon)

                    }
                    wakeDialog!!.show((activity as AppCompatActivity).supportFragmentManager, "WakeDeviceDialog")
                    wakeDialog!!.isCancelable = false
                    searchConnect = true
                    val mainActivity = activity as? MainActivity
                    mainActivity?.startBroDPB()
                }
                itemView.findViewById<View>(R.id.view_info).setOnClickListener {
                    hasClicked = true
                    if(device.model==Model.DPB10C||device.model==Model.DPB10D){
                        val devices = UsbMassStorageDevice.getMassStorageDevices(context)
                        if (devices.isNotEmpty() && devices[0].usbDevice.productName.toString().contains("DPB10")){
                                if(device.name=="DPB10C"){
                                    DPBInfo = DeviceInfo("DPB5013")
                                    DPBInfo.name = "DPB10C"
                                    DPBInfo.pid =  Integer.toHexString(devices[0].usbDevice.productId)
                                }else if(device.name=="DPB10D"){
                                    DPBInfo = DeviceInfo("DPB5014")
                                    DPBInfo.name = "DPB10D"
                                    DPBInfo.pid =  Integer.toHexString(devices[0].usbDevice.productId)
                                }

                                gotoHome()
                        }
                    }else if (isCurrentConnected(device.name) && DPBInfo.isInit) {
                        loadingDialog?.show()
                        gotoHome()
                    } else {
                        if (DPBInfo.hasBluetooth && (SDKUtils.isOverS() && !PermissionUtils.isBLEPermissionGranted(requireActivity()))) {
                            checkPermission()
                        } else {
                            loadingDialog?.show()
                            startConnect(device)
                        }
                    }
                }
                if ((isNearbyDevice(device))|| ((isCurrentConnected(device.name)||isCurrentSearch(device.name)))) {
                    if(!device.name.contains("DPB10")){
                        itemView.findViewById<TextView>(R.id.tv_ssid).setTextColor(ContextCompat.getColor(context, R.color.black))
                    }
                    if (isCurrentConnected(device.name)) {
                        itemView.findViewById<TextView>(R.id.tv_ssid).setTextColor(ContextCompat.getColor(context, R.color.black))
                        itemView.findViewById<ImageView>(R.id.iv_device_model).setImageResource(getProductImage(productName, isCurrentConnected(device.name)))
                    }
                    if(isCurrentSearch(device.name)){
                        if(device.name.contains("DPB10")){
                            Handler(Looper.getMainLooper()).postDelayed({
                                itemView.findViewById<ImageView>(R.id.iv_device_model).setImageResource(getProductImage(productName, isCurrentSearch(device.name)))
                                itemView.findViewById<TextView>(R.id.tv_ssid).setTextColor(ContextCompat.getColor(context, R.color.black))
                            },5000)
                        }else{
                            itemView.findViewById<TextView>(R.id.tv_ssid).setTextColor(ContextCompat.getColor(context, R.color.black))
                            itemView.findViewById<ImageView>(R.id.iv_device_model).setImageResource(getProductImage(productName, isCurrentSearch(device.name)))
                        }
                    }
                } else {
                    itemView.findViewById<ImageView>(R.id.iv_device_model).setImageResource(getProductImage(productName, isCurrentConnected(device.name)))
                    itemView.findViewById<TextView>(R.id.tv_ssid).setTextColor(ContextCompat.getColor(context, R.color.ssidTextColor))
                }
                if (AppPref.getDefaultDevice(context) == device.name) {
                    itemView.findViewById<ImageView>(R.id.iv_tag).setImageResource(R.drawable.ic_dpb_default)
                    if (!isCurrentConnected(device.name) && isNearbyDevice(device) && device.hasBluetooth && !DPBInfo.isInit && !hasClicked&&(activity as MainActivity).autoSetting) {
                        startConnect(device)
                        (activity as MainActivity).autoSetting = false
                    }
                }
                else if(searchConnect){
                    if (!isCurrentConnected(device.name) && isNearbyDevice(device) && device.hasBluetooth && !DPBInfo.isInit && !hasClicked&&(activity as MainActivity).autoSetting) {
                        val mainActivity = activity as? MainActivity
                        mainActivity?.isBroConnect = true
                        wakeDialog!!.dismiss()
                        startConnect(device)
                        (activity as MainActivity).autoSetting = false
                    }
                }
                else {
                    itemView.findViewById<ImageView>(R.id.iv_tag).setImageResource(R.drawable.ic_dpb_connected)
                }
            }
        }

        private fun getProductImage(model: String, isNearby: Boolean): Int {
            return if (isNearby) {
                when (model) {
                    ProductName.DPB20 -> R.drawable.img_default_dpb20
                    ProductName.DPB52 -> R.drawable.img_default_dpb52
                    ProductName.DPB60 -> R.drawable.img_default_dpb60
                    ProductName.DPB70 -> R.drawable.img_list_dpb70
                    ProductName.DPB10C -> R.drawable.img_list_dpb10c
                    ProductName.DPB10D -> R.drawable.img_list_dpb10c
                    ProductName.DPB40 -> R.drawable.img_default_dpb40
                    else        -> {
                        if(productModel==ProductName.DPB70){
                           R.drawable.img_list_dpb70
                        }else{
                            R.drawable.img_default_dpb30
                        }
                    }
                }
            } else {
                when (model) {
                    ProductName.DPB20 -> R.drawable.img_unconnected_dpb20
                    ProductName.DPB52 -> R.drawable.img_unconnected_dpb52
                    ProductName.DPB60 -> R.drawable.img_unconnected_dpb60
                    ProductName.DPB70 -> R.drawable.img_unconnected_dpb70
                    ProductName.DPB10C -> R.drawable.img_unconnected_dpb10c
                    ProductName.DPB10D -> R.drawable.img_unconnected_dpb10c
                    ProductName.DPB40 -> R.drawable.img_unconnected_dpb40
                    else        -> {
                        if(productModel==ProductName.DPB70){
                            R.drawable.img_unconnected_dpb70
                        }else{
                            R.drawable.img_unconnected_dpb30
                        }
                    }

                }
            }
        }
    }

    private val onItemTouchCallback: ItemTouchHelper.SimpleCallback =
        object : ItemTouchHelper.SimpleCallback(
            ItemTouchHelper.ACTION_STATE_IDLE, ItemTouchHelper.LEFT or ItemTouchHelper.RIGHT
        ) {
            override fun onMove(
                recyclerView: RecyclerView,
                viewHolder: RecyclerView.ViewHolder,
                target: RecyclerView.ViewHolder
            ): Boolean {
                return false
            }

            override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) {
                if (direction == ItemTouchHelper.LEFT || direction == ItemTouchHelper.RIGHT) {
                    if (viewHolder.adapterPosition < connectedList.size) {
                        var deviceName = connectedList[viewHolder.adapterPosition].name
                        if (!isCurrentConnected(deviceName)) {
                            askDelete(viewHolder.adapterPosition)
                        }
                    }
                    historyAdapter?.notifyDataSetChanged()
                }
            }

            /** Set left and right way could swipe. */
            override fun getMovementFlags(
                recyclerView: RecyclerView,
                viewHolder: RecyclerView.ViewHolder
            ): Int {
                val dragFlags = ItemTouchHelper.ACTION_STATE_IDLE
                val swipeFlags = ItemTouchHelper.LEFT or ItemTouchHelper.RIGHT
                return makeMovementFlags(dragFlags, swipeFlags)
            }
        }

    val usbReceiver: BroadcastReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val action = intent.action
            if (UsbManager.ACTION_USB_DEVICE_ATTACHED == action){
                DPBInfo.isConnect = true
            }else{
                DPBInfo.isConnect = false
                historyAdapter?.notifyDataSetChanged()
            }
        }
    }

    private fun askDelete(position: Int) {
        val dialog = context?.let { AlertDialog.Builder(it, R.style.AppAlertDialog) }
        dialog?.setTitle(context?.getString(R.string.ask_delete))
        dialog?.setPositiveButton(context?.getString(R.string.delete)) { _, _ ->
            removeDevice(position)
        }
        dialog?.setNegativeButton(context?.getString(R.string.cancel)) { _, _ ->
            historyAdapter?.notifyDataSetChanged()
        }
        dialog?.show()
    }

    private fun showDeviceNotFoundDialog() {
        val builder = context?.let { AlertDialog.Builder(it, R.style.AppAlertDialog) }
        deviceNotFoundDialog = builder?.create()
        deviceNotFoundDialog?.setTitle(context?.getString(R.string.device_not_found))
        deviceNotFoundDialog?.setMessage(context?.getString(R.string.device_not_found_detail))
        deviceNotFoundDialog?.setButton(
            DialogInterface.BUTTON_POSITIVE,
            context?.resources?.getString(R.string.confirm)
        ) { _, _ ->
            loadingDialog?.dismiss()
        }
        deviceNotFoundDialog?.show()
    }

    private fun showRatingDialog() {
        val fragment = RatingDialog()
        fragmentManager?.let { fm -> fragment.show(fm, "") }
    }

    private fun isTimeForRating(context: Context): Boolean {
        return (!AppPref.getAppRated(context))
    }

    private fun readOldFileList(): String? {
        var result = AppConst.EMPTY
        try {
            val fis = FileInputStream(File(context?.filesDir, "WifiWhitelist.txt"))
            if (fis != null) {
                val isr = InputStreamReader(fis)
                val br = BufferedReader(isr)
                var tmp: String?
                val sb = StringBuilder()
                while (br.readLine().also { tmp = it } != null) {
                    sb.append(tmp)
                }
                fis.close()
                result = sb.toString()
            }
        } catch (ex: Exception) { }
        return result
    }

    private fun copyOldDeviceList(list: String) {
        try {
            var deviceList = JSONObject(list)
            context?.apply {
                AppPref.setConnectedHistory(this, list)
            }
        } catch (e: Exception) {}
    }

    private fun deleteOldDeviceList() {
        try {
            if (!File(context?.filesDir, AppConst.CONNECTED_HISTORY_FILE_NAME).delete()) {
                Log.d(AppConst.TAG, "Fail to delete file")
            }
        } catch (e: Exception) {}
    }

    private fun getLatestBondedBleMacAddress(deviceName: String): String {
        context?.apply {
            var key = if (deviceName.contains(Model.DPB30)) {
                "BLE_CURRENT_BONDED_DPB30_MAC_ADDRESS"
            } else {
                "BLE_CURRENT_BONDED_DPB60A_MAC_ADDRESS"
            }
            return AppPref.getLatestBondedBleMacAddress(this, key)
        }
        return AppConst.EMPTY
    }

    @Throws(Exception::class)
    private fun isValidPassword(password: String): Boolean {
        if (password.length >= AppConst.PASSWORD_MIN_LENGTH) {
            for (element in password) {
                val asciiCode = element.code
                if (isAccept(asciiCode)) return true
            }
            return true
        } else {
            return false
        }
    }

    private fun isAccept(asciiCode: Int): Boolean {
        return asciiCode == 32 ||
                asciiCode in 48..57 ||
                asciiCode in 64..95 ||
                asciiCode in 97..122 ||
                asciiCode == 126
    }

    private fun isValidMacAddress(address: String): Boolean {
        return address.length == 17 && address != AppConst.DEFAULT_MAC_ADDRESS
    }

    private fun checkPermission(): Boolean {
        activity?.apply {
            if (SDKUtils.isOverS() && !PermissionUtils.isBLEPermissionGranted(requireActivity())) {
                (activity as MainActivity).requestBluetoothPermission.launch(
                    arrayOf(
                        Manifest.permission.BLUETOOTH_SCAN,
                        Manifest.permission.BLUETOOTH_CONNECT,
                        Manifest.permission.BLUETOOTH_ADVERTISE
                    )
                )
            } else {
                return true
            }
        }
        return false
    }

}