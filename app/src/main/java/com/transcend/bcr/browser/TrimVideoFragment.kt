package com.transcend.bcr.browser

import android.annotation.SuppressLint
import android.app.ProgressDialog
import android.content.*
import android.content.pm.ActivityInfo
import android.os.Bundle
import android.os.Parcelable
import android.util.Log
import androidx.activity.OnBackPressedCallback
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.Observer
import androidx.lifecycle.ViewModelProvider
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import org.videolan.libvlc.MediaPlayer

import android.widget.LinearLayout
import kotlinx.coroutines.*
import java.lang.Exception
import java.util.*
import kotlin.collections.ArrayList
import kotlin.concurrent.fixedRateTimer
import kotlin.math.ceil
import android.content.Intent
import android.util.DisplayMetrics
import androidx.appcompat.app.AlertDialog
import android.content.DialogInterface
import android.net.Uri
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.view.*
import android.widget.ProgressBar
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.activityViewModels
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ConcatenatingMediaSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.AdaptiveTrackSelection
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.exoplayer.trackselection.ExoTrackSelection
import androidx.media3.exoplayer.trackselection.MappingTrackSelector.MappedTrackInfo
import androidx.media3.ui.PlayerView
import com.transcend.bcr.R
import com.transcend.bcr.browser.view.RenameDialog
import com.transcend.bcr.command.Firebase
import com.transcend.bcr.constant.AppConst
import com.transcend.bcr.constant.Time
import com.transcend.bcr.data.FileInfo
import com.transcend.bcr.databinding.FragmentTrimVideoBinding
import com.transcend.bcr.home.DPBInfo
import com.transcend.bcr.home.MainActivity
import com.transcend.bcr.preference.AppPref
import com.transcend.bcr.settings.dialog.PasswordDialog
import com.transcend.bcr.utils.DiskUtils
import com.transcend.bcr.utils.FileNameUtils
import com.transcend.bcr.utils.UsbUtils
//import com.transcend.bcr.view.TrimVideoView
import java.io.File
import com.example.ryderlibrary.TrimVideoView
import com.transcend.bcr.home.MainViewModel
import java.net.HttpURLConnection
import java.net.URL

//
@UnstableApi
class TrimVideoFragment : Fragment(), TrimVideoView.TrimRangeListener {
    private val TAG = "TrimVideo"
    private var binding: FragmentTrimVideoBinding? = null
    private var viewModel: TrimVideoViewModel? = null
    private var eventReceiver: BroadcastReceiver? = null

    private var thumbnailAdapter: ThumbnailAdapter? = null
    private var trimVideoView: TrimVideoView? = null
    private var recyclerView: RecyclerView? = null
    private var progress: View? = null

    private var trimStartTime = 0
    private var trimEndTime = 0
    private var thumbnailStartPos = 0
    private var frameSampleRate = 5
    private var isTrimMode = false
    private var fileType = 0
    private var fileName = AppConst.EMPTY
    private var newFileName = AppConst.EMPTY
    private var fileSize = 0L
    private var usbPath = ""
    private var isTypeC = false
    private var isInitPlay = true
    private var hasResetTrimRange = false

    private var progressTimer: Timer? = null
    private var recyclerViewState: Parcelable? = null

    private var scope = CoroutineScope(Dispatchers.Main)
    private var exoPlayer: ExoPlayer? = null
    private var playerView: PlayerView? = null
    private val playbackPosition = C.TIME_UNSET
    private var hasRetried = false
    var isEndReached = false
    var finishLoad = false
    private val mainViewModel: MainViewModel by activityViewModels()

    var defaultTrackSelector: DefaultTrackSelector? = null
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        viewModel = ViewModelProvider(this).get(TrimVideoViewModel::class.java)
        getViewModel()?.isDownload = arguments?.getBoolean(AppConst.KEY_IS_DOWNLOAD) ?: false
        logScreenView("Trim Video")
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        binding = FragmentTrimVideoBinding.inflate(inflater, container, false)
        binding?.lifecycleOwner = this
        binding?.viewModel = viewModel

        progress = LayoutInflater.from(activity).inflate(R.layout.view_video_progress, null)
        setUpBtn()
        setUpObserver()
//        setUpPlayer()
        setUpListener()

        fileType = arguments?.getInt(AppConst.KEY_FILE_TYPE) ?: 0
        fileName = arguments?.getString(AppConst.KEY_FILE_NAME) ?: ""
        fileSize = arguments?.getLong(AppConst.KEY_FILE_SIZE) ?: 0L
        binding?.viewModel!!.isTypeC = arguments?.getBoolean(AppConst.KEY_IS_TYPE_C) ?: false
        if (binding?.viewModel!!.isTypeC) {
            usbPath = arguments?.getString(AppConst.KEY_FILE_PATH) ?: ""
            UsbUtils.uri = usbPath
        }

        fileType?.apply { setFileType(fileType) }
        fileName?.apply { setSource(fileName, fileType) }
        playerView = binding?.root!!.findViewById(R.id.exo_player_view)
        initTrimView()
        return binding?.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setSource()
        if (binding?.viewModel!!.isTypeC) {
            initializePlayer(usbPath)
        } else {
            initializePlayer(getViewModel()?.getTempPlayUrl(fileName).toString())
        }
        activity?.onBackPressedDispatcher?.addCallback(
            viewLifecycleOwner,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {}
            })
    }

    override fun onResume() {
        super.onResume()
        setUpSystemUI()
        registerReceiver()
    }

    override fun onStop() {
        super.onStop()
        pause()
        getMediaPlayer()?.detachViews()
    }

    override fun onPause() {
        super.onPause()
        unregisterReceiver()
        cancelProgressObserver()
        getViewModel()?.stopFFmpeg()
        hideDropdownUI()
        progressTimer?.cancel()
        scope.cancel()
    }

    private fun setUpSystemBar() {
        activity?.apply {
            mainViewModel.updateStatusBarColor(R.color.colorAccent)
        }
    }

    private fun setUpSystemUI() {
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        activity?.window?.navigationBarColor =
            ContextCompat.getColor(requireActivity(), R.color.black)
        setUpSystemBar()
    }

    private fun initializePlayer(path: String) {

        val videoTrackSelectionFactory: ExoTrackSelection.Factory =
            AdaptiveTrackSelection.Factory()

        defaultTrackSelector = DefaultTrackSelector(requireContext(), videoTrackSelectionFactory)

        defaultTrackSelector!!.setParameters(
            defaultTrackSelector!!.getParameters().buildUpon()
                .setPreferredTextLanguage("en")
                .build()
        )


        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                3000,
                50000,
                1000,
                1000
            )
            .build()

        exoPlayer = ExoPlayer.Builder(requireContext())
            .setTrackSelector(defaultTrackSelector!!)
            .setLoadControl(loadControl)
            .build()


        if (getViewModel()?.isTypeC!! || getViewModel()?.isDownload!!) {
            val mediaSource = ConcatenatingMediaSource(
                DefaultMediaSourceFactory(requireContext()).createMediaSource(MediaItem.fromUri(path))
            )
            exoPlayer!!.setMediaSource(mediaSource)
        } else {
            Thread {
                try {
                    Handler(Looper.getMainLooper()).post {
                        val mediaItem = MediaItem.Builder()
                            .setUri(Uri.parse(path))
                            .setMediaMetadata(
                                MediaMetadata.Builder()
                                    .build()
                            )
                            .build()
                        exoPlayer!!.setMediaItem(mediaItem)
                    }
                } catch (e: Exception) {
                }
            }.start()
        }

        val settingsButton = playerView!!.findViewById<View>(R.id.exo_settings)
        settingsButton.visibility = View.GONE
        playerView!!.setPlayer(exoPlayer)

        exoPlayer!!.prepare()

        if (playbackPosition != C.TIME_UNSET) {
            exoPlayer!!.seekTo(playbackPosition)
        }
        exoPlayer!!.addListener(object : Player.Listener {
            @SuppressLint("SetTextI18n")
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_BUFFERING) {
                }
                if (playbackState == Player.STATE_READY) {
                    playerView!!.setVisibility(View.VISIBLE)
                    getViewModel()?.exoDuration = exoPlayer!!.duration
                    if(!finishLoad){
                        getViewModel()?.isLoadingVideo!!.postValue(false)
                        finishLoad = true
                    }
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                if (error.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED && !hasRetried) {
                    val trackSelectionParameters: TrackSelectionParameters =
                        exoPlayer!!.getTrackSelectionParameters()
                            .buildUpon()
                            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                            .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                            .build()
                    exoPlayer!!.setTrackSelectionParameters(trackSelectionParameters)
                    exoPlayer!!.prepare()
                    hasRetried = true
                } else {
                    playerView!!.setVisibility(View.GONE)
                    exoPlayer!!.stop()
                    exoPlayer!!.release()
                }
            }
        })
        exoPlayer!!.addListener(object : Player.Listener {
            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {}
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (isPlaying) {
                    val handler = Handler(Looper.getMainLooper())
                    handler.postDelayed(object : Runnable {
                        override fun run() {
                            if (exoPlayer!!.currentPosition >= trimEndTime * 1000L) {
                                exoPlayer!!.pause()
                                isEndReached = true
                                binding?.btnPlay?.setImageResource(R.drawable.ic_play)
                            } else {
                                handler.postDelayed(this, 100)  // 每100毫秒檢查一次
                            }
                        }
                    }, 100)
                }
            }
        })

        exoPlayer!!.repeatMode = Player.REPEAT_MODE_OFF
        exoPlayer!!.playWhenReady = false
        playerView!!.setControllerShowTimeoutMs(2000)

    }

    private fun setUpBtn() {
        binding?.btnCancel?.setOnClickListener {
            exoPlayer!!.stop()
            exoPlayer!!.release()
            goToBrowser()
        }

        binding?.btnTrim?.setOnClickListener {
            if (checkPermission(activity as MainActivity) == true) {
                askKeepAudioData()
            }
        }

        binding?.btnPlay?.setOnClickListener {
            if (isInitPlay) {
                binding?.btnPlay?.setImageResource(R.drawable.ic_pause)
                startProgressUpdater()
                viewModel?.seek(trimStartTime * 1000L)
                exoPlayer!!.play()
                isInitPlay = false
            } else {
                if (exoPlayer!!.isPlaying) {
                    binding?.btnPlay?.setImageResource(R.drawable.ic_play)
                    exoPlayer!!.pause()
                    isEndReached = false
                } else {
                    binding?.btnPlay?.setImageResource(R.drawable.ic_pause)
                    if (isEndReached) {
                        viewModel?.seek(trimStartTime * 1000L)
                    }
                    exoPlayer!!.play()
                }
            }
        }
        binding?.btnCamera?.setOnClickListener {
            showEditNameDialog(removeAudio = false, isVideo = false)
        }
    }

    private fun hideOptionBtn() {
        var totalLength = exoPlayer!!.duration
        val maxVisibleThumbnailCount = 6
        val visibleTrimLength = frameSampleRate * maxVisibleThumbnailCount * 1000
        if (visibleTrimLength < 12 * 1000 ) {
            binding?.btn10s?.visibility = View.GONE
        }
        if (visibleTrimLength < 24 * 1000 ) {
            binding?.btn20s?.visibility = View.GONE
        }
        if (visibleTrimLength < 36 * 1000) {
            binding?.btn30s?.visibility = View.GONE
        }
    }
    var myPosition = 0
    var processDialog: ProgressDialog? = null

    private fun setUpObserver() {
        val loadingDialog = ProgressDialog(context, R.style.AppAlertDialog)
        loadingDialog.setMessage(context?.getString(R.string.please_wait))

        getViewModel()?.isLoadingVideo?.observe(viewLifecycleOwner, Observer { isLoadingVideo ->
            if (isLoadingVideo) {
                loadingDialog.show()
            } else {
                loadingDialog.dismiss()
                frameSampleRate = exoPlayer!!.duration.let { getSampleRate(it) } ?: 1
                hideOptionBtn()
                trimVideoView?.setVideoLength(exoPlayer!!.duration)
                trimVideoView?.setFrameSampleRate(frameSampleRate)
                setTrimStartTime(0)
                setMaxTrimRange()
                trimEndTime = trimVideoView?.getEndTime() ?: 0
                thumbnailAdapter?.clear()
                getThumbnails()

            }
        })

        processDialog = ProgressDialog(context, R.style.AppAlertDialog)
        processDialog!!.setCanceledOnTouchOutside(false)
        processDialog!!.setMessage(context?.getString(R.string.msg_please_wait))
        processDialog!!.setOnKeyListener { _, keyCode, _ ->
            if (keyCode == KeyEvent.KEYCODE_BACK) {
            }
            true
        }

        getViewModel()?.isGettingThumbnail?.observe(
            viewLifecycleOwner,
            Observer { isGettingThumbnail ->
                if (isGettingThumbnail) {
                    processDialog!!.show()
                    binding?.viewTrim?.visibility = View.VISIBLE
                    binding?.btnPlay?.visibility = View.VISIBLE
                    binding?.btnCamera?.visibility = View.VISIBLE
                    binding?.btnCancel?.visibility = View.VISIBLE
                    binding?.btnTrim?.visibility = View.VISIBLE
                    binding?.panelOption?.visibility = View.VISIBLE
                }
            })

        getViewModel()?.myGettingThumbnail?.observe(viewLifecycleOwner) { bitmap ->
            activity?.runOnUiThread(Runnable {
                thumbnailAdapter?.updateThumb(getViewModel()?.thumbnailsCount!!.toInt(),myPosition, bitmap) // 更新指定位置的圖片
                myPosition++
            })
            if(exoPlayer!!.duration.div(1000)>50){
                if(myPosition>=5){
                    processDialog!!.dismiss()
                }
            }else{
                if(myPosition==3){
                    processDialog!!.dismiss()
                }
            }
        }

        getViewModel()?.isVideoEnd?.observe(viewLifecycleOwner) { isVideoEnd ->
            if (isVideoEnd) {
                onVideoEnd()
            }
        }

        getViewModel()?.exoSeek?.observe(viewLifecycleOwner) { seekTo ->
            if (exoPlayer!!.isCurrentMediaItemSeekable) {
                exoPlayer!!.seekTo(seekTo)
            }
        }

        val downloadDialog = ProgressDialog(context, R.style.AppAlertDialog)
        downloadDialog.setProgressStyle(ProgressDialog.STYLE_HORIZONTAL)
        downloadDialog.max = 100
        downloadDialog.setMessage(context?.getString(R.string.downloading))
        downloadDialog.setCanceledOnTouchOutside(false)
        downloadDialog.setButton(
            DialogInterface.BUTTON_NEGATIVE,
            context?.getString(R.string.cancel)
        ) { _, _ ->
            run {
                getViewModel()?.stopFFmpeg()
                clearScreenOn()
            }
        }
        downloadDialog.setProgressNumberFormat("")

        getViewModel()?.isProcessFail?.observe(viewLifecycleOwner) { isProcessFail ->
            if (isProcessFail) {
                popFailDialog()
                clearScreenOn()
                downloadDialog.dismiss()
            }
        }
        getViewModel()?.trimProgress?.observe(viewLifecycleOwner, Observer { trimProgress ->
            if (getViewModel() != null) {
                downloadDialog.progress = trimProgress
                if (trimProgress == 100) {
                    downloadDialog.dismiss()
                    clearScreenOn()
                }
            }
        })

        getViewModel()?.isProcessVideo?.observe(viewLifecycleOwner) { isProcessVideo ->
            if (isProcessVideo) {
                downloadDialog.show()
            } else {
                if (isTrimMode) {
                    processDialog!!.dismiss()
                    onTrimmedVideo(newFileName)
                }
            }
        }

        getViewModel()?.isProcessImage?.observe(viewLifecycleOwner) { isProcessImage ->
            processDialog!!.dismiss()
            if (isProcessImage) {
                context?.apply {
                    try {
                        val toast = com.transcend.bcr.view.Toast()
                        context?.apply { toast.show(this, this.resources.getString(R.string.download_done)) }
                    } catch (_: Exception) {}
                }
            } else {
                context?.apply {
                    try {
                        val toast = com.transcend.bcr.view.Toast()
                        context?.apply { toast.show(this, this.resources.getString(R.string.download_failed)) }
                    } catch (_: Exception) {}
                }
            }
        }
    }

    private fun setSource() {
        fileType?.apply { setFileType(fileType) }
        fileName?.apply { setSource(this, fileType) }
    }

    private fun setSource(fileName: String, type: Int = AppConst.TYPE_VIDEO_NORMAL) {
        getViewModel()?.setSource2(fileName, type)
    }

    private fun setFileType(type: Int) {
        getViewModel()?.fileType = type
    }

    private fun pause() {
        exoPlayer!!.pause()
        getViewModel()?.pause()
    }

    private fun isLocal(): Boolean {
        return getViewModel()?.isDownload ?: true
    }

    private fun askKeepAudioData() {
        val dialog = context?.let { AlertDialog.Builder(it, R.style.AppAlertDialog) }
        dialog?.setTitle(context?.getString(R.string.trim_video_mute))
        dialog?.setPositiveButton(context?.getString(R.string.yes)) { _, _ -> prepareTrimVideo(true) }
        dialog?.setNegativeButton(context?.getString(R.string.no)) { _, _ -> prepareTrimVideo(false) }
        dialog?.show()
    }

    private fun prepareTrimVideo(removeAudio: Boolean) {
        if (DPBInfo.config.isFileNameEditable) {
            if (DPBInfo.cgaPassword != "0") {
                showPasswordDialog(false, removeAudio)
            } else {
                showEditNameDialog(removeAudio,true)
            }
        } else {
            newFileName = fileName.replace(".MP4", "_Clip.MP4").replace(".MOV", "_Clip.MOV")
            startTrimVideo(removeAudio)
        }
    }

    private fun showPasswordDialog(state: Boolean, removeAudio: Boolean) {
        var dialog = object : PasswordDialog(requireContext(), state) {
            override fun onApply(result: String) {
                if (result == DPBInfo.cgaPassword) {
                    showEditNameDialog(removeAudio,true)
                } else {
                    showPasswordDialog(true, removeAudio)
                }
            }
        }
        dialog.show()
    }

    private fun showEditNameDialog(removeAudio: Boolean,isVideo: Boolean) {
        try {
            val name = fileName.split(".")[0]
            val extension = fileName.split(".")[1]

            var dialog = object : RenameDialog(requireContext()) {
                override fun onConfirm(newName: String) {
                    if(isVideo){
                        newFileName = "$newName.$extension"
                        startTrimVideo(removeAudio, newFileName)
                        AppPref.setHasEditedVideo(context, true)
                        AppPref.setFileModifiedTime(
                            context,
                            newName,
                            FileNameUtils.getLastModified(fileName)
                        )
                    }else{
                        newFileName = newName
                        processDialog!!.show()
                        getViewModel()?.startScreenshot(
                            exoPlayer!!.currentPosition.div(1000).toInt(),
                            newFileName
                        )
                    }

                }
            }
            if(isVideo){
                newFileName = "${name}_Clip.$extension"
                dialog.show(name + "_Clip")
            }else{
                newFileName = generateUniqueFileName("${name}_Clip")
                dialog.show(newFileName)
            }
        } catch (e: Exception) {
        }
    }

    fun generateUniqueFileName(basePath: String): String {
        var fileIndex = 0
        val root = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM)
        var dir = root.path + AppConst.DIR_DRIVEPROBODY
        var uniqueFilePath =basePath
        while (File("$dir$uniqueFilePath.jpg").exists()) {
            fileIndex++
            uniqueFilePath = "${basePath}_$fileIndex"
        }
        return uniqueFilePath
    }

    private fun getViewModel(): TrimVideoViewModel? {
        return viewModel
    }

    private fun getMediaPlayer(): MediaPlayer? {
        return getViewModel()?.mediaPlayer
    }

    private fun goToBrowser() {
        findNavController().popBackStack()
    }

    private fun gotoDeviceHistory() {
        findNavController().navigate(R.id.nav_history)
    }

    private fun cancelProgressObserver() {
        getViewModel()?.cancelProgressObserver()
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
                    }
                }
            }
            LocalBroadcastManager.getInstance(it).registerReceiver(
                eventReceiver as BroadcastReceiver, IntentFilter(
                    AppConst.KEY_EVENT
                )
            )
        }
    }

    private fun unregisterReceiver() {
        if (context != null && eventReceiver != null) {
            LocalBroadcastManager.getInstance(requireContext()).unregisterReceiver(eventReceiver!!)
        }
    }

    private fun onDisconnected() {
        if (exoPlayer!!.isPlaying) pause()
        exoPlayer!!.stop()
        exoPlayer!!.release()
        gotoDeviceHistory()
    }

    private fun setUpListener() {
        binding?.btn10s?.setOnClickListener {
            setTrimRange(10)
        }
        binding?.btn20s?.setOnClickListener {
            setTrimRange(20)
        }
        binding?.btn30s?.setOnClickListener {
            setTrimRange(30)
        }
    }

    private fun setTrimRange(time: Int) {
        try {
            var extendTime = time
            var videoLength = exoPlayer!!.duration.div(1000)
            if (videoLength != 0L) {
                if (trimStartTime + extendTime > videoLength!!) {
                    extendTime = videoLength.toInt() - trimStartTime
                }
            }
            trimVideoView?.setTrimRange(time)
            trimEndTime = trimStartTime + extendTime
            stopPlaying()
        } catch (e: Exception) {
        }
    }

    private fun initTrimView() {
        if (activity != null) {

            val extraPadding = (DPBInfo.screen * 0.25).toInt() // 1/4 螢幕寬度
            thumbnailAdapter = ThumbnailAdapter(activity)
            recyclerView = binding?.recyclerView
            recyclerView?.clipToPadding = false
            recyclerView?.setPadding(extraPadding,context?.resources?.getDimension(R.dimen.trim_video_view_padding)?.toInt() ?: 0
                , extraPadding, 0)
            recyclerView?.layoutManager = LinearLayoutManager(
                activity,
                LinearLayoutManager.HORIZONTAL,
                false
            )
            recyclerView?.addOnScrollListener(onScrollListener)
            thumbnailAdapter?.initializeList(18)
            recyclerView?.adapter = thumbnailAdapter
            thumbnailAdapter?.notifyDataSetChanged()
        }
        trimVideoView = binding?.trimVideoView
        trimVideoView?.setListener(this)
        getViewModel()?.maxVisibleThumbnailCount = getMaxVisibleThumbnailCount()
    }

    override fun onStartTimeChanged(time: Int) {
        trimStartTime = time
        trimVideoView?.apply {
            exoPlayer!!.pause()
            getViewModel()?.seekForBrowsing(this.getStartTime() * 1000L)
            binding?.viewTrim?.removeView(progress)
            binding?.btnPlay?.setImageResource(R.drawable.ic_play)
            onVideoEnd()
            setSeekMode()
        }
    }

    override fun onEndTimeChanged(time: Int) {
        trimEndTime = time
        trimVideoView?.apply {
            exoPlayer!!.pause()
            getViewModel()?.seekForBrowsing(this.getEndTime() * 1000L)
            binding?.viewTrim?.removeView(progress)
            binding?.btnPlay?.setImageResource(R.drawable.ic_play)
            onVideoEnd()
            setSeekMode()
        }
    }

    override fun onTimeChanged(startTime: Int, endTime: Int) {
        onStartTimeChanged(startTime)
        trimEndTime = endTime
    }

    private var onScrollListener = object : RecyclerView.OnScrollListener() {
        override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
            super.onScrolled(recyclerView, dx, dy)
            if (dx != 0 ) {
                calcScrollXDistance()
                val layoutManager = recyclerView?.layoutManager as LinearLayoutManager
                val positionLast = layoutManager.findLastVisibleItemPosition()
                if (positionLast + 1 == thumbnailAdapter?.itemCount) {
//                    onLastFrameLoaded()
                }
                isInitPlay = true
            }
        }
    }

    private fun calcScrollXDistance(): Int {
        val layoutManager = recyclerView?.layoutManager as LinearLayoutManager
        val position = layoutManager.findFirstVisibleItemPosition()
        val firstVisibleChildView = layoutManager.findViewByPosition(position)
        if (firstVisibleChildView != null) {
            val itemWidth = firstVisibleChildView.width
            if (trimVideoView != null) {
                trimVideoView?.onTimelineScrolled(
                    position * frameSampleRate,
                    firstVisibleChildView.left
                )
            }
            return position * itemWidth - firstVisibleChildView.left
        } else {
            return 0
        }
    }

    private fun setTrimStartTime(startTimeInMillis: Long?) {
        trimStartTime =
            if (startTimeInMillis != null && startTimeInMillis > 0) (startTimeInMillis / 1000).toInt() else 0
        if (trimVideoView != null) {
            trimVideoView?.updateFirstThumbnailTime(trimStartTime)
        }
    }

    private fun getThumbnails() {
//        pause()
        isTrimMode = true
        recyclerViewState = recyclerView?.layoutManager?.onSaveInstanceState()
        getViewModel()?.getThumbnails(frameSampleRate)
    }

    private fun startTrimVideo(removeAudio: Boolean, trimFileName: String = AppConst.EMPTY) {
        pause()
        onVideoEnd()
        keepScreenOn()
        try {
            var videoLength = exoPlayer!!.duration.div(1000)
            if (videoLength != 0L) {
                var estimateSize = (fileSize * (trimEndTime - trimStartTime)) / videoLength!!
                if (DiskUtils.isStorageSpaceEnough(estimateSize)) {
                    getViewModel()?.startTrimVideo(
                        trimStartTime,
                        trimEndTime - trimStartTime,
                        removeAudio,
                        trimFileName
                    )
                }
            }
        } catch (e: Exception) {
            clearScreenOn()
        }
    }

    private fun onTrimmedVideo(path: String) {
        var fileInfoList = ArrayList<FileInfo>()
        fileInfoList.add(FileInfo(path, AppConst.TYPE_VIDEO_NORMAL, 0))
        context?.let { AppPref.setHasTrimmedVideo(it, true) }
        var bundle = Bundle()
        bundle.putBoolean(AppConst.KEY_IS_DOWNLOAD, true)
        bundle.putBoolean(AppConst.KEY_IS_TRIM, true)
        bundle.putParcelableArray(AppConst.KEY_FILE_INFO_LIST, fileInfoList.toTypedArray())
        bundle.putString(AppConst.KEY_FILE_NAME, path)
        gotoPlayer(bundle)
    }

    private fun onVideoEnd() {
        binding?.viewTrim?.removeView(progress)
        progressTimer?.cancel()
        isInitPlay = true
        binding?.btnPlay?.setImageDrawable(context?.let {
            ContextCompat.getDrawable(
                it,
                R.drawable.ic_play
            )
        })
    }

    private fun gotoPlayer(bundle: Bundle) {
        (activity as MainActivity).updateDrawer()
        findNavController().navigate(R.id.nav_player, bundle)
    }

    private fun getSampleRate(length: Long): Int {
        return when (length / 1000) {
            in 10..12 -> 1
            in 13..18 -> 2
            in 19..24 -> 10
            in 25..36 -> 10
            in 37..70 -> 10
            in 71..120 -> 10
            in 121..240 -> 10
            else -> 10
        }
    }

    private fun checkPermission(activity: MainActivity): Boolean? {
        return getViewModel()?.checkPermission(activity)
    }

    private fun hideDropdownUI() {
        (activity as MainActivity).hideDropdownUI()
    }

    private fun stopPlaying() {
        exoPlayer!!.pause()
        onVideoEnd()
    }

    private fun startProgressUpdater() {
        progressTimer =
            fixedRateTimer("ProgressUpdater", false, 0, Time.INTERVAL_UPDATE_VIDEO_PROGRESS) {
                scope.launch(Dispatchers.Main) {
                    try {
                        if (exoPlayer!!.isPlaying) {
                            updateUI()
                        }
                    } catch (e: Exception) {
                    }
                }
            }
    }

    private fun updateUI() {
        var marginLeft = binding?.trimVideoView?.startTimePos ?: 0
        updateVideoProgress(marginLeft, exoPlayer!!.currentPosition)
    }

    private fun updateVideoProgress(startX: Int, time: Long) {
        val progressHeight =
            context?.resources?.getDimension(R.dimen.trim_video_thumbnail_size)?.toInt() ?: 0
        val marginTop =
            context?.resources?.getDimension(R.dimen.trim_video_view_padding)?.toInt() ?: 0
        if (progressHeight != 0 && marginTop != 0) {
            trimVideoView?.apply {
                val params = LinearLayout.LayoutParams(4, progressHeight)
                val marginLeft =
                    startX + ((time - trimStartTime * 1000L) * 1.0f) * this.widthPerSecond / 1000
                params.setMargins(ceil(marginLeft).toInt(), marginTop, 0, 0)
                binding?.viewTrim?.removeView(progress)
                if (marginLeft > this.startTimePos && marginLeft <= this.endTimePos) {
                    progress?.layoutParams = params
                    binding?.viewTrim?.addView(progress)
                    if (progress?.x != 0.0f) {
                        progress?.visibility = View.VISIBLE
                    } else {
                        progress?.visibility = View.INVISIBLE
                    }
                }
            }
        }
    }

    private fun setSeekMode() {
        getViewModel()?.isSeekMode = true
    }

    private fun getMaxVisibleThumbnailCount(): Int {
        var widthPerSecond = (DPBInfo.screen / 2 / 3)
        var padding =
            context?.resources?.getDimension(R.dimen.trim_video_view_padding)?.toInt() ?: 30
        var thumbnailWidth = widthPerSecond
        return ceil(((DPBInfo.screen - padding * 2) / thumbnailWidth.toDouble())).toInt()
    }

    private fun popFailDialog() {
        var dialog = context?.let { AlertDialog.Builder(it, R.style.AppAlertDialog).create() }
        dialog?.setMessage("Fail")
        dialog?.setButton(
            DialogInterface.BUTTON_POSITIVE, context?.resources?.getString(R.string.confirm)
        ) { _, _ ->
            goToBrowser()

        }
        dialog?.show()
    }

    private fun setMaxTrimRange() {
        trimVideoView?.setTrimRange(30)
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