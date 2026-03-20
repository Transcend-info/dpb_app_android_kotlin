package com.transcend.bcr.home

import android.Manifest
import android.annotation.SuppressLint
import android.app.*
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.RenderEffect
import android.graphics.Shader
import android.graphics.drawable.ColorDrawable
import android.hardware.usb.*
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.*
import android.os.storage.StorageManager
import android.provider.DocumentsContract
import android.provider.Settings
import android.text.Html
import android.text.format.Formatter
import android.util.Log
import android.view.Gravity
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.core.view.GravityCompat
import androidx.drawerlayout.widget.DrawerLayout
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import androidx.navigation.NavController
import androidx.navigation.findNavController
import androidx.navigation.fragment.findNavController
import androidx.navigation.ui.AppBarConfiguration
import androidx.navigation.ui.setupActionBarWithNavController
import androidx.navigation.ui.setupWithNavController
//import com.github.mjdev.libaums.BuildConfig
//import com.github.mjdev.libaums.UsbMassStorageDevice
import com.transcend.bcr.usb.UsbMassStorageDevice

import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.wearable.CapabilityClient
import com.google.android.gms.wearable.DataClient
import com.google.android.gms.wearable.Wearable
import com.google.android.material.navigation.NavigationView
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.UpdateAvailability
import com.google.android.play.core.review.ReviewManagerFactory
import com.transcend.bcr.DeviceInfo
import com.transcend.bcr.R
import com.transcend.bcr.command.Firebase
import com.transcend.bcr.constant.*
import com.transcend.bcr.home.dialog.WearOsIntroDialog
import com.transcend.bcr.preference.AppPref
import com.transcend.bcr.preference.AppPref.isFullStorage
import com.transcend.bcr.setup.FastPairFragment
import com.transcend.bcr.utils.*
import com.transcend.bcr.utils.UsbUtils.uuid
import com.transcend.bcr.view.Toast
import com.transcend.bcr.view.WifiPasswordDialog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.File
import java.io.FileNotFoundException
import java.io.InputStreamReader
import java.lang.Process
import java.lang.reflect.InvocationTargetException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.ArrayList
import com.google.android.gms.common.api.CommonStatusCodes
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updateLayoutParams
import androidx.core.view.updatePadding
import com.google.android.material.appbar.AppBarLayout
import androidx.appcompat.widget.Toolbar
import androidx.core.content.res.ResourcesCompat
import androidx.lifecycle.Observer
import androidx.navigation.fragment.NavHostFragment



var DPBInfo = DeviceInfo(AppConst.EMPTY)
var tmpDPBInfo = DeviceInfo(AppConst.EMPTY)

class MainActivity : AppCompatActivity(){
    var toolbarTitle: TextView? = null
    var menu: Menu? = null
    var toolbar: Toolbar? = null
    private var eventReceiver: BroadcastReceiver? = null
    private var appBarConfiguration: AppBarConfiguration? = null
    private var navController: NavController? = null
    private var viewModel: MainViewModel? = null
    private var navView: NavigationView? = null
    private var drawerLayout: DrawerLayout? = null
    private var progressDialog: ProgressDialog? = null
    private var saveFileDialog: ProgressDialog? = null
    private var passwordDialog: WifiPasswordDialog? = null
    private var gotoSettings = false
    private var isCharging = false
    private var battery = 100
    private var queuedActionId = 0
    var statusBarBackground: View? = null

    var autoSetting = true
    var DPB40GoSetting  = false
    var usb_tree_permission_Launcher: ActivityResultLauncher<Intent>? = null
    var usb_timer_permission_Launcher: ActivityResultLauncher<Intent>? = null
    private lateinit var dataClient: DataClient

    private val openWifiSettings =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            getViewModel()?.setLastConnectTime()
        }

    private val openBleSettings =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {}

    val requestLocationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    val requestBluetoothPermission =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {}

    val requestStoragePermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) onWritePermissionGranted()
        }

    private val REQUEST_CODE_APP_UPDATE = 0
    private val appUpdateManager by lazy { AppUpdateManagerFactory.create(this) }

    private var countDownTimer = kotlinx.coroutines.Runnable {
        progressDialog?.setCancelable(true)
    }

    @RequiresApi(Build.VERSION_CODES.R)
    @SuppressLint("SuspiciousIndentation")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        viewModel = ViewModelProvider(this)[MainViewModel::class.java]
        setContentView(R.layout.activity_main)
        setSupportActionBar(findViewById(R.id.toolbar))
        toolbarTitle = findViewById(R.id.toolbarTitle)

        navView = findViewById(R.id.nav_view)
        drawerLayout = findViewById(R.id.drawer_layout)
        setUpNavController(findViewById(R.id.drawer_layout))

        supportActionBar?.setDisplayShowTitleEnabled(false)
        statusBarBackground = findViewById<View>(R.id.statusBarBackground)

        observeUIData()
        showDpbLocationOption()
        checkAppUpdate()
        Firebase.init(this)
        Firebase.recordLocalLanguage()
        isNTFS()
        val filter = IntentFilter()
        filter.addAction(UsbUtils.ACTION_USB_PERMISSION)
        filter.addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED)
        filter.addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
        filter.addAction(UsbManager.EXTRA_PERMISSION_GRANTED)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(usbReceiver, filter, RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(usbReceiver, filter)
        }
        usb_timer_permission_Launcher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == RESULT_OK) {
                if (result.data != null && result.data!!.data != null) {    //快速取得的路徑必是最外層資料夾
                    val uriTree = result.data!!.data
                        contentResolver.takePersistableUriPermission(uriTree!!, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
                        try {
                            val text: String = Constant.PhoneName + ", Android SDK " + Build.VERSION.SDK_INT
                            AppPref.setOTGKey(this, UsbUtils.usbDevice?.getSerialNumber(), uriTree.toString())

                        } catch (e: SecurityException) {
                        }

                }  //沒有成功return才會到這行
            } else {

            }
        }

        if (isLocationPermissionGranted()&&isBluetoothPermissionGranted()) {
            val sharedPrefs = getSharedPreferences("prefs", Context.MODE_PRIVATE)
            val alreadyShown = sharedPrefs.getBoolean("wear_intro_shown", false)
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val connected = isWearConnected(this@MainActivity)
                    withContext(Dispatchers.Main) {
                        if (connected) {
                            if(!alreadyShown){
                                WearOsIntroDialog().show(supportFragmentManager, "wear_intro")
                                sharedPrefs.edit().putBoolean("wear_intro_shown", true).apply()
                            }
                        }
                    }
                } catch (e: Exception) {
                    Log.e("WearCheck", "Error checking wear connection", e)
                }

            }
        }
        resetSystemBar()

    }
    private fun isLocationPermissionGranted(): Boolean {
        val context = this
        return ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun isBluetoothPermissionGranted(): Boolean {
        val context = this
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                context, Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }
    var uuid: String = ""
    @SuppressLint("SuspiciousIndentation")
    fun isNTFS(){
        var p: Process?
        val listMount = ArrayList<String>()
            try {
                p = Runtime.getRuntime().exec("mount")
                val in2 = BufferedReader(InputStreamReader(p.inputStream))
                var line: String
                while (in2.readLine().also { line = it } != null) {
                    listMount.add(line)
                    if (line.contains("media_rw")&&!line.contains("sdcard")) {
                        uuid = line.split("media_rw","type")[1].replace("/","").trim()
                        AppPref.setuuid(this, uuid)
                    }
                }
            } catch (e: java.lang.Exception) {
                // manage exception
            }

       UsbUtils.uuid = uuid
    }

    override fun onStart() {
        super.onStart()
        registerReceiver()
    }

    override fun onResume() {
        super.onResume()

        val devices = UsbMassStorageDevice.getMassStorageDevices(this)
        if (devices.isNotEmpty() && devices[0].usbDevice.productName.toString().contains("DPB10")&& DPBInfo.isConnect) {
            if(devices[0].usbDevice.productName.toString().contains("DPB10C")){
                DPBInfo = DeviceInfo("DPB5013")
                DPBInfo.name = "DPB10C"
                DPBInfo.pid =  Integer.toHexString(devices[0].usbDevice.productId)
            }else if(devices[0].usbDevice.productName.toString().contains("DPB10D")){
                DPBInfo = DeviceInfo("DPB5014")
                DPBInfo.name = "DPB10D"
                DPBInfo.pid =  Integer.toHexString(devices[0].usbDevice.productId)
            }

        }

        updateDrawer()
        if (gotoSettings) {
            if(DPBInfo.name.contains("DPB10")){
                navController?.navigate(R.id.nav_home_scsi)
            }else if(DPBInfo.hasBluetooth) {
                navController?.navigate(R.id.nav_home_ble)
            } else{
                navController?.navigate(R.id.nav_home_wifi)
            }
            gotoSettings = false
        }
        getViewModel()?.statusBarColorRes?.observe(this, Observer { colorRes ->
            Log.d("MainActivity", "statusBarColorRes: $colorRes")
            statusBarBackground?.setBackgroundColor(
                ResourcesCompat.getColor(resources, colorRes, null)
            )
        })

    }

    override fun onPause() {
        super.onPause()
        passwordDialog?.dismiss()
        addLog(TAG.EVENT, "Activity onPause")
    }

    override fun onStop() {
        super.onStop()
        unregisterReceiver()
        setLastLocation()
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (this.resources.getResourceEntryName(item.itemId) == "home") {
            if (drawerLayout?.isDrawerOpen(GravityCompat.START) == true) {
                drawerLayout?.closeDrawer(GravityCompat.START)
            } else {
                if (getCurPageID() == R.id.nav_eula || getCurPageID() == R.id.nav_open_source
                    || getCurPageID() == R.id.nav_wifi_list) {

                } else {
                    drawerLayout?.openDrawer(GravityCompat.START)
                }
            }
        }
        return super.onOptionsItemSelected(item)
    }

    private fun observeUIData() {
        progressDialog = ProgressDialog(this, R.style.AppAlertDialog)

        getViewModel()?.isLoading?.observe(this) { isLoading ->
            if (isLoading) {
                showLoadingDialog()
                progressDialog?.setMessage(resources.getString(R.string.please_wait))
            } else {
                dismissLoadingDialog()
            }
        }

        getViewModel()?.recordStatus?.observe(this) {
            progressDialog?.setMessage(it)
        }

        saveFileDialog = ProgressDialog(this, R.style.AppAlertDialog)
        saveFileDialog?.setMessage(resources.getString(R.string.saving_file))
        getViewModel()?.isSavingFile?.observe(this, { isSavingFile ->
            if (isSavingFile) {
                saveFileDialog?.show()
            } else {
                saveFileDialog?.dismiss()
            }
        })

        passwordDialog = object: WifiPasswordDialog(this) {
            @RequiresApi(Build.VERSION_CODES.R)
            override fun onApply(wifi: WifiSsidPass) {
                connectDPB(wifi.ssid, wifi.pass)
                DPBInfo.password = wifi.pass
                updatePassword(DPBInfo)
            }

            override fun onCancel() {
                DPBInfo.isFullStorageOpenBrowser = false
            }

        }

        getViewModel()?.wrongPassword?.observe(this, { wrongPassword ->
            if (wrongPassword) {
                dismissLoadingDialog()
                if (!gotoSettings) {
                    passwordDialog?.show(WifiPasswordDialog.WifiSsidPass(DPBInfo.name, AppConst.EMPTY))
                }
            } else {
                passwordDialog?.dismiss()
            }
        })

        getViewModel()?.DPB40GoSetting?.observe(this) { isLoading ->
            this.DPB40GoSetting = isLoading
        }
    }

    @RequiresApi(Build.VERSION_CODES.R)
    private fun updatePassword(deviceInfo: DeviceInfo) {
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
        newDeviceObj.put(AppConst.TAG_LAST_CONNECT_TIME, System.currentTimeMillis().toString())
        newDeviceObj.put(AppConst.TAG_EPO_UPGRADE_TIME, getEpoState())
        val key = "${deviceInfo.model}/${deviceInfo.name}"
        deviceList.put(key, newDeviceObj)
        if (deviceInfo.name != AppConst.EMPTY) {
            AppPref.setConnectedHistory(this, deviceList.toString())
        }
    }
    @RequiresApi(Build.VERSION_CODES.R)
    private fun getEpoState():Long {
        this.apply {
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
    private fun resetSystemBar() {
        supportActionBar?.show()

        WindowCompat.setDecorFitsSystemWindows(window, false)
        val coordinatorLayout = findViewById<AppBarLayout>(R.id.appBarLayout)
        val fragmentContainerView = findViewById<View>(R.id.nav_host_fragment)
        ViewCompat.setOnApplyWindowInsetsListener(coordinatorLayout) { view, insets ->
            val statusBarsInsets = insets.getInsets(WindowInsetsCompat.Type.statusBars())
            val systemBarsInsets = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            statusBarBackground?.updateLayoutParams {
                height = statusBarsInsets.top
            }
            view.setPadding(
                statusBarsInsets.left,
                statusBarsInsets.top,
                statusBarsInsets.right,
                statusBarsInsets.bottom
            )
            fragmentContainerView.updatePadding(bottom = systemBarsInsets.bottom)
            insets // 或回傳 insets，視需求
        }
    }

    suspend fun isWearConnected(context: Context): Boolean {
        val availability = GoogleApiAvailability.getInstance()
        val resultCode = availability.isGooglePlayServicesAvailable(context)
        if (resultCode != ConnectionResult.SUCCESS) {
            return false
        }

        return try {
            val nodes = Wearable.getNodeClient(context).connectedNodes.await()
            if(nodes.isNotEmpty()){
                this.let { Firebase.setUserProperty(it, Firebase.WEAR_DEVICE, nodes[0].displayName) }
                Firebase.logInfo(Firebase.WEAR_DEVICE,nodes[0].displayName)
            }
            nodes.isNotEmpty()
        } catch (e: ApiException) {
            if (e.statusCode == CommonStatusCodes.API_NOT_CONNECTED) {
                Log.w("WearCheck", "Wearable API not available on this device.")
            } else {
                Log.e("WearCheck", "Unexpected ApiException: $e")
            }
            false
        } catch (e: Exception) {
            Log.e("WearCheck", "Unexpected error: $e")
            false
        }
    }
    private fun setUpNavController(drawerLayout: DrawerLayout) {
        val navHostFragment = supportFragmentManager.findFragmentById(R.id.nav_host_fragment) as NavHostFragment
        navController = navHostFragment.navController
        appBarConfiguration = AppBarConfiguration(getTopLevelID(), drawerLayout)
        if (navController != null && appBarConfiguration != null) {
            setupActionBarWithNavController(navController!!, appBarConfiguration!!)
            navView?.setupWithNavController(navController!!)
            navView?.setNavigationItemSelectedListener {
                drawerLayout?.closeDrawer(GravityCompat.START)
                clearQueuedAction()
                when (it.itemId) {
                    R.id.nav_history -> {
                        if (isConnected()) {
                            if(DPBInfo.name.contains("DPB10")){
                                navController?.navigate(R.id.nav_home_scsi)
                            } else if (DPBInfo.hasBluetooth) {
                                navController?.navigate(R.id.nav_home_ble)
                            } else {
                                navController?.navigate(R.id.nav_home_wifi)
                            }
                        } else {
                            dismissLoadingDialog()
                            passwordDialog?.dismiss()
                            navController?.navigate(R.id.nav_history)
                        }
                    }
                    R.id.nav_liveview, R.id.nav_browser -> {
                        if(DPBInfo.name.contains("DPB10")){
                            navController?.navigate(R.id.nav_dpb10)
                        }else if (isWifiConnected()) {
                            if(DPBInfo.isFullStorage){
                                showAutoShutdownDialog()
                            }else{
                                if (!DPBInfo.hasBluetooth && isFullStorage(this) && it.itemId == R.id.nav_liveview) {
                                    showLiveViewDisabledDialog()
                                } else {
                                    if (it.itemId == R.id.nav_liveview && needDisableMobileNetwork()) {
                                        showTurnOffCellularDialog()
                                    } else {
                                        if (it.itemId == R.id.nav_liveview) {
                                            if (AppPref.isLiveviewAlwaysLandscape(this)) {
                                                navController?.navigate(R.id.nav_landliveview)
                                            } else {
                                                navController?.navigate(it.itemId)
                                            }
                                        } else {
                                            navController?.navigate(it.itemId)
                                        }
                                    }
                                }
                            }
                        } else {
                            if(DPBInfo.isFullStorage){
                                showAutoShutdownDialog()
                            }else{
                                if (isReadyForOpeningWifi()) {
                                    addQueuedAction(it.itemId)
                                    openDPBWifi()
                                } else {
                                    showLowBatteryDialog()
                                }
                            }
                        }
                    }
                    R.id.nav_settings -> {
                        if(!DPBInfo.isFullStorage){
                            navController?.navigate(it.itemId)
                            gotoSettings = false
                        }else{
                            showAutoShutdownDialog()
                        }
                    }
                    else -> {
                        navController?.navigate(it.itemId)
                        gotoSettings = false
                    }
                }
                true
            }
        }
        navController?.addOnDestinationChangedListener { _, destination, _ ->
            onDestinationChanged(destination.id)
        }
    }
    fun showAutoShutdownDialog() {
        val dialog = this.let { AlertDialog.Builder(it, R.style.AppAlertDialog) }
        val customTitle = TextView(this).apply {
            text = context?.getString(R.string.title_memory_is_exhausted_auto_shutdown)
            gravity = Gravity.CENTER
            textAlignment = View.TEXT_ALIGNMENT_CENTER
            textSize = 20f
            setTextColor(ContextCompat.getColor(this@MainActivity, R.color.black))
            setPadding(16, 16, 16, 16) // 設置間距
        }
        dialog?.setCustomTitle(customTitle)
        dialog?.setMessage(this.getString(R.string.msg_memory_is_exhausted_auto_shutdown))
        dialog?.setPositiveButton(this.getString(R.string.confirm)){ _, _ -> }
        val alertDialog = dialog?.create()
        alertDialog?.show()
        alertDialog?.findViewById<TextView>(android.R.id.message)?.apply {
            gravity = Gravity.CENTER
            textAlignment = View.TEXT_ALIGNMENT_CENTER
        }
    }
    private fun getTopFragment(): Fragment?{
        try{
            val fragment = this.supportFragmentManager.findFragmentById(R.id.container)
            for (f in fragment?.childFragmentManager?.fragments!!){
                if (f.isVisible)
                    return f
            }
        } catch (e : Exception){
            e.printStackTrace()
        }
        return null
    }
    fun updateDrawer() {
        if (isConnected()) {
            if(DPBInfo.model!=Model.DPB10C&&DPBInfo.model!=Model.DPB10D){
                navView?.menu?.findItem(R.id.nav_browser)?.isVisible = true
            }
            if(DPBInfo.model!=Model.DPB10C&&DPBInfo.model!=Model.DPB10D){
                navView?.menu?.findItem(R.id.nav_settings)?.isVisible = true
            }else{
                if(UsbUtils.isUsbInitialized()){
                    navView?.menu?.findItem(R.id.nav_settings)?.isVisible = true
                }
            }
            navView?.menu?.findItem(R.id.nav_liveview)?.isVisible = !DPBInfo.name.contains("DPB10")
            navView?.menu?.findItem(R.id.nav_download)?.isVisible = true
        } else {
            setOfflineMode()
        }
    }

    fun waitMSDC(state:Boolean) {
        navView?.menu?.findItem(R.id.nav_browser)?.isVisible = !state
    }

    fun updateDrawer(id: Int) {
        navView?.setCheckedItem(id)
    }

    private fun setOfflineMode() {
        navView?.menu?.findItem(R.id.nav_liveview)?.isVisible = false
        navView?.menu?.findItem(R.id.nav_browser)?.isVisible = false
        navView?.menu?.findItem(R.id.nav_settings)?.isVisible = false
    }

    private fun getTopLevelID(): Set<Int> {
        return setOf(
            R.id.nav_product_list,
            R.id.nav_history,
            R.id.nav_home_ble,
            R.id.nav_home_wifi,
            R.id.nav_home_scsi,
            R.id.nav_tutorial_wifi_on,
            R.id.nav_tutorial_wifi_pair,
            R.id.nav_tutorial_ble_on,
            R.id.nav_tutorial_ble_pair,
            R.id.nav_liveview,
            R.id.nav_browser,
            R.id.nav_download,
            R.id.nav_dpb10,
            R.id.nav_settings,
            R.id.nav_help,
            R.id.nav_feedback,
            R.id.nav_about,
            R.id.nav_dpb_list
        )
    }

    private fun onDestinationChanged(id: Int) {
        getViewModel()?.onDestinationChanged(id)
    }

    private fun getViewModel(): MainViewModel? {
        return viewModel
    }

    private fun isConnected() : Boolean {
        return DPBInfo.model != AppConst.EMPTY
    }

    private fun isWifiConnected() : Boolean {
        return if (DPBInfo.model != AppConst.EMPTY) {
            val manager = this.applicationContext.getSystemService(WIFI_SERVICE) as WifiManager
            val wifiInfo = manager.connectionInfo
            wifiInfo.ssid.replace("\"", "") == DPBInfo.name
        } else {
            false
        }
    }

    fun setToolbarTitle(title: String) {
        toolbarTitle?.text = title
    }

    fun hideDropdownUI() {
        toolbarTitle?.visibility = View.VISIBLE
    }

    fun getCurPageID(): Int? {
        return (navController as NavController).currentDestination?.id
    }

    fun setupSocket() {
        getViewModel()?.setupSocket()
    }

    fun setupBluetooth() {
        getViewModel()?.setupBluetooth()
    }

    fun startPairDPB() {
        if (isBleEnabled() == false) {
            enableBLE()
        }
        getViewModel()?.startPairDPB()
    }
    fun startBroDPB() {
        getViewModel()?.bro()
    }
    var isBroConnect = false


    fun startScanNearbyDevices(timeMillis: Long) {
        getViewModel()?.startScanNearbyDevices(timeMillis)
    }

    fun connectDPB(target: String, password: String = AppConst.EMPTY): Boolean {
        return if (SDKUtils.isOverQ()) {
            return if (isWifiEnabled() == false && password != AppConst.EMPTY) {
                try {
                    /** Enable Wi-Fi first */
                    startActivity(Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY))
                } catch (e: Exception) {}
                false
            } else {
                getViewModel()?.connectDPB(target, password)?: false
            }
        } else {
            /** SDK < Q */
            if (password == AppConst.EMPTY) {
                /** Bluetooth connection */
                getViewModel()?.connectDPB(target, password)?: false
            } else {
                /** Wi-Fi connection */
                gotoSettings = true
                showHintNotification(target)
                gotoSystemWifiSetting()
                true
            }
        }
    }

    fun gotoSystemWifiSetting() {
        if (getViewModel()?.hasConnectAttempt(Time.INTERVAL_MIN_DIRECT_TO_SETTING) == true) { return }
        try {
            passwordDialog?.dismiss()
            val intent = Intent(WifiManager.ACTION_PICK_WIFI_NETWORK).apply {
                putExtra("extra_prefs_show_button_bar", true)
                putExtra("extra_prefs_set_next_text",resources.getString(R.string.next)?: "Next")
                putExtra("extra_prefs_set_back_text", AppConst.EMPTY)
                putExtra("wifi_enable_next_on_connect", true)
            }
            openWifiSettings.launch(intent)
            addLog(TAG.PAGE, "System WiFi page")
        } catch (e: Exception) {
            /** Intent not found*/
            if (SDKUtils.isOverQ()) {
                AppPref.setAlwaysDirectToWiFiSettings(this, false)
            } else {
                toastStatus(R.string.connect_from_system_wifi_setting)
            }
        }
    }

    fun gotoSystemBleSetting() {
        try {
            openBleSettings.launch(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
        } catch (e: Exception) { }
    }

    private fun isWifiEnabled(): Boolean? {
        return getViewModel()?.isWifiEnabled()
    }

    private fun isBleEnabled(): Boolean? {
        return getViewModel()?.isBleEnabled()
    }

    fun isBluetoothReady(): Boolean? {
        return getViewModel()?.isBluetoothReady()
    }

    private fun enableBLE() {
        getViewModel()?.enableBLE()
    }

    private fun openDPBWifi() {
        getViewModel()?.openDPBWifi()
    }

    fun popDisableVPNDialog() {
        if (NetworkUtils.hasVPN()) {
            //getViewModel()?.addLog(STATUS, "Has VPN")
            val dialog = this.let { AlertDialog.Builder(it, R.style.AppAlertDialog) }
            dialog?.setTitle(this.getString(R.string.vpn_warning))
            dialog?.setPositiveButton(this.getString(R.string.confirm)) { _, _ ->
                if (!DPBInfo.hasBluetooth) {
                    navController?.navigate(R.id.nav_history)
                }
            }
            dialog?.show()
            this.let { Firebase.setUserProperty(it, Firebase.PROPERTY_HAS_VPN, "True") }
            getViewModel()?.hasConnectedWifi = false
        }
    }

    private fun showLiveViewDisabledDialog() {
        val dialog = this.let { AlertDialog.Builder(it, R.style.AppAlertDialog) }
        dialog?.setTitle(this.getString(R.string.title_memory_is_exhausted_no_liveview))
        dialog?.setMessage(this.getString(R.string.msg_memory_is_exhausted_no_liveview))
        dialog?.setPositiveButton(this.getString(R.string.confirm)) { _, _ -> }
        dialog?.show()
    }

    fun showHintNotification(ssid: String?) {
        val NOTIFICATION_ID = 1
        val pattern = longArrayOf(400, 500) // {vibrate, sleep}
        val builder = if (SDKUtils.isBelowO()) {
            NotificationCompat.Builder(this)
        } else {
            this?.let { NotificationCompat.Builder(it, "channel_wifi") }
        }
        builder?.setContentTitle(
            this?.resources?.getString(R.string.msg_please_connect_to_wifi_ssid)
        )

        val icon = BitmapFactory.decodeResource(
            this?.resources,
            R.mipmap.ic_launcher
        )
        builder?.setLargeIcon(icon)
        builder?.setSmallIcon(R.drawable.ic_home_cam_white)

        val content = Html.fromHtml(
            this?.resources?.getString(R.string.ssid) + AppConst.COLON + AppConst.SPACE + "<b>" + ssid.toString() + "</b>"
        )
        builder?.setContentText(content)
        builder?.setStyle(NotificationCompat.BigTextStyle().bigText(content))
        builder?.setVibrate(pattern)
        builder?.priority = Notification.PRIORITY_HIGH
        val notificationManager = this?.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (!SDKUtils.isBelowO()) {
            val channel = NotificationChannel(
                "channel_wifi",
                "MyChannel",
                NotificationManager.IMPORTANCE_HIGH
            )
            notificationManager.createNotificationChannel(channel)
        }
        notificationManager.notify(NOTIFICATION_ID, builder?.build())
    }

    fun isConnectedFromSystem(): Boolean {
        return gotoSettings
    }

    fun onModeChange(status: String) {
        getViewModel()?.onModeChange(status)
    }

    fun startUpdateLocation() {
        getViewModel()?.startUpdateLocation()
    }

    fun updateLocationForConnect() {
        getViewModel()?.updateLocationForConnect()
    }

    fun stopUpdateLocation() {
        getViewModel()?.stopUpdateLocation()
    }

    fun addLog(tag: String, msg: String) {
        getViewModel()?.addLog(tag, msg)
    }

    fun writeLog() {
        getViewModel()?.writeLog()
    }

    suspend fun getLog(): String {
        return getViewModel()?.getLog()?: AppConst.EMPTY
    }

    fun lockDrawer() {
        drawerLayout?.setDrawerLockMode(DrawerLayout.LOCK_MODE_LOCKED_CLOSED)
    }

    fun unlockDrawer() {
        drawerLayout?.setDrawerLockMode(DrawerLayout.LOCK_MODE_UNLOCKED)
    }

    fun share(path: String) {
        getViewModel()?.share(this, path)
    }

    private fun onWifiConnected() {
        updateDrawer()
        doQueuedAction()
    }

    private fun onDisconnected() {
        updateDrawer()
        addLog(TAG.EVENT, "Bluetooth disconnected")
    }

    private fun onWritePermissionGranted() {
        getViewModel()?.onWritePermissionGranted()
    }
    var usbState = UsbManager.ACTION_USB_DEVICE_DETACHED
    val usbReceiver: BroadcastReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val action = intent.action
            if (UsbManager.ACTION_USB_DEVICE_DETACHED == action){
                if(!DPBInfo.isMSDC){
                    usbState=action
                    DPBInfo.isConnect = false
                    Handler(Looper.getMainLooper()).postDelayed({
                        if(usbState==UsbManager.ACTION_USB_DEVICE_DETACHED){
                            navController?.navigate(R.id.nav_history)
                        }
                    }, 6000)
                    if(DPBInfo.model==Model.DPB10C||DPBInfo.model==Model.DPB10D){
                        DPBInfo = DeviceInfo(AppConst.EMPTY)
                        UsbUtils.storage = ""
                        UsbUtils.size = 0.0
                        UsbUtils.needClearDirtyBit = true
                    }
                    updateDrawer()
                }
            } else if (UsbManager.ACTION_USB_DEVICE_ATTACHED == action){
                usbState=action
                val devices = UsbMassStorageDevice.getMassStorageDevices(context)
                if (devices.isNotEmpty() && devices[0].usbDevice.productName.toString().contains("10C")) {
                    DPBInfo = DeviceInfo("DPB5013")
                    DPBInfo.name = "DPB10C"
                    DPBInfo.pid =  Integer.toHexString(devices[0].usbDevice.productId)
//                    DPBInfo.isConnect = true
                    updateDrawer()
                }else if(devices.isNotEmpty()&& devices[0].usbDevice.productName.toString().contains("10D")){
                        DPBInfo = DeviceInfo("DPB5014")
                        DPBInfo.name = "DPB10D"
                        DPBInfo.pid =  Integer.toHexString(devices[0].usbDevice.productId)
//                        DPBInfo.isConnect = true
                        updateDrawer()
                }
            }
        }
    }

    private fun registerReceiver() {
        this.let {
            eventReceiver = object : BroadcastReceiver() {
                override fun onReceive(contxt: Context?, intent: Intent?) {
                    if (intent != null && intent?.action == AppConst.DPB_EVENT) {
                        var event = intent?.getStringExtra(AppConst.EVENT)
                        var value = intent?.getStringExtra(AppConst.VALUE)?: AppConst.EMPTY
                        when (event) {
                            Event.WIFI_CONNECT         -> onWifiConnected()
                            Event.BLUETOOTH_DISCONNECT -> onDisconnected()
                            Event.DPB_CHARGING         -> onDPBCharging(value)
                        }
                        var action = intent?.getStringExtra(BLEConst.ACTION)
                        when (action) {
                            BLEConst.ACTION_CHANGE_NOTIFICATION -> {
                                var uuid = intent?.getStringExtra(BLEConst.UUID)
                                var value = intent?.getByteArrayExtra(BLEConst.VALUE)
                                if (value != null) {
                                    val response = if (uuid != null && DataUtils.isStringType(uuid)) {
                                        DataUtils.byteArrayToStr(value)
                                    } else if (value.size > 2) {
                                        value[2].toString()
                                    } else {
                                        null
                                    }
                                    if (response != null && uuid != null) {
                                        when (uuid) {
                                            BLEConst.UUID_BATTERY_LEVEL    -> onBatteryStatus(response)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            LocalBroadcastManager.getInstance(it).registerReceiver(eventReceiver as BroadcastReceiver, IntentFilter(
                AppConst.DPB_EVENT)
            )
        }
    }

    private fun unregisterReceiver() {
        if (eventReceiver != null) {
            LocalBroadcastManager.getInstance(this).unregisterReceiver(eventReceiver!!)
        }
    }

    private fun onBatteryStatus(status: String) {
        try {
            battery = status.toInt()
        } catch (e: Exception) {}
    }

    private fun onDPBCharging(charging: String) {
        isCharging = (charging == "true")
    }

    private fun isReadyForOpeningWifi(): Boolean {
        return battery >= AppConst.WIFI_OPEN_BATTERY_MIN_LEVEL || isCharging
    }

    fun popRatingView() {
        val manager = ReviewManagerFactory.create(this)
        val request = manager.requestReviewFlow()
        request.addOnCompleteListener { task ->
            if (task.isSuccessful) {
                val reviewInfo = task.result
                val flow = manager.launchReviewFlow(this, reviewInfo)
                flow.addOnCompleteListener {
                    AppPref.setAppRated(this, true)
                }
            }
        }
    }

    private fun toastStatus(msgId: Int) {
        var toast = Toast()
        toast.show(this, this.resources.getString(msgId))
    }

    private fun showTurnOffCellularDialog() {
        AlertDialog.Builder(this)
            .setMessage(R.string.turnoffcellular)
            .setPositiveButton(this.resources?.getString(R.string.confirm)) { _, _ ->
                AppPref.setLastDisableMobileTime(this, System.currentTimeMillis())
            }
            .setCancelable(false)
            .show()
    }

    private fun showLowBatteryDialog() {
        val dialog = AlertDialog.Builder(this, R.style.AppAlertDialog)
        dialog?.setTitle(this.getString(R.string.msg_battery_is_low))
        dialog?.setPositiveButton(this.getString(R.string.confirm)) { _, _ -> }
        dialog?.setCancelable(true)
        dialog?.show()
    }

    private fun needDisableMobileNetwork(): Boolean {
        return isRTSP() && NetworkUtils.isConnectBothNetwork(this)
                && !hasPopDisableDialog() && isDisabledPhoneModel()
    }

    private fun isRTSP(): Boolean {
        return DPBInfo.config.streamProtocol == AppConst.RTSP
    }

    private fun hasPopDisableDialog(): Boolean {
        val lastTime = AppPref.getLastDisableMobileTime(this)
        val curTime = System.currentTimeMillis()
        return lastTime != 0L && curTime - lastTime < Time.INTERVAL_MIN_REMIND_TURNOFF_MOBILE_NETWORK
    }

    private fun isDisabledPhoneModel(): Boolean {
        try {
            val versionNum = Build.VERSION.SDK_INT.toString()
            val curPhone = Build.DEVICE
            val map = JSONObject(AppPref.getDisableMobileDeviceMap(this))
            val iterator = map.keys()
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
        } catch (e: Exception) { }
        return false
    }

    fun sendFailConnectEvent() {
        getViewModel()?.sendFailConnectEvent()
    }

    private fun showLoadingDialog() {
//        Looper.prepare()
        progressDialog?.show()
        progressDialog?.setCancelable(false)
        Handler(Looper.getMainLooper()).postDelayed(countDownTimer, Time.TIMEOUT_LOADING_DIALOG)
//        Looper.loop()
    }

    private fun dismissLoadingDialog() {
        progressDialog?.dismiss()
        Handler(Looper.getMainLooper()).removeCallbacks(countDownTimer)
    }

    fun keepScreenOn() {
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    fun clearScreenOn() {
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    private fun addQueuedAction(id: Int) {
        queuedActionId = id
    }

    private fun doQueuedAction() {
        if (queuedActionId != 0) {
            navController?.navigate(queuedActionId)
            clearQueuedAction()
        }
    }

    private fun clearQueuedAction() {
        queuedActionId = 0
    }

    /*override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        /** Size of bundles get bigger after app goes to background each time
         * Those data might cause transaction too large exception
         * Especially the data stored in bundle (key: androidx.lifecycle.BundlableSavedStateRegistry.key)
         * Remove those data first in pages which no need to restore state (e.g. pages with fixed orientation) */
        val curPage = navController?.currentDestination?.id
        if (isPageStateRemovable(curPage)) {
            outState?.remove(AppConst.KEY_BUNDLE_SAVE_STATE)
        }
    }

    private fun isPageStateRemovable(curPage: Int?): Boolean {
        return curPage != R.id.nav_photo_viewer
                && curPage != R.id.nav_player
                && curPage != R.id.nav_liveview
                && curPage != R.id.nav_landliveview
    }*/

    private fun setLastLocation() {
        getViewModel()?.setLastLocation()
    }

    private fun checkAppUpdate() {
        if (System.currentTimeMillis() - AppPref.getLastAppUpdateTime(this) > Time.DELAY_APP_UPDATE) {
            val appUpdateInfoTask = appUpdateManager.appUpdateInfo
            appUpdateInfoTask?.addOnSuccessListener { appUpdateInfo ->
                if (appUpdateInfo.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE) {
                    if (appUpdateInfo.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE)) {
                        appUpdateManager.startUpdateFlowForResult(
                            appUpdateInfo,
                            this,
                            AppUpdateOptions.newBuilder(AppUpdateType.IMMEDIATE).build(),
                            REQUEST_CODE_APP_UPDATE
                        )
                    }
                }
            }
            AppPref.setLastAppUpdateTime(this, System.currentTimeMillis())
        }
    }

    private fun checkAppUpdateProgress() {
        if (System.currentTimeMillis() - AppPref.getLastAppUpdateTime(this) < Time.DURATION_CHECK_APP_UPDATE) {
            appUpdateManager.appUpdateInfo.addOnSuccessListener { appUpdateInfo ->
                if (appUpdateInfo.updateAvailability()
                    == UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS
                ) {
                    // If an in-app update is already running, resume the update.
                    appUpdateManager.startUpdateFlowForResult(
                        appUpdateInfo,
                        AppUpdateType.IMMEDIATE,
                        this,
                        REQUEST_CODE_APP_UPDATE
                    )
                }
            }
        }
    }

    private fun showDpbLocationOption() {
        if (getViewModel()?.hasDpbLocationInfo() == false || !NetworkUtils.isOuterNetworkConnected(this)) {
            navView?.menu?.findItem(R.id.nav_dpb_list)?.isVisible = false
        }
    }
}