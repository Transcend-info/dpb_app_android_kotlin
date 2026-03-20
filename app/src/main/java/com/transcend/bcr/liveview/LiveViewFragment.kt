package com.transcend.bcr.liveview

import android.annotation.SuppressLint
import android.app.ProgressDialog
import android.content.Context
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.PorterDuff
import android.net.ConnectivityManager
import android.net.NetworkInfo
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Looper
import android.provider.Settings
import android.util.DisplayMetrics
import android.util.Log
import android.view.*
import android.view.animation.AlphaAnimation
import android.view.animation.Animation
import android.view.animation.LinearInterpolator
import android.webkit.WebView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.navigation.fragment.findNavController
import com.transcend.bcr.CommandManager
import com.transcend.bcr.R
import com.transcend.bcr.command.Command
import com.transcend.bcr.constant.*
import com.transcend.bcr.home.DPBInfo
import com.transcend.bcr.home.TAG.CMD
import com.transcend.bcr.home.TAG.STATUS
import com.transcend.bcr.home.tmpDPBInfo
import com.transcend.bcr.preference.AppPref
import com.transcend.bcr.utils.*
import kotlinx.coroutines.*
import org.videolan.libvlc.LibVLC
import org.videolan.libvlc.Media
import org.videolan.libvlc.MediaPlayer
import org.videolan.libvlc.util.VLCVideoLayout

open class LiveViewFragment : BaseLiveViewFragment() {

    private var webView: WebView? = null
    private var mediaPlayer: MediaPlayer? = null
    private var libVLC: LibVLC? = null
    private val STATUS_CODE_ON = "1"
    private var mBtnSnapshot: View? = null
    private var mBtnMode: View? = null
    private var mBtnResize: View? = null
    private var scope = CoroutineScope(Dispatchers.IO)
    private var mainScope = CoroutineScope(Dispatchers.Main)
    private var isAutoRec = false
    private var loadingDialog : ProgressDialog? = null
    private var redDot: ImageView? = null
    private var isStopRTSP = false
    var isStartRTSP = false
    private var startREC = false

    var isRotatable = true
    var recordStatus: ImageView? = null
    var statusMemory: ImageView? = null
    var statusBattery: ImageView? = null
    var statusIcon: LinearLayout? = null
    var vlcLayout: VLCVideoLayout? = null
    var progressBar: ProgressBar?=null
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        var root = inflater.inflate(R.layout.fragment_liveview, container, false)
        if (DPBInfo.config.streamProtocol == AppConst.HTTP) {
            val container = root.findViewById<LinearLayout>(R.id.container_webView)
            if (DPBInfo.hasBluetooth) {
                addWebView(container)
            } else {
                webView = root.findViewById(R.id.webView)
                webView?.visibility = View.VISIBLE
                webView?.setInitialScale(getScale())
            }
            initWebViewSetting()
            if (isScreenAutoRotate()) {
                activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        } else {
            vlcLayout = root.findViewById(R.id.view_vlc_layout)
            vlcLayout?.visibility = View.VISIBLE
            webView?.visibility = View.GONE
        }

        if (resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) {
            activity?.window?.setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN, WindowManager.LayoutParams.FLAG_FULLSCREEN)
        }
        setupBtn(root)
        statusIcon = root.findViewById(R.id.record_status_icon)
        statusMemory = root.findViewById(R.id.memory_icon)
        statusBattery = root.findViewById(R.id.battery_icon)
        recordStatus = root.findViewById(R.id.record_status)
        progressBar = root.findViewById(R.id.buffering)
        setHasOptionsMenu(true)

//        context?.apply {
//            loadingDialog = ProgressDialog(context, R.style.AppAlertDialog)
//            loadingDialog?.setMessage(context?.getString(R.string.msg_please_wait))
//            loadingDialog?.setCancelable(false)
//        }
        return root
    }

    override fun onStartRec() {
        super.onStartRec()
        if (!startREC) {
            startStreaming()
            startREC = true
        }
    }

    @SuppressLint("ShowToast")
    override fun setupBtn(root: View) {
        if (DPBInfo.hasBluetooth && isAdded) {
            root.findViewById<View>(R.id.btns).visibility = View.VISIBLE
            mBtnSnapshot = root.findViewById(R.id.btn_snapshot)
            mBtnMode = root.findViewById(R.id.btn_mode)
            mBtnResize = root.findViewById(R.id.btn_lock_rotation)

            mBtnSnapshot?.setOnClickListener(View.OnClickListener {
                if(DPBInfo.productName==Model.DPB40){
                    CommandManager.execute2(Command.FA99,"00030F1") {  _, _ ->
//                        toastMsg(requireContext().getString(R.string.snapshot))
                        progressDialog?.show()
                        context?.getString(R.string.snapshot)?.let { toastMsg(it) }
                        android.os.Handler(Looper.getMainLooper()).postDelayed({
                            dismissProgressDialog()
                        }, 4000)
                    }
                }else{
                    CommandManager.execute(Command.SNAPSHOT, Parameter.TAKE_PHOTO) { _, _ ->
                        progressDialog?.show()
                        context?.getString(R.string.snapshot)?.let { toastMsg(it) }
                        android.os.Handler(Looper.getMainLooper()).postDelayed({
                            dismissProgressDialog()
                        }, 4000)
                    }
                }
            })

            mBtnMode?.setOnClickListener(View.OnClickListener {
                if (isAutoRec|| DPBInfo.isAutoRecord){
                    return@OnClickListener
                }
                progressDialog?.show()
                if(DPBInfo.productName==Model.DPB40){
                    writeFa99("0003111",false)
                    if (result == State.MODE_CHANGE_RECORD) {
                        result = State.MODE_CHANGE_BUFFER
                        reload()
                    }else{
                        result = State.MODE_CHANGE_RECORD
                    }
                }else{
                    CommandManager.execute(Command.MODE_CHANGE, Parameter.CHANGE_MODE) { _, status ->
                    }
                }
            })

            mBtnResize?.setOnClickListener {
                resize()
            }
        }
        super.setupBtn(root)
    }

    private fun updateStatusUI() {
        if(DPBInfo.isBufferMode!=null){
            if(DPBInfo.isBufferMode!!){
                setBufferingStatusUI()
            }else{
                setRecordingStatusUI()
            }
        }else{
            if (DPBInfo.hasBluetooth) {
                getRecordSettings()
            } else {
                setRecordingStatusUI()
            }
        }
    }

    private fun getRecordSettings() {
        if(DPBInfo.productName==Model.DPB40){
            mainScope.launch { progressDialog?.show() }
            isAutoRec = false
            writeFa99("000211",true)
        }else{
            CommandManager.execute(Command.AUTO_RECORD) { value, _ ->
                isAutoRec = value == STATUS_CODE_ON
                if (isAutoRec) {
                    setRecordingStatusUI()
                } else {
                    mainScope.launch { progressDialog?.show() }
                    CommandManager.execute(Command.MODE_CHANGE) { modeValue, _ ->
                        if (modeValue == State.MODE_CHANGE_BUFFER) {
                            setBufferingStatusUI()
                        } else if (modeValue == State.MODE_CHANGE_RECORD) {
                            setRecordingStatusUI()
                        }
                        dismissProgressDialog()
                    }
                }
            }
        }

    }

    override fun onResume() {
        super.onResume()
        context?.let { bindToWifi(it) }
        if (DPBInfo.config.streamProtocol == AppConst.RTSP && !isStopRTSP) {
//            loadingDialog?.show()
            progressBar!!.visibility = View.VISIBLE
            android.os.Handler(Looper.getMainLooper()).postDelayed({
                if (isAdded && mediaPlayer?.isPlaying == false) {
                    viaVLC(AppConst.STREAMING_RTSP_URL)
                    progressBar!!.visibility = View.INVISIBLE

//                    loadingDialog?.dismiss()
                }
            }, Time.DELAY_PLAYING_RTSP)
        }
    }

    private fun writeFa99(data:String,next:Boolean) {
        CommandManager.execute2(Command.FA99,data) { value, status ->
            if (status == State.SUCCESS) {
                try {
                    if(next){
                        readFa99()
                    }
                } catch (e: Exception) {
                }
            }
        }
    }
    var result = "0"
    private fun readFa99(){
        CommandManager.execute2(Command.FA99) { value, status ->
            if (status == State.SUCCESS) {
                try {
                    val index = value.substring(4..5)
                     result = value.substring(6,7)
                    if(index=="11"){
                        dismissProgressDialog()
                        if (result == State.MODE_CHANGE_BUFFER) {
                            setBufferingStatusUI()
                        } else if (result == State.MODE_CHANGE_RECORD) {
                            setRecordingStatusUI()
                        }
                    }
                } catch (e: Exception) {
                }
            }else{
                dismissProgressDialog()
            }
        }
    }

    override fun onModeChange(status: String) {
        super.onModeChange(status)
        val result = if(DPBInfo.model==Model.DPB5071|| DPBInfo.model==Model.DPB5070){
            status.last().toString()
        }else{
            status
        }

        if (result == State.MODE_CHANGE_RECORD) {
            dismissProgressDialog()
            setRecordingStatusUI()
        } else {
            dismissProgressDialog()
            setBufferingStatusUI()
        }
    }

    var options = null
    var memory: StatusMemory? = null
    var recordTime: Int  = 0

    override fun onStorageStatus(status: String) {
        val productName = DPBInfo.model
        val storageState = Integer.valueOf(status)
        if (productName == Model.DPB20) {
            if (memory == null) {
                CommandManager.execute(Command.RESOLUTION) { value, status ->
                    val responses = RegexUtils.stripHtmlTags(value)
                    if (status == State.SUCCESS) {
                        statusMemory?.visibility = View.VISIBLE
                        recordTime = if (responses.size >= 2 && Integer.valueOf(responses[2]) == AppConst.RESOLUTION_HD) {
                            RecordTime.MAX_DPB20_HD
                        } else if (value.toInt() == AppConst.RESOLUTION_HD) {
                            RecordTime.MAX_DPB20_HD
                        } else {
                            RecordTime.MAX_DPB20_FHD
                        }
                    }
                }
            }
        }
        if (productName == Model.DPB52) {
            if (memory == null) {
                CommandManager.execute(Command.RESOLUTION) { value, status ->
                    val responses = RegexUtils.stripHtmlTags(value)
                    if (status == State.SUCCESS) {
                        statusMemory?.visibility = View.VISIBLE
                        recordTime = if (responses.size >= 2 && Integer.valueOf(responses[2]) == AppConst.RESOLUTION_HD) {
                            RecordTime.MAX_DPB52_HD
                        } else if (value.toInt() == AppConst.RESOLUTION_HD) {
                            RecordTime.MAX_DPB52_HD
                        } else {
                            RecordTime.MAX_DPB52_FHD
                        }
                    }
                }
            }
        }
        memory = StatusMemory(storageState, recordTime)
        if (memory?.isExhausted == true || memory?.isLow == true) {
            statusMemory?.setImageResource(R.drawable.ic_status_memory_little)
            if (!isLowBatteryStorageDialogShowed()) {
                showAutoShutdownDialog()
            }
        } else if (memory?.isMedium == true) {
            statusMemory?.setImageResource(R.drawable.ic_status_memory_half)
        } else {
            statusMemory?.setImageResource(R.drawable.ic_status_memory_full)
        }
    }

    override fun onBatteryStatus(status: String) {
        val batteryLevel = Integer.valueOf(status)
        if (!DPBInfo.hasBluetooth) {
            statusBattery?.visibility = View.VISIBLE
            val imageResID = when (batteryLevel) {
                5    -> R.drawable.battery_charging
                4    -> R.drawable.battery_no_power
                3    -> R.drawable.battery_one_quater
                2    -> R.drawable.battery_half
                1    -> R.drawable.battery_three_quater
                else -> R.drawable.battery_full
            }
            statusBattery?.setImageResource(imageResID)
        }
        if (DPBInfo.hasBluetooth) {
            if (isLowBattery(status.toInt())) {
                showLowBatteryDialog(status.toInt())
            } else if (isExhaustedBattery(status.toInt())) {
                showExhaustedBatteryDialog()
            }
        } else {
            if ((Integer.valueOf(status) == 3 || Integer.valueOf(status) == 4)
                && !isLowBatteryStorageDialogShowed()) {
                showAskBatteryLowDialog()
            }
        }
    }

    override fun onPause() {
        super.onPause()
        scope.launch {
            mediaPlayer?.stop()
            libVLC?.release()
        }
        webView?.destroy()
        progressBar!!.visibility = View.INVISIBLE

//        loadingDialog?.dismiss()
    }

    override fun reload() {
        if (DPBInfo.config.streamProtocol == AppConst.RTSP) {
            if (isReadyToReload()) {
                lastReloadTime = System.currentTimeMillis()
                if (!isStartRTSP) {
                    startRTSP()
                } else {
                    mediaPlayer?.stop()
                    isStart = false
                    viaVLC(AppConst.STREAMING_RTSP_URL)
                }
            }
        } else {
            webView?.clearCache(true)
            webView?.loadUrl( "javascript:window.location.reload( true )" )
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (webView != null) {
            (webView as WebView)?.destroy()
        } else if (vlcLayout != null) {
            stopRTSP()
        }
        progressDialog = null
    }

    private fun stopRTSP() {
        if(isStart){
            CommandManager.execute(Command.SET_RTSP, Parameter.STOP_RTSP) { _, _ ->
                isStartRTSP = false
                isStart = false
            }
        }
    }

    private fun startStreaming() {
        if (DPBInfo.config.streamProtocol == AppConst.HTTP) {
            viaWebView(AppConst.STREAMING_HTTP_URL)
            updateStatusUI()
        } else {
            if (DPBInfo.config.streamProtocol == AppConst.RTSP) {
                startRTSP()
            }
        }
    }

    private fun startRTSP() {
        if(!isStart){
            CommandManager.execute(Command.SET_RTSP, Parameter.START_RTSP) { _, status ->
                if (status == State.SUCCESS) {
                    isStartRTSP = true
                    mainScope.launch {
//                    loadingDialog?.show()
                        progressBar!!.visibility = View.VISIBLE
                        updateStatusUI()
                        delay(Time.DELAY_PLAYING_RTSP)
                        viaVLC(AppConst.STREAMING_RTSP_URL)
                    }
                }
            }
        }
    }

    fun addWebView(root: LinearLayout) {
        root.removeAllViewsInLayout()
        webView = initWebView()
        webView?.setBackgroundColor(Color.TRANSPARENT)
        root.addView(webView)
    }

    private fun initWebView(): WebView? {
        var view = context?.let { WebView(it) }
        val orientation = resources.configuration.orientation
        if (orientation == Configuration.ORIENTATION_LANDSCAPE) {
            var height = requireContext().resources.displayMetrics.heightPixels
            var width = (height * 16) / 9
            if (width > requireContext().resources.displayMetrics.widthPixels) {
                height = (height * requireContext().resources.displayMetrics.widthPixels)/width
                width = requireContext().resources.displayMetrics.widthPixels
            }
            view?.layoutParams = LinearLayout.LayoutParams(width, height)
        } else {
            val width = requireContext().resources.displayMetrics.widthPixels
            val height = (width * 9) / 16
            view?.layoutParams = LinearLayout.LayoutParams(width, height)
        }
        (view?.layoutParams as LinearLayout.LayoutParams).gravity = Gravity.CENTER
        return view
    }

    fun initWebViewSetting() {
        webView?.settings?.useWideViewPort = true
        webView?.settings?.loadWithOverviewMode = true
        webView?.settings?.loadsImagesAutomatically = true
        webView?.settings?.javaScriptEnabled = true
        webView?.scrollBarStyle = View.SCROLLBARS_INSIDE_OVERLAY
        webView?.setLayerType(View.LAYER_TYPE_HARDWARE,null)
        webView?.webViewClient = DPBWebViewClient()
    }

    fun getScale(): Int {
        val metrics = DisplayMetrics()
        (context?.getSystemService(Context.WINDOW_SERVICE) as WindowManager).defaultDisplay.getMetrics(
            metrics
        )
        val width = metrics.widthPixels
        var scale : Double = width / 320.0
        scale *= 100.0
        return scale.toInt()
    }

    private fun viaWebView(url: String) {
        getViewModel()?.addLog(CMD,"Start streaming $url")
        getViewModel()?.addLog(STATUS,"WebView")
        webView?.loadUrl(AppConst.STREAMING_HTTP_URL)
    }
    var isStart = false
    open fun viaVLC(url: String) {
        if (context != null &&!isStart) {
            isStart = true
            getViewModel()?.addLog(CMD,"Start streaming $url")
            getViewModel()?.addLog(STATUS,"RTSP")
            var paraList = ArrayList<String>()
            paraList.add("--network-caching=2048")
            paraList.add("--live-caching=2048")
            paraList.add("--avcodec-hw=any")
            paraList.add("--rtsp-tcp")
            paraList.add("--sout-rtp-caching=2048")
            libVLC = LibVLC(context, paraList)
            mediaPlayer = MediaPlayer(libVLC)
            mediaPlayer?.apply {
                if (vlcLayout != null) {
                    mediaPlayer?.attachViews(vlcLayout!!, null,true, false)
                    Media(libVLC, Uri.parse(url)).apply {
                        setHWDecoderEnabled(true, false)
                        mediaPlayer?.media = this
                    }.release()
                    try {
                        mediaPlayer?.play()
                        mediaPlayer?.setEventListener {
                            when(it.type) {
                                MediaPlayer.Event.Playing     -> {
                                    if (isScreenAutoRotate() && isRotatable) {
                                        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                                    }
                                    progressBar!!.visibility = View.INVISIBLE
//                                    loadingDialog?.dismiss()
                                }
                                MediaPlayer.Event.TimeChanged -> {
                                    if (isScreenAutoRotate() && isRotatable) {
                                        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                                    }
                                    progressBar!!.visibility = View.INVISIBLE

//                                    loadingDialog?.dismiss()
                                }
                                MediaPlayer.Event.Buffering   -> {
                                    if (isRotatable) {
                                        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_USER
                                    }
                                }
                                MediaPlayer.Event.EncounteredError -> {}
                            }
                        }
                    } catch (e:Exception) {}
                }
            }
        }
    }

    private fun dotAnimation(): Animation {
        val animation = AlphaAnimation(1f, 0f) // Change alpha from fully visible to invisible
        animation.duration = 500 // duration - half a second
        animation.interpolator = LinearInterpolator() // do not alter animation rate
        animation.repeatCount = Animation.INFINITE // Repeat animation infinitely
        animation.repeatMode = Animation.REVERSE // Reverse animation at the end so the button will fade back in
        return animation
    }

    private fun bindToWifi(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            var networks = connectivityManager.allNetworks
            for (network in networks) {
                var networkInfo: NetworkInfo? = try {
                    connectivityManager.getNetworkInfo(network)
                } catch (e: Exception) {
                    continue
                }
                if (networkInfo != null) {
                    if (networkInfo.type == ConnectivityManager.TYPE_WIFI) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                            if (networkInfo.isConnected) {
                                connectivityManager.bindProcessToNetwork(network)
                            }
                        } else {
                            ConnectivityManager.setProcessDefaultNetwork(network)
                        }
                    }
                }
            }
        }
    }

    override fun onBackPressed() {
        super.onBackPressed()
        if (DPBInfo.model != AppConst.EMPTY && DPBInfo.hasBluetooth) {
            findNavController().navigate(R.id.action_global_to_home)
        } else {
            findNavController().navigate(R.id.nav_home_wifi)
        }
    }

    private fun setRecordingStatusUI() {
        context?.apply {
            redDot = ImageView(context)
            val lp = LinearLayout.LayoutParams(45, 45)
            redDot?.layoutParams = lp
            redDot?.setImageDrawable(ContextCompat.getDrawable(this, R.drawable.ic_viewvideo_timeline_dot))
            redDot?.drawable?.setColorFilter(Color.RED, PorterDuff.Mode.SRC_IN)
            statusIcon?.removeAllViewsInLayout()
            statusIcon?.addView(redDot)
            redDot?.animation = dotAnimation()
            redDot?.startAnimation(dotAnimation())
            recordStatus?.drawable?.setColorFilter(Color.RED, PorterDuff.Mode.SRC_IN)
            recordStatus?.visibility = View.VISIBLE
            DPBInfo.isBufferMode = false
        }
    }

    private fun setBufferingStatusUI() {
        redDot?.clearAnimation()
        redDot?.visibility = View.INVISIBLE
        context?.apply {
            var imageView = ImageView(context)
            val lp = LinearLayout.LayoutParams(45, 45)
            imageView.layoutParams = lp
            imageView.setImageDrawable(ContextCompat.getDrawable(this, R.drawable.ic_viewvideo_timeline_dot))
            resources?.getColor(R.color.blue)?.let { imageView.drawable?.setColorFilter(it, PorterDuff.Mode.SRC_IN) }
            statusIcon?.removeAllViewsInLayout()
            statusIcon?.addView(imageView)
            resources?.getColor(R.color.blue)?.let { recordStatus?.drawable?.setColorFilter(it, PorterDuff.Mode.SRC_IN) }
            recordStatus?.visibility = View.VISIBLE
            DPBInfo.isBufferMode = true
        }
    }

    private fun isLowBattery(battery: Int): Boolean {
        return battery < AppConst.BATTERY_LOW_VALUE
    }

    private fun isExhaustedBattery(battery: Int): Boolean {
        return battery < AppConst.BATTERY_EXHAUSTED_VALUE
    }

    private fun showLowBatteryDialog(battery: Int) {
        /** Prevent keep showing dialog */
        if (battery % 5 == 0) {
            val dialog = context?.let { AlertDialog.Builder(it, R.style.AppAlertDialog) }
            dialog?.setTitle(context?.getString(R.string.msg_battery_is_low))
            dialog?.setMessage(context?.getString(R.string.msg_please_turn_off_dpb_wifi))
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
    }

    private fun isScreenAutoRotate(): Boolean {
        return if (isAdded && activity != null) {
            Settings.System.getInt(activity?.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 0) == 1
        } else {
            false
        }
    }

    private fun toastMsg(msg: String) {
        mainScope.launch {
            context?.apply {
                try {
                    Toast.makeText(context, msg,Toast.LENGTH_SHORT).show()
                } catch (e: Exception) {}
            }
        }
    }

    private fun dismissProgressDialog() {
        if (isAdded) {
            mainScope.launch { progressDialog?.dismiss() }
        }
    }

    open fun resize() {
        context?.let { AppPref.setLiveviewAlwaysLandscape(it, true) }
        findNavController().navigate(R.id.nav_landliveview)
    }
}
