package com.transcend.bcr.browser

import android.annotation.SuppressLint
import android.app.Activity
import android.app.ProgressDialog
import android.content.*
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.hardware.usb.UsbManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.SeekBar
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import androidx.core.net.toUri
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Observer
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DecoderReuseEvaluation
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.source.ConcatenatingMediaSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.AdaptiveTrackSelection
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.exoplayer.trackselection.ExoTrackSelection
import androidx.media3.ui.PlayerView
import androidx.navigation.fragment.findNavController
import com.arthenica.ffmpegkit.FFmpegKit
import com.arthenica.ffmpegkit.FFprobeKit
import com.arthenica.ffmpegkit.ReturnCode
import com.arthenica.ffmpegkit.Session
import com.google.android.material.snackbar.Snackbar
import com.google.firebase.analytics.FirebaseAnalytics
import com.transcend.bcr.R
import com.transcend.bcr.browser.view.RenameDialog
import com.transcend.bcr.command.Firebase
import com.transcend.bcr.constant.AppConst
import com.transcend.bcr.constant.Event
import com.transcend.bcr.constant.Model
import com.transcend.bcr.constant.State
import com.transcend.bcr.constant.Time
import com.transcend.bcr.data.FileInfo
import com.transcend.bcr.databinding.FragmentPlayerBinding
import com.transcend.bcr.home.DPBInfo
import com.transcend.bcr.home.MainActivity
import com.transcend.bcr.home.MainViewModel
import com.transcend.bcr.preference.AppPref
import com.transcend.bcr.settings.dialog.PasswordDialog
import com.transcend.bcr.utils.FileNameUtils
import com.transcend.bcr.utils.NetworkUtils.isOuterNetworkConnected
import com.transcend.bcr.utils.Utils
import com.transcend.bcr.view.Toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
//import org.checkerframework.checker.units.qual.A
import org.videolan.libvlc.MediaPlayer
import java.io.File

@UnstableApi
class PlayerFragment : Fragment() {
    private val TAG = "DPB_LOG"
    private val MIN_TRIM_VIDEO_LENGTH = 30 * 1000L
    private var binding: FragmentPlayerBinding?= null
    private var playerViewModel: PlayerViewModel?= null
    private var fileList = ArrayList<FileInfo>()
    private var fileSize = 0L
    private var downloadDialog : ProgressDialog? = null
    private var progressDialog : ProgressDialog? = null
    private var progressbar: SeekBar?= null
    private var showPanel = false
    private var isSharingFile = false
    private var eventReceiver: BroadcastReceiver? = null
    var usbReceiver: BroadcastReceiver? = null
    private var requestPermission = false
    private var trimVideo = false
    private var exoPlayer: ExoPlayer? = null
    private var mediaFileUrlOrPath=""
    var defaultTrackSelector: DefaultTrackSelector? = null
    private lateinit var positionTextView: TextView
    private lateinit var durationTextView: TextView
    private val fileViewModel: FileViewModel by activityViewModels()
    private val mainViewModel: MainViewModel by activityViewModels()
    private lateinit var controlLl: LinearLayout


    var fileName = ""
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        playerViewModel = ViewModelProvider(this).get(PlayerViewModel::class.java)
        getViewModel()?.isDownload = arguments?.getBoolean(AppConst.KEY_IS_DOWNLOAD)?: false
        getViewModel()?.isTypeC = arguments?.getBoolean(AppConst.KEY_IS_TYPE_C)?: false
        getViewModel()?.isTrimmedVideo = arguments?.getBoolean(AppConst.KEY_IS_TRIM)?: false
        if (isLocal()) logScreenView("Storage Video") else logScreenView("Remote Video")
        savedInstanceState?.remove(AppConst.KEY_BUNDLE_SAVE_STATE)

    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
        binding = FragmentPlayerBinding.inflate(inflater, container,false)
        binding?.lifecycleOwner = viewLifecycleOwner
        binding?.viewModel = playerViewModel
        progressbar = binding?.progressbar
        setUpBtn()
        setUpObserver()

        binding?.exoPlayerView?.setOnClickListener { showControlPanel(!showPanel) }
        bufferProgressbar = binding?.root!!.findViewById(R.id.buffering)

        playerView = binding?.root!!.findViewById(R.id.exo_player_view)

        positionTextView = playerView!!.findViewById(R.id.exo_position)
        durationTextView = playerView!!.findViewById(R.id.exo_duration)
        positionTextView.textSize = 12f
        durationTextView.textSize = 12f
        controlLl = binding?.root!!.findViewById(R.id.ly_control)
        val orientation = resources.configuration.orientation
        if (orientation == Configuration.ORIENTATION_PORTRAIT) {
            Log.d("ScreenOrientation", "Portrait mode")

        } else if (orientation == Configuration.ORIENTATION_LANDSCAPE) {
            Log.d("ScreenOrientation", "Landscape mode")
        }
        return binding?.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        try {
            getVideoList()
            getPlayFileInfo()
//            initializePlayer(mediaFileUrlOrPath, false)
//            getViewModel()?.isLoading?.postValue(true)
            fileName = arguments?.getString(AppConst.KEY_FILE_NAME)!!
            if(fileName.contains(".avi")){
                convertVideo(requireContext(),mediaFileUrlOrPath.toUri(),false)
            }else{
                initializePlayer(mediaFileUrlOrPath, false)
            }

            autoHidePanel()
            activity?.onBackPressedDispatcher?.addCallback(viewLifecycleOwner, object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    if(exoPlayer!=null){
                        exoPlayer!!.stop()
                        exoPlayer!!.release()
                    }
                    stopFFmpeg()
                    goToBrowser()
                }
            })


        } catch (e: Exception) {
            if (isVisible) {
                gotoHome()
            }
        }
    }
    var goPass = false
    var goTrim = false
    private var ffmpegSession: Session? = null

    private fun stopFFmpeg() {
        if (isConverting) {
            ffmpegSession?.let { FFmpegKit.cancel(it.sessionId) }

            outputFile?.let {
                val deleted = it.delete()
                if (!deleted) Log.w("FFMPEG", "未能刪除 outputFile: ${it.absolutePath}")
            }

            inputFile?.let {
                val deleted = it.delete()
                if (!deleted) Log.w("FFMPEG", "未能刪除 inputFile: ${it.absolutePath}")
            }

            isConverting = false
        }

        ffmpegSession = null
        Log.d("FFMPEG", "手動取消轉檔")
    }

    override fun onResume() {
        super.onResume()
        if (goPass) {
            exoPlayer!!.stop()
            exoPlayer!!.release()
            if(DPBInfo.model!= Model.DPB10C&&DPBInfo.model!= Model.DPB10D){
                gotoHome()
            }else{
                goToBrowser()
            }

        } else {
            setUpSystemUI()
            registerReceiver()
            goTrim = false
        }
    }

    override fun onStop() {
        super.onStop()
        if(exoPlayer!=null){
            exoPlayer!!.stop()
            exoPlayer!!.release()
        }
    }

    override fun onPause() {
        super.onPause()
        stopFFmpeg()
        showControlPanel(true)
        if (!requestPermission&&!binding?.viewModel!!.isTypeC) { unregisterReceiver() }
        progressDialog?.dismiss()
        if(!goTrim){
            goPass = true
            binding?.viewModel!!.isRotationPlaying = exoPlayer?.isPlaying ?: false
            binding?.viewModel!!.isScreenRotation = requireActivity().isChangingConfigurations
            binding?.viewModel!!.playerCurrentPosition = exoPlayer?.currentPosition ?: 0L
        }
    }

    private fun setUpSystemBar() {
        activity?.apply {
            (activity as AppCompatActivity)?.supportActionBar?.hide()
//            mainViewModel.updateStatusBarColor(R.color.black)
            val color = ContextCompat.getColor(this, R.color.black)
            val window =  (activity as AppCompatActivity).window
            window.statusBarColor = color
        }
    }
    private val playbackPosition = C.TIME_UNSET
    private var bufferProgressbar: ProgressBar? = null
    private var playerView: PlayerView? = null
    private var hasRetried = false
    @SuppressLint("UnsafeOptInUsageError")

    private fun initializePlayer(path:String,isNext:Boolean) {
//        convertVideo(requireContext(),path.toUri())
        controlLl.visibility = View.VISIBLE
        if(!isNext){
            val videoTrackSelectionFactory: ExoTrackSelection.Factory =
                AdaptiveTrackSelection.Factory()

            defaultTrackSelector = DefaultTrackSelector(requireContext(), videoTrackSelectionFactory)

            defaultTrackSelector!!.setParameters(
                defaultTrackSelector!!.parameters.buildUpon()
                    .setPreferredTextLanguage("en")
                    .build()
            )

            val renderersFactory = DefaultRenderersFactory(requireContext())
                .forceEnableMediaCodecAsynchronousQueueing()
                .setEnableDecoderFallback(true)
                .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_OFF)

            val loadControl = DefaultLoadControl.Builder()
                .setBufferDurationsMs(
                    3000,
                    50000,
                    1000,
                    1000
                )
                .build()

            exoPlayer = ExoPlayer.Builder(requireContext(), renderersFactory)
                .setTrackSelector(defaultTrackSelector!!)
                .setLoadControl(loadControl)
                .build().apply {
                    addAnalyticsListener(object : AnalyticsListener {
                        override fun onVideoDecoderInitialized(
                            eventTime: AnalyticsListener.EventTime,
                            decoderName: String,
                            initializationDurationMs: Long
                        ) {
                            val isSoftwareDecode = decoderName.contains("google", ignoreCase = true) || decoderName.contains("c2.android", ignoreCase = true)
                            if (isSoftwareDecode ) {
                                if(AppPref.getSoftDecode(requireContext())==AppConst.EMPTY){
                                    Handler(Looper.getMainLooper()).postDelayed({
                                        val deviceModel = Build.MODEL
                                        val params = Bundle().apply {
                                            putString("device_info", "Device: "+deviceModel+"/DPB: "+ DPBInfo.model+"/width: "+exoPlayer!!.videoSize.width+"/height: "+exoPlayer!!.videoSize.height)
                                        }
                                        val firebaseAnalytics = FirebaseAnalytics.getInstance(context!!)
                                        firebaseAnalytics.logEvent("soft_decode_detected", params)
                                        AppPref.setSoftDecode(requireContext(),deviceModel)
                                    }, 2000)
                                }
                                showSnackbar(requireView(),getString(R.string.soft_decode),4000)
                            }
                        }
                    })
                }
        }
        val artworkUri = Uri.parse("android.resource://${requireContext().packageName}/${R.drawable.launchimage}")

        if(getViewModel()?.isTypeC!!||getViewModel()?.isDownload!!){
            val uri = if (path.contains(".avi")) {
                Uri.fromFile(File(path))
            } else {
                Uri.parse(path)
            }

            exoPlayer?.setMediaItem(MediaItem.fromUri(uri))
            exoPlayer?.prepare()
        }else{
            Thread {
                try {
                    Handler(Looper.getMainLooper()).post {
                        val mediaItem = MediaItem.Builder()
                            .setUri(Uri.parse(path))
                            .setMediaMetadata(
                                MediaMetadata.Builder()
                                    .setArtworkUri(artworkUri)
                                    .build()
                            )
                            .build()
                        exoPlayer!!.setMediaItem(mediaItem)
                    }

                } catch (e: java.lang.Exception) {
                }
            }.start()
        }
        if(!isNext){
            val settingsButton = playerView!!.findViewById<View>(R.id.exo_settings)
            settingsButton.visibility=View.GONE
            playerView!!.setPlayer(exoPlayer)
        }
        if (binding?.viewModel!!.isScreenRotation) {
            if (exoPlayer?.playbackState == Player.STATE_IDLE) {
                exoPlayer?.prepare()
            }
            exoPlayer?.seekTo(binding?.viewModel!!.playerCurrentPosition)
            exoPlayer?.playWhenReady = binding?.viewModel!!.isRotationPlaying
        } else {
            exoPlayer?.prepare()
            exoPlayer?.play()
        }
        if(!isNext){
            exoPlayer!!.addListener(object : Player.Listener {
                @SuppressLint("SetTextI18n")
                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (playbackState == Player.STATE_BUFFERING) {
                    }
                    if (playbackState == Player.STATE_READY) {
                        if (binding?.viewModel!!.isScreenRotation) {
                            exoPlayer?.seekTo(binding?.viewModel!!.playerCurrentPosition)
                        }
                        binding?.viewModel!!.isScreenRotation = false
                        bufferProgressbar!!.visibility = View.GONE
                        getViewModel()?.isLoading?.postValue(false)
                        playerView!!.setVisibility(View.VISIBLE)

                    }
                    if (playbackState == Player.STATE_ENDED) {
                        if (exoPlayer!!.currentPosition >= exoPlayer!!.duration - 1000) {
                            getViewModel()?.playNext()
                        }

                    }
                }
                override fun onPlayerError(error: PlaybackException) {
                    if (error.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED && !hasRetried) {
                        val trackSelectionParameters: TrackSelectionParameters =
                            exoPlayer!!.trackSelectionParameters
                                .buildUpon()
                                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                                .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                                .build()
                        exoPlayer!!.trackSelectionParameters = trackSelectionParameters
                        exoPlayer!!.prepare()
                        hasRetried = true
                    } else {
                        playerView!!.setVisibility(View.GONE)
                        bufferProgressbar!!.visibility = View.GONE
                        exoPlayer!!.stop()
                        exoPlayer!!.release()

                    }
                }
            })
            exoPlayer!!.addListener(object : Player.Listener {
                override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                    if (!playWhenReady) {
                        getViewModel()!!.isPlaying.postValue(false)
                    } else {
                        getViewModel()!!.isPlaying.postValue(true)
                    }
                }
            })
        }


        exoPlayer!!.repeatMode = Player.REPEAT_MODE_OFF
        playerView!!.setControllerShowTimeoutMs(2000)
    }
    private var outputFile: File? = null
    private var isConverting = false
    private var inputFile: File? = null
    var startedConverting = false

    private fun convertVideo(context: Context, inputUri: Uri,isNext: Boolean) {

        getViewModel()?.isLoading?.postValue(true)
        startedConverting = false
//        binding?.bufferingLl?.visibility = View.INVISIBLE
//        binding?.bufferingProgress?.progress = 0
//        binding?.bufferingText?.text = "0%"
        controlLl.visibility = View.INVISIBLE
        lifecycleScope.launch(Dispatchers.IO) {

            // 取得原始檔名
            val originalName = fileName
            val baseName = originalName!!.substringBeforeLast(".")
            outputFile = File(context.cacheDir, "${baseName}_converted.mp4")

            if(!fileName.contains(".avi")){
                withContext(Dispatchers.Main) {
                    initializePlayer(inputUri.toString(), isNext)
                }
                return@launch
            }else{
                if (outputFile!!.exists()) {
                    binding?.bufferingLl?.visibility = View.INVISIBLE
                    Log.d("FFMPEG", "轉檔後檔案已存在，直接播放：${outputFile!!.absolutePath}")
                    withContext(Dispatchers.Main) {
                        initializePlayer(outputFile!!.absolutePath, isNext)
                    }
                    return@launch
                }
            }
            // 1. 複製檔案到 cache
            inputFile = File(context.cacheDir, "input_${System.currentTimeMillis()}.avi")
            context.contentResolver.openInputStream(inputUri)?.use { inputStream ->
                inputFile!!.outputStream().use { outputStream ->
                    inputStream.copyTo(outputStream)
                }
            }
            Log.d("FFMPEG", "開始取得影片總長度")

            val mediaInfo = FFprobeKit.getMediaInformation(inputFile!!.absolutePath)?.mediaInformation
            val totalDuration = mediaInfo?.duration?.toFloatOrNull() ?: 0f
            Log.d("FFMPEG", "影片總長度: $totalDuration 秒")

            if (totalDuration == 0f) {
                Log.e("FFMPEG", "無法取得影片長度")
            }

            // 4. FFmpeg 命令
            val cmd = "-i ${inputFile!!.absolutePath} -vf scale=480:-2 -c:v mpeg4 -b:v 500k -c:a aac -b:a 64k ${outputFile!!.absolutePath}"
            isConverting = true
            // 5. 執行 FFmpeg 並更新進度
            ffmpegSession = FFmpegKit.executeAsync(cmd,
                { session -> // completion callback
                    val code = session.returnCode
                    requireActivity().runOnUiThread {

                        bufferProgressbar!!.visibility = View.GONE
                        if (ReturnCode.isSuccess(code)) {
                            initializePlayer(outputFile!!.absolutePath, isNext)
                            binding?.bufferingLl?.visibility = View.INVISIBLE
                            isConverting = false
                            inputFile?.let {
                                val deleted = it.delete()
                                if (!deleted) Log.w("FFMPEG", "未能刪除 inputFile: ${it.absolutePath}")
                            }
                        } else {
                            outputFile?.let {
                                val deleted = it.delete()
                                if (!deleted) Log.w("FFMPEG", "未能刪除 outputFile: ${it.absolutePath}")
                            }
                            inputFile?.let {
                                val deleted = it.delete()
                                if (!deleted) Log.w("FFMPEG", "未能刪除 inputFile: ${it.absolutePath}")
                            }
                        }
                    }
                },
                {},
                { statistics ->  // statistics callback


                    if (totalDuration > 0) {
                        if (!startedConverting) {
                            startedConverting = true
                            requireActivity().runOnUiThread {
                                getViewModel()?.isLoading?.postValue(false)
                                binding?.bufferingLl?.visibility = View.VISIBLE
                                binding?.bufferingProgress?.progress = 0
                                binding?.bufferingText?.text = "0%"
                            }
                        }
                        val timeSec = statistics.time.toFloat() / 1000f
                        val percent = (timeSec / totalDuration * 100).toInt()
                        requireActivity().runOnUiThread {
                            binding?.bufferingProgress?.progress = percent
                            binding?.bufferingText?.text = "$percent%"
                        }
                    }
                }
            )
        }
    }


    fun showSnackbar(view: View, message: String, duration: Int = Snackbar.LENGTH_INDEFINITE) {
        Snackbar.make(view, message, Snackbar.LENGTH_SHORT)
            .setDuration(duration)
            .show()
    }

    private fun setUpSystemUI() {
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        activity?.window?.navigationBarColor = ContextCompat.getColor(requireActivity(), R.color.black)
        setUpSystemBar()
    }
    private fun setUpBtn() {
        setupBackButton()
        setupDownloadButton()
        setupDeleteButton()

        if (isLocal()) {
            configureLocalButtons()
        }
    }

    private fun setupBackButton() {
        binding?.btnBack?.setOnClickListener {
            exoPlayer?.let {
                it.stop()
                it.release()
            }
            stopFFmpeg()
            goToBrowser()
        }
    }

    private fun setupDownloadButton() {
        binding?.btnDownload?.setOnClickListener {
            exoPlayer?.pause()
            if (DPBInfo.cgaPassword != "0") {
                showPasswordDialog(false, State.DOWNLOAD)
            } else {
                handleDownloadPermission()
            }
        }
    }

    private fun setupDeleteButton() {
        binding?.btnDelete?.setOnClickListener {
            exoPlayer?.pause()
            if (DPBInfo.cgaPassword != "0" && !isLocal()) {
                showPasswordDialog(false, State.DELETE)
            } else {
                showAskDeleteDialog()
            }
        }
    }

    private fun handleDownloadPermission() {
        requestPermission = true
        if ((activity as? MainActivity)?.let { checkPermission(it) } == true) {
            requestPermission = false
            showAskDownloadDialog()
        }
    }

    private fun configureLocalButtons() {
        hideDownloadBtn()
        showShareBtn()
        binding?.btnShare?.setOnClickListener {
            if (context != null && !isOuterNetworkConnected()) {
                showNoInternetDialog()
            } else {
                share()
            }
        }
    }
    
    private fun showPasswordDialog(state:Boolean,step:Int) {
        val dialog = object: PasswordDialog(requireContext(),state) {
            override fun onApply(label: String) {
                if(label == DPBInfo.cgaPassword){
                    requestPermission = true
                    if (checkPermission(activity as MainActivity) == true) {
                        requestPermission = false
                        if(step==State.DELETE){
                            showAskDeleteDialog()
                        }else if(step==State.DOWNLOAD){
                            showAskDownloadDialog()
                        }
                    }
                }else{
                    showPasswordDialog(true,step)
                }
            }
        }
        dialog.show()
    }

    private fun isOuterNetworkConnected(): Boolean {
        return isOuterNetworkConnected(requireContext())
    }

    private fun setUpObserver() {
        progressbar?.setOnSeekBarChangeListener(object: SeekBar.OnSeekBarChangeListener{
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {}

            override fun onStartTrackingTouch(seekBar: SeekBar?) {}

            override fun onStopTrackingTouch(seekBar: SeekBar?) {
                if (getMediaPlayer()?.length != null && seekBar != null) {
                    getMediaPlayer()?.time = (getMediaPlayer()?.length!!* seekBar!!.progress)/100
                    updateProgressBar()
                }
            }
        })

        getViewModel()?.progress?.observe(viewLifecycleOwner, Observer {
            progressbar?.progress = it
        })

        progressDialog = ProgressDialog(context, R.style.AppAlertDialog)
        progressDialog?.setCanceledOnTouchOutside(false)
        getViewModel()?.isLoading?.observe(viewLifecycleOwner, Observer { isLoading->
            if (isLoading) {
                binding?.buffering!!.visibility = View.VISIBLE
            } else {
                binding?.buffering!!.visibility = View.INVISIBLE

                if(!fileName.contains(".avi")){
                    var isTrim = arguments?.getBoolean(AppConst.KEY_IS_TRIM)?: false
                    if (!isTrim && (exoPlayer!!.duration > MIN_TRIM_VIDEO_LENGTH)  && !isLocal()
                        && getViewModel()?.fileType != AppConst.TYPE_AUDIO) {
                        if (resources.configuration.orientation == Configuration.ORIENTATION_PORTRAIT&&!fileName.contains(".avi")) {
                            binding?.btnTrim?.visibility = View.VISIBLE
                        }
                    } else {
                        binding?.btnTrim?.visibility = View.GONE
                    }
                }

//                progressDialog?.dismiss()
            }
        })

        getViewModel()?.downloadBytes?.observe(viewLifecycleOwner, Observer { downloadBytes->
            if (getViewModel()?.totalByte != 0L) {
                if (getViewModel() != null) {
                    if (downloadDialog?.progress != 100) {
                        if (isDownloadActive()) {
                            downloadDialog?.show()
                            val progress = Utils.getByte(downloadBytes.toLong())+"/"+Utils.getByte(getFileSize())
                            downloadDialog?.setProgressNumberFormat(progress)
                        } else {
                            downloadDialog?.dismiss()
                            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                        }
                        downloadDialog?.progress = (downloadBytes*100/getViewModel()!!.totalByte).toInt()
                        if (downloadBytes != 0L && downloadDialog?.progress == 100) {
                            toastStatus(R.string.download_done)
                            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                        }
                    } else {
                        downloadDialog?.dismiss()
                        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                    }
                }
            }
        })

        getViewModel()?.isDownloading?.observe(viewLifecycleOwner, Observer { isDownloading->
            if (!isDownloading) {
                downloadDialog?.dismiss()
                clearScreenOn()
            }
        })

        getViewModel()?.fileCount?.observe(viewLifecycleOwner, Observer { fileCount ->
            if (fileCount == 0) goToBrowser()
        })

        getViewModel()?.isDownloadFail?.observe(viewLifecycleOwner, Observer { isDownloadFail->
            if (isDownloadFail) {
                downloadDialog?.dismiss()
                toastStatus(R.string.download_failed)
                clearScreenOn()
            }
        })

        getViewModel()?.isDeleting?.observe(viewLifecycleOwner, Observer { isDeleting ->
            if (!isDeleting) {
                toastStatus(R.string.done)
            }
        })
        getViewModel()?.isBuffering?.observe(viewLifecycleOwner, Observer { buffering ->
            if(buffering){
                binding?.buffering!!.visibility = View.VISIBLE
            } else{
                binding?.buffering!!.visibility = View.INVISIBLE
            }

        })
        binding?.btnTrim?.setOnClickListener {
            if (checkPermission(activity as MainActivity) == true) {
//                getViewModel()?.releasePlayer()
                exoPlayer!!.stop()
                exoPlayer!!.release()
                gotoTrimVideo()
            } else {
                trimVideo = true
                requestPermission = true
            }
        }

        getViewModel()?.playBtn?.observe(viewLifecycleOwner) {
            if(exoPlayer!=null){
                if (exoPlayer!!.isPlaying) {
                    exoPlayer!!.pause()
                    getViewModel()?.isPlaying!!.postValue(false)
                } else {
                    exoPlayer!!.play()
                    getViewModel()?.isPlaying!!.postValue(true)
                }
            }
        }
        getViewModel()?.nextBtn?.observe(viewLifecycleOwner) { next ->
            if (next) {
                exoPlayer!!.stop()
                if(!fileName.contains(".avi")){
                    initializePlayer(getViewModel()?.playUrl.toString(), true)
                }else{
                    convertVideo(requireContext(),getViewModel()?.playUrl!!,true)
                }
            }
        }
        getViewModel()?.preBtn?.observe(viewLifecycleOwner) { pre ->
            if (pre) {
                exoPlayer!!.stop()
                if(!fileName.contains(".avi")){
                    initializePlayer(getViewModel()?.playUrl.toString(), true)
                }else{
                    convertVideo(requireContext(),getViewModel()?.playUrl!!,true)
                }
            }
        }

        getViewModel()?.stopNow?.observe(viewLifecycleOwner) { stop ->
            if (stop) {
                exoPlayer!!.stop()
            }
        }

        getViewModel()?.fileName?.observe(viewLifecycleOwner, Observer { nowFileName->
            fileName = nowFileName
        })
    }

    private fun getFileSize(): Long {
        return getViewModel()?.totalByte?: 0L
    }

    private fun isDownloadActive(): Boolean {
        return getViewModel()?.isDownloadActive()?: false
    }
    @Throws(ClassCastException::class)
    private fun getVideoList() {
        var fileInfoArray = arguments?.getParcelableArray(AppConst.KEY_FILE_INFO_LIST) as Array<FileInfo>
        fileInfoArray.forEach {
            fileList.add(it)
        }
        setFileList(fileList)
    }

    private fun getPlayFileInfo() {
        var fileType = arguments?.getInt(AppConst.KEY_FILE_TYPE)
        var fileName = arguments?.getString(AppConst.KEY_FILE_NAME)
        fileSize = arguments?.getLong(AppConst.KEY_FILE_SIZE)?: 0L
        fileType?.apply { setFileType(fileType) }
        for (fileInfo in fileList) {
            if (fileInfo.name == fileName && !isResumePlay()) {
                if (fileInfo.getLastModified() == 0L) {
                    try {
                        val fileName = fileInfo.name.split(".")[0]
                        fileInfo.fileDateTime = AppPref.getFileModifiedTime(context, fileName)
                    } catch (e: Exception) {}
                }
//                fileName?.apply { getSource(fileInfo) }
                mediaFileUrlOrPath = getSource(fileInfo).toString()
            }
        }
    }


    private fun getSource(fileInfo: FileInfo):Uri {

        return getViewModel()?.setSource2(fileInfo)!!
    }

    private fun setFileList(list: ArrayList<FileInfo>) {
        getViewModel()?.fileList = list
    }

    private fun setFileType(type: Int) {
        getViewModel()?.fileType = type
    }

    private fun startPlay() {
        getViewModel()?.play()
    }

    private fun stop() {
        if (getMediaPlayer()?.isPlaying == true) pause()
        getMediaPlayer()?.stop()
    }

    private fun pause() {
        getViewModel()?.pause()
    }

    private fun isResumePlay(): Boolean {
        return getViewModel()?.time != 0L
    }

    private fun updateProgressBar() {
        getViewModel()?.updateProgressBar()
    }

    private fun cancelDownload() {
        getViewModel()?.cancelDownload()
    }

//    private fun getFileSize(): Long {
//        return getViewModel()?.totalByte?: 0L
//    }

    private fun initDownloadDialog() {
        downloadDialog = ProgressDialog(context, R.style.AppAlertDialog)
        downloadDialog?.setProgressStyle(ProgressDialog.STYLE_HORIZONTAL)
        downloadDialog?.max = 100
        downloadDialog?.setMessage(context?.getString(R.string.downloading))
        downloadDialog?.setCanceledOnTouchOutside(false)
        downloadDialog?.setButton(DialogInterface.BUTTON_NEGATIVE, context?.getString(R.string.cancel)) { _, _ ->
            downloadDialog?.dismiss()
            toastStatus(R.string.download_canceled)
            cancelDownload()
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            clearScreenOn()
        }
    }

    private fun downloadFile(newFileName: String = AppConst.EMPTY) {
        getViewModel()?.downloadFile(newFileName)
    }

//    private fun isDownloadActive(): Boolean {
//        return getViewModel()?.isDownloadActive()?: false
//    }

    private fun deleteFile() {
        var isTrim = arguments?.getBoolean(AppConst.KEY_IS_TRIM)?: false
        getViewModel()?.deleteFile()
    }

    private fun share() {
        isSharingFile = true
        getCurrentFilePath()?.let { (activity as MainActivity).share(it) }
    }

    private fun getCurrentFilePath(): String? {
        return getViewModel()?.getCurFilePath()
    }

    private fun hideDownloadBtn() {
        binding?.btnDownload?.visibility = View.GONE
    }

    private fun showShareBtn() {
        binding?.btnShare?.visibility = View.VISIBLE
    }

    private fun isLocal(): Boolean {
        return getViewModel()?.isDownload?: true
    }

    private fun getViewModel(): PlayerViewModel? {
        return playerViewModel
    }

    private fun getMediaPlayer(): MediaPlayer? {
        return getViewModel()?.mediaPlayer
    }

    private fun showAskDownloadDialog() {
        val dialog = context?.let { AlertDialog.Builder(it, R.style.AppAlertDialog) }
        dialog?.setTitle(context?.getString(R.string.ask_download))
        val fileName = getViewModel()?.getCurFileName()?.let { FileNameUtils.getDisplayName(it) }
        dialog?.setMessage(fileName)
        dialog?.setPositiveButton(context?.getString(R.string.yes)) { _, _ ->
            prepareDownload()
            if (DPBInfo.config.isFileNameEditable) {
                showEditNameDialog()
            } else {
                downloadFile()
            }
        }
        dialog?.setNegativeButton(context?.getString(R.string.no)) { _, _ -> }
        dialog?.show()
    }

    private fun showEditNameDialog() {
        getViewModel()?.getCurFileName()?.apply {
            try {
                val fileName = this.split(".")[0]
                val extension = this.split(".")[1]
                var dialog = object: RenameDialog(requireContext()) {
                    override fun onConfirm(newFileName: String) {
                        downloadFile("$newFileName.$extension")
                        AppPref.setHasEditedVideo(context, true)
                    }
                }
                if (fileName != null) {
                    dialog.show(fileName)
                }
            } catch (e: Exception) {}
        }
    }

    private fun prepareDownload() {
//        pause()
        exoPlayer!!.pause()
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LOCKED
        initDownloadDialog()
        keepScreenOn()
    }

    private fun showAskDeleteDialog() {
        val dialog = context?.let { AlertDialog.Builder(it, R.style.AppAlertDialog) }
        dialog?.setTitle(context?.getString(R.string.ask_delete))
        dialog?.setPositiveButton(context?.getString(R.string.yes)) { _, _ ->
//            stop()
            exoPlayer!!.stop()
            deleteFile()
        }
        dialog?.setNegativeButton(context?.getString(R.string.no)) { _, _ -> }
        dialog?.show()
    }

    private fun showNoInternetDialog() {
        val message = context?.resources?.getString(R.string.make_sure_internet)
        context?.apply {
            val builder = AlertDialog.Builder(requireContext())
            val dialog = builder.create()
            dialog?.setMessage(message)
            dialog?.setIcon(ResourcesCompat.getDrawable(resources, R.drawable.ic_tab_sharelink_lightgrey, null))
            dialog?.setButton(DialogInterface.BUTTON_POSITIVE, requireContext().resources.getString(R.string.yes)) { _, _ -> share() }
            dialog?.setButton(DialogInterface.BUTTON_NEGATIVE, requireContext().resources.getString(R.string.no)) { dialog, _ -> dialog.cancel() }
            dialog?.setCanceledOnTouchOutside(false)
            dialog?.setCancelable(true)
            dialog.show()
        }
    }

    private fun toastStatus(msgId: Int) {
        var toast = Toast()
        context?.apply { toast.show(this, this.resources.getString(msgId)) }
    }

    private fun goToBrowser() {
//        if (getMediaPlayer()?.isPlaying == true) pause()
        val isDownload = arguments?.getBoolean(AppConst.KEY_IS_DOWNLOAD)?: false
        var isTrim = arguments?.getBoolean(AppConst.KEY_IS_TRIM)?: false
        val isTypeC = arguments?.getBoolean(AppConst.KEY_IS_TYPE_C)?: false
        if (isTrim || isDownload) {
            hideDropdownUI()
            if (isTrim) {
                (activity as MainActivity).updateDrawer(R.id.nav_download)
                findNavController().navigate(R.id.nav_download)
            } else if(isTypeC){
                (activity as MainActivity).updateDrawer(R.id.nav_dpb10)
                findNavController().navigate(R.id.nav_dpb10)
            }else {
                (activity as MainActivity).updateDrawer(R.id.nav_download)
                findNavController().popBackStack()
            }
        } else {
            binding?.btnBack?.isClickable = false
            hideDropdownUI()
            findNavController().popBackStack()
        }
    }

    private fun gotoHome() {
        getViewModel()?.releasePlayer()
        if (isAdded) {
            if (DPBInfo.model != AppConst.EMPTY && DPBInfo.hasBluetooth) {
                findNavController().navigate(R.id.action_global_to_home)
            } else if(binding?.viewModel!!.isTypeC){
                findNavController().navigate(R.id.nav_history)
            } else {
                findNavController().navigate(R.id.nav_home_wifi)
            }
        }
    }

    private fun autoHidePanel() {
        Handler(Looper.getMainLooper()).postDelayed({
            if (isVisible) showControlPanel(false)
        }, Time.DELAY_HIDE_PANEL)
    }

    private fun showControlPanel(value: Boolean) {
        showPanel = value
        if (isAdded) {
            if (value) {
                binding?.viewVideoInfo?.visibility = View.VISIBLE
                binding?.panel?.visibility = View.VISIBLE
                showSystemBar(requireActivity())
                autoHidePanel()
            } else {
                binding?.viewVideoInfo?.visibility = View.INVISIBLE
                binding?.panel?.visibility = View.INVISIBLE
                hideSystemBar(requireActivity())
            }
        }
    }

    private fun cancelProgressObserver() {
        getViewModel()?.cancelProgressObserver()
    }

    private fun getVideoLength() : Long {
        return getViewModel()?.mediaPlayer?.length?: 0
    }

    private fun hideSystemBar(activity: Activity) {
        val decorView = activity.window.decorView
        val uiOptions = (View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                //or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                //or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION // hide nav bar
                or View.SYSTEM_UI_FLAG_FULLSCREEN // hide status bar
                or View.SYSTEM_UI_FLAG_IMMERSIVE)
        decorView.systemUiVisibility = uiOptions
    }

    private fun showSystemBar(activity: Activity) {
        val decorView = activity.window.decorView
        val uiOptions = (View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN)
        decorView.systemUiVisibility = uiOptions
    }

    private fun checkPermission(activity: MainActivity) : Boolean? {
        return getViewModel()?.checkPermission(activity)
    }

    private fun logScreenView(screenName: String) {
        context?.let { Firebase.logScreenView(it, screenName) }
    }

    private fun registerReceiver() {
        context?.let {
            eventReceiver = object : BroadcastReceiver() {
                override fun onReceive(contxt: Context?, intent: Intent?) {
                    if (intent != null && intent?.action == AppConst.KEY_EVENT) {
                        var action = intent?.getStringExtra(AppConst.KEY_ACTION)
                        Log.d(TAG, "onReceive $action")
                        if (!isLocal()) {
                            when (action) {
                                AppConst.ACTION_SOCKET_DISCONNECTED -> {
                                    onDisconnected()
                                }
                                AppConst.ACTION_CAMERA_DISCONNECT -> {
                                    onDisconnected()
                                }
                            }
                        }
                    } else if (intent != null && intent?.action == AppConst.DPB_EVENT) {
                        var event = intent?.getStringExtra(AppConst.EVENT)
                        when (event) {
                            Event.PERMISSION_GRANTED_STORAGE -> onWritePermissionGranted()
                            Event.BLUETOOTH_DISCONNECT       -> gotoHome()
                        }
                    }
                }
            }
            usbReceiver = object : BroadcastReceiver() {
                override fun onReceive(context: Context, intent: Intent) {
                    val action = intent.action
                    if (UsbManager.ACTION_USB_DEVICE_DETACHED == action){
                        getViewModel()?.releasePlayer()
                        gotoHome()
                    }
                }
            }
            LocalBroadcastManager.getInstance(it).registerReceiver(
                eventReceiver as BroadcastReceiver,
                IntentFilter(
                    AppConst.KEY_EVENT
                ),
            )
            LocalBroadcastManager.getInstance(it).registerReceiver(eventReceiver as BroadcastReceiver, IntentFilter(
                AppConst.DPB_EVENT)
            )
        }
    }

    private fun unregisterReceiver() {
        if (context != null && eventReceiver != null) {
            LocalBroadcastManager.getInstance(requireContext()).unregisterReceiver(eventReceiver!!)
        }
    }

    private fun onDisconnected() {
//        if (getMediaPlayer()?.isPlaying == true) pause()
        exoPlayer!!.stop()
        exoPlayer!!.release()
        gotoHome()
    }

    private fun gotoTrimVideo() {
        goPass = false
        goTrim = true
        var fileType = arguments?.getInt(AppConst.KEY_FILE_TYPE)?: 0
        var fileName = getViewModel()?.getCurFileName()
        if (fileName != null) {
            var bundle = Bundle()
            bundle.putString(AppConst.KEY_FILE_NAME, fileName)
            bundle.putInt(AppConst.KEY_FILE_TYPE, fileType)
            bundle.putLong(AppConst.KEY_FILE_SIZE, fileSize)
            if(DPBInfo.model== Model.DPB10C||DPBInfo.model== Model.DPB10D){
                bundle.putString(AppConst.KEY_FILE_PATH, getViewModel()?.usbPath)
            }
            bundle.putBoolean(AppConst.KEY_IS_DOWNLOAD, getViewModel()?.isDownload?: false)
            bundle.putBoolean(AppConst.KEY_IS_TYPE_C, getViewModel()?.isTypeC?: false)
            findNavController().navigate(R.id.nav_trim_video, bundle)
        }
    }

    private fun hideDropdownUI() {
        (activity as MainActivity).hideDropdownUI()
    }

    private fun onWritePermissionGranted() {
        requestPermission = false
        if (trimVideo) {
            getViewModel()?.releasePlayer()
            gotoTrimVideo()
        } else {
            showAskDownloadDialog()
        }
    }

    private fun keepScreenOn() {
        val mainActivity = activity as? MainActivity
        mainActivity?.keepScreenOn()
    }

    private fun clearScreenOn() {
        val mainActivity = activity as? MainActivity
        mainActivity?.clearScreenOn()
    }
}