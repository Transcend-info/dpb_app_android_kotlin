package com.transcend.bcr.setup

import android.annotation.SuppressLint
import android.app.ProgressDialog
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PorterDuff
import android.location.LocationManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.view.*
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.core.content.res.ResourcesCompat
import androidx.navigation.fragment.findNavController
import com.transcend.bcr.CommandManager
import com.transcend.bcr.DeviceInfo
import com.transcend.bcr.R
import com.transcend.bcr.command.Command
import com.transcend.bcr.command.Firebase
import com.transcend.bcr.constant.*
import com.transcend.bcr.constant.AppConst.TAG
import com.transcend.bcr.home.BaseFragment
import com.transcend.bcr.home.DPBInfo
import com.transcend.bcr.home.MainActivity
import com.transcend.bcr.home.tmpDPBInfo
import com.transcend.bcr.preference.AppPref
import com.transcend.bcr.settings.dialog.PasswordDialog
import com.transcend.bcr.utils.VersionUtils
import org.json.JSONObject
import java.io.BufferedReader
import java.io.File
import java.io.FileInputStream
import java.io.InputStreamReader
import java.lang.Exception
import java.util.ArrayList

class BLETutorialPairFragment : BaseFragment() {
    private var progressDialog: ProgressDialog? = null
    private var activeDeviceName = ""
    private var isPairing = false
    private var productName = Model.DPB30

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        val root = inflater.inflate(R.layout.fragment_ble_tutorial_pair, container, false)
        productName = arguments?.getString(AppConst.KEY_SELECT_PRODUCT)?: Model.DPB30
        DPBInfo.name = ""
        tmpDPBInfo.name = ""
        if (productName == Model.DPB60 || productName == Model.DPB70) {
            root.findViewById<ImageView>(R.id.iv_product).setImageDrawable(ResourcesCompat.getDrawable(resources, R.drawable.img_bluetooth_connect_dpb60, null))
        }
        if(productName == Model.DPB40){
            tmpDPBInfo = DeviceInfo(Model.DPB40)
            tmpDPBInfo.productName = Model.DPB40
            root.findViewById<ImageView>(R.id.iv_product).setImageDrawable(ResourcesCompat.getDrawable(resources, R.drawable.img_bluetooth_connect_dpb40, null))

        }
        /** When user press left top button on DPB device then hear beep for pairing bluetooth,
         *  the bluetooth name of DPB device would change to DPB?0_Active right now. */
        root.findViewById<TextView>(R.id.bottom_btn).setOnClickListener {
            startPair(productName)
        }
        title = context?.resources?.getString(R.string.pairing_your_camera)?: AppConst.EMPTY
        progressDialog = ProgressDialog(context, R.style.AppAlertDialog)
        progressDialog?.setMessage(context?.getString(R.string.connecting_device))

        return root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        startScanNearbyDevices()
    }

    override fun onCreateOptionsMenu(menu: Menu, inflater: MenuInflater) {
        menu.clear()
        inflater.inflate(R.menu.menu_help, menu)
        menu.findItem(R.id.action_help).icon?.setColorFilter(Color.WHITE, PorterDuff.Mode.SRC_IN)
        super.onCreateOptionsMenu(menu, inflater)
    }

    override fun onBackPressed() {
        var product = arguments?.getString(AppConst.KEY_SELECT_PRODUCT)
        var bundle = Bundle()
        bundle.putString(AppConst.KEY_SELECT_PRODUCT, product)
        findNavController().navigate(R.id.nav_tutorial_ble_on, bundle)
    }

    override fun onBluetoothReady() {
        Log.d(TAG, "onBluetoothReady")
        startPairDPB()
    }

    override fun onBluetoothDisabled() {
        super.onBluetoothDisabled()
        progressDialog?.dismiss()
    }

    override fun onBluetoothConnected() {
        progressDialog?.dismiss()
        when (DPBInfo.productName) {
            Model.DPB30, Model.DPB70 -> {
                getFwVersion()
            }
            Model.DPB40 -> {
                getSecurity()
            }
            else -> {
                var bundle = Bundle()
                bundle.putString(AppConst.KEY_PRODUCT_NAME, DPBInfo.productName)
                findNavController().navigate(R.id.action_global_to_home,bundle)
            }
        }
    }

    @SuppressLint("SuspiciousIndentation")
    private fun getFwVersion() {
        CommandManager.execute(Command.FIRMWARE_VERSION) { value, status ->
            if (status == State.SUCCESS) {
                if (value.contains(".")) {
                    DPBInfo.fwVersion = value
                    CommandManager.execute(Command.PID) { pid, statusPid ->
                        if (statusPid == State.SUCCESS) {
                            if(isSupportSecurity(pid)){
                                getSecurity2()
                            }else{
                                gotoBleHome()
                            }
                        }else{
                            gotoBleHome()
                        }
                    }
                }
            }
        }
    }

    var errorPassword = false
    private fun getSecurity(){
        if(productName == Model.DPB40){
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
                    } catch (e: Exception) {
                        Log.d(AppConst.TAG, "e: "+e)
                    }
                }
            }
        }else{
            gotoBleHome()
        }
    }

    private fun getSecurity2(){
        CommandManager.execute(Command.LOCK) { value, status ->
            if (status == State.SUCCESS) {
                try {
                    if(value== BLEConst.LOCK){
                        showPasswordDialog(errorPassword)
                    }else{
                        gotoBleHome()
                    }
                    Log.d(AppConst.TAG, "Lock: $value")
                } catch (e: Exception) {
                    Log.d(AppConst.TAG, "e: "+e)
                }
            }
        }
    }

    private fun logEvent(result:Boolean){
        val bundle = Bundle()
        bundle.putBoolean(Firebase.KEY_SECURITY_STATE, result)
        Firebase.logEvent(requireContext(), Firebase.EVENT_SECURITY, bundle)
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
        var dialog = object: PasswordDialog(requireContext(),state) {
            override fun onApply(result: String) {
                setSecurity(result)
                errorPassword = true
            }
        }
        dialog.show()
    }

    fun setSecurity(password: String) {
        if(productName == Model.DPB40){
            writefc0d(password)
        }else{
            CommandManager.execute(Command.LOCK, password) { _, status ->
                if (status == State.SUCCESS) {
                    Handler(Looper.getMainLooper()).postDelayed({
                        if(productName == Model.DPB40){
                            getSecurity()
                        }else{
                            getSecurity2()
                        }
                        Log.d(AppConst.TAG, "Lock: $status")
                    },1000)
                } else {

                    // todo: fail message
                }
            }
        }

    }

    private fun isSupportSecurity(pid:String):Boolean{
        return when (pid) {
            "5033" -> {
                VersionUtils.numberOf(DPBInfo.fwVersion) >= VersionUtils.numberOf("1.6.1")
            }
            "5060" -> {
                VersionUtils.numberOf(DPBInfo.fwVersion) >= VersionUtils.numberOf("1.4.1")
            }
            else -> false
        }
    }

    override fun onDisconnected() {
        super.onDisconnected()
        progressDialog?.dismiss()
    }
//    private var connectedList = ArrayList<DeviceInfo>()
    override fun onfastPairScanResult(result: String) {
    var deviceNameList = result.replace("[", "").replace("]", "")
    if (!isPairing) {
        var deviceNames = deviceNameList.split(",")
        if (deviceNames.isNotEmpty()) {
            try {
                for (i in 0..deviceNames.size) {
                    var deviceName = deviceNames[i]
                    if (deviceName != null && deviceName != DPBInfo.name
                        && !deviceName.contains(AppConst.ACTIVE_DEVICE_POSTFIX)
                        && deviceName.length >= 6) { // Length of DPB device name as least 6
                        gotoFastPair(deviceNames[0])
                        break
                    }
                }
            } catch (e: Exception) {}
        }
    }
    }
//    override fun onBleScanResult(result: String) {
////        connectedList = getDeviceHistory()
//        var deviceNameList = result.replace("[", "").replace("]", "")
//        if (!isPairing) {
//            var deviceNames = deviceNameList.split(",")
//            if (deviceNames.isNotEmpty()) {
//                try {
//                    for (i in 0..deviceNames.size) {
//                        var deviceName = deviceNames[i]
//                        if (deviceName != null && deviceName != DPBInfo.name
//                            && !deviceName.contains(AppConst.ACTIVE_DEVICE_POSTFIX)
//                            && deviceName.length >= 6) { // Length of DPB device name as least 6
//                            gotoFastPair(deviceNames[0])
//                            break
//                        }
//                    }
//                } catch (e: Exception) {}
//            }
//        }
//    }
    private fun copyOldDeviceList(list: String) {
        try {
            var deviceList = JSONObject(list)
            context?.apply {
                AppPref.setConnectedHistory(this, list)
            }
        } catch (e: Exception) {}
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
                    val model = key.substring(0, key.indexOf("/"))
                    var info = DeviceInfo(model)
                    info.name = deviceObj.getString(AppConst.TAG_DPB_WIFI_SSID)
                    try {
                        info.pid = deviceObj.getString(AppConst.TAG_DPB_PID)
                    } catch (e: Exception) {}
                    if(!model.contains("DPB10")) {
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
    private fun deleteOldDeviceList() {
        try {
            if (!File(context?.filesDir, AppConst.CONNECTED_HISTORY_FILE_NAME).delete()) {
                Log.d(AppConst.TAG, "Fail to delete file")
            }
        } catch (e: Exception) {}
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
    private fun isValidMacAddress(address: String): Boolean {
        return address.length == 17 && address != AppConst.DEFAULT_MAC_ADDRESS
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
                if (isAccept(asciiCode)) return false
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

    private fun isBluetoothReady(): Boolean {
        return (activity as MainActivity).isBluetoothReady() == true
    }

    private fun startPair(product: String) {
        if (!isGPSEnabled()) {
            showAskGpsEnableDialog()
        } else {
            isPairing = true
            progressDialog?.show()
            activeDeviceName = product + AppConst.ACTIVE_DEVICE_POSTFIX
            if (isBluetoothReady()) {
                onBluetoothReady()
            } else {
                setupBluetooth()
            }
            android.os.Handler(Looper.getMainLooper()).postDelayed(kotlinx.coroutines.Runnable {
                if (activity?.isFinishing == false) { progressDialog?.dismiss() }
            }, Time.TIMEOUT_BLUETOOTH_SCAN)
        }
        Firebase.addInfo(Firebase.KEY_FIRST_CONNECT, "1")
    }

    private fun startScanNearbyDevices() {
        (activity as MainActivity).startScanNearbyDevices(Time.DURATION_FAST_PAIR_SCAN)
    }

    private fun isGPSEnabled(): Boolean {
        val locationManager = context?.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        return locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)
    }

    private fun showAskGpsEnableDialog() {
        val askDeleteDialog = context?.let {
            AlertDialog.Builder(it, R.style.AppAlertDialog) }
        askDeleteDialog?.setTitle(R.string.for_search_around_device_request_location_permission)
        askDeleteDialog?.setPositiveButton(this?.getString(R.string.ok)
        ) { _, _ ->
            try {
                var intent = Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
                startActivity(intent)
            } catch (e: Exception) {}
        }
        askDeleteDialog?.show()
    }

    private fun gotoFastPair(deviceName: String) {
        var bundle = Bundle()
        bundle.putString(AppConst.KEY_SELECT_PRODUCT, productName)
        bundle.putString(AppConst.KEY_DEVICE_NAME, deviceName)
        val fragment = FastPairFragment()
        fragment.arguments = bundle
        fragmentManager?.let { fm -> fragment.show(fm, "") }
        isPairing = true
    }
}