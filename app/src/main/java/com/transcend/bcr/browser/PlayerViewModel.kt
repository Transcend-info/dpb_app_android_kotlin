package com.transcend.bcr.browser

import android.app.Application
import android.net.Uri
import android.os.Bundle
import android.os.ParcelFileDescriptor
import androidx.core.net.toUri
import androidx.lifecycle.MutableLiveData
import com.transcend.bcr.constant.AppConst
import com.transcend.bcr.constant.Model
import com.transcend.bcr.constant.Time
import com.transcend.bcr.data.FileInfo
import com.transcend.bcr.home.DPBInfo
import com.transcend.bcr.preference.AppPref
import com.transcend.bcr.utils.FileUtils
import com.transcend.bcr.utils.MainApplication
import com.transcend.bcr.utils.UsbUtils
import kotlinx.coroutines.*
import org.videolan.libvlc.LibVLC
import org.videolan.libvlc.Media
import org.videolan.libvlc.MediaPlayer
import java.text.DecimalFormat
import java.util.*
import kotlin.collections.ArrayList
import kotlin.concurrent.fixedRateTimer
import kotlin.math.ceil
import kotlin.math.roundToInt

class PlayerViewModel(context: Application) : BrowserViewModel(context) {

    var current = MutableLiveData<String>().apply { value = AppConst.INIT_VIDEO_TIME }
    var duration = MutableLiveData<String>().apply { value = AppConst.INIT_VIDEO_TIME }
    var progress = MutableLiveData<Int>().apply { value = 0 }
    var isPlaying = MutableLiveData<Boolean>().apply { value = true }
    var fileCount = MutableLiveData<Int>()

    var isBuffering = MutableLiveData<Boolean>().apply { value = false }

    var progressObserver: Timer? = null

    var libVLC: LibVLC? = null
    var mediaPlayer: MediaPlayer? = null
    var fileList = ArrayList<FileInfo>()
    var fileType = AppConst.TYPE_VIDEO_NORMAL
    var fileName = MutableLiveData<String>().apply { value = Model.DPB52 }
    var fileInfo = MutableLiveData<FileInfo>().apply { value = FileInfo("",  0, 0L) }
    var isDownload = false
    var isTypeC = false
    var isTrimmedVideo = false
    var time = 0L
    var isPausedByUser = false
    var nextBtn = MutableLiveData<Boolean>().apply { value = false }
    var preBtn = MutableLiveData<Boolean>().apply { value = false }

    var playBtn = MutableLiveData<Boolean>().apply { value = false }
    var stopNow = MutableLiveData<Boolean>().apply { value = false }
    var playerCurrentPosition: Long = 0L
    var isScreenRotation: Boolean = false
    var isRotationPlaying: Boolean = false
    private var fileIndex = 0

    private val exceptionHandler = CoroutineExceptionHandler { _, t ->}
    val viewModelScope = CoroutineScope(Dispatchers.IO + SupervisorJob() + exceptionHandler)

    fun setUpPlayer() {
        if (mediaPlayer == null) {
            libVLC = LibVLC(context, ArrayList<String>().apply {
                add("-vvv")
                add("--file-caching=5000")
                add("--network-caching=5000")
                add("--drop-late-frames")
                add("--live-caching=5000")
                add("--sout-mux-caching=5000")
                add("--codec=mediacodec,iomx,all")
            })
            mediaPlayer = MediaPlayer(libVLC)

            mediaPlayer?.setEventListener {
                when(it.type) {
                    MediaPlayer.Event.Playing     -> {
                        isPlaying.postValue(true)
                        /** Keep pause status after orientation changed if needed*/
                        if (isPausedByUser) {
                            pause()
                            isLoading.postValue(false)
                        }
                        isBuffering.postValue(false)
                    }
                    MediaPlayer.Event.Paused      -> {
                        isPlaying.postValue(false)
                        isLoading.postValue(false)
                    }
                    MediaPlayer.Event.Buffering   -> {
                        isBuffering.postValue(true)
                    }
                    MediaPlayer.Event.TimeChanged -> {
                        if (progressObserver == null) {
                            initProgressObserver()
                        }
                        isLoading.postValue(false)
                    }
                    MediaPlayer.Event.EncounteredError -> {
                        val bundle = Bundle()
                        bundle.putString("Error_code", MediaPlayer.Event.EncounteredError.toString())
                    }

                }
            }

        }
    }

    fun setSource(fileInfo: FileInfo) {
        updateFileInfo(fileInfo)
        val fileName = fileInfo.name
        if (fileIndex == 0) {
            fileIndex = getCurFileIndex(fileName)
        }
        setSource2(fileInfo, fileInfo.type)
    }

    fun setSource2(fileInfo: FileInfo):Uri {
        updateFileInfo(fileInfo)
        val fileName = fileInfo.name
        if (fileIndex == 0) {
            fileIndex = getCurFileIndex(fileName)
        }
        return setSource2(fileInfo, fileInfo.type)
    }
    var usbPath = ""
    private fun setSource2(fileInfo: FileInfo, type: Int):Uri {
        var path = getPlayUrl(fileInfo, type)
        if(isTypeC){
            UsbUtils.uuid = AppPref.getuuid(context)!!
            if(fileInfo.path.startsWith("/")){
                fileInfo.path = fileInfo.path.substring(1,fileInfo.path.length).replace("/","%2F")
            }
            path = "content://com.android.externalstorage.documents/tree/"+ UsbUtils.uuid +"%3A/document/"+ UsbUtils.uuid +"%3A"+fileInfo.path
            usbPath = path
        }
        return Uri.parse(path)
    }
    private var parcelFileDescriptor: ParcelFileDescriptor? = null

    private fun setSource(fileInfo: FileInfo, type: Int) {
        var path = getPlayUrl(fileInfo, type)
        try {
            if (isDownload&&!isTypeC) {
                Media(libVLC, path).apply {
                    setHWDecoderEnabled(true, true)
                    mediaPlayer?.media = this
                }.release()
            } else if(isTypeC){
                UsbUtils.uuid = AppPref.getuuid(context)!!
                fileInfo.path = fileInfo.path.substring(1,fileInfo.path.length).replace("/","%2F")
                path = "content://com.android.externalstorage.documents/tree/"+ UsbUtils.uuid +"%3A/document/"+ UsbUtils.uuid +"%3A"+fileInfo.path
                UsbUtils.uri = path
                parcelFileDescriptor = context.contentResolver.openFileDescriptor(
                    Uri.parse(path),
                    "r"
                )
                val fileDescriptor = parcelFileDescriptor?.fileDescriptor
                val media: Media
                media = Media(libVLC, fileDescriptor)
                mediaPlayer?.media = media
                media.release()
            } else{
                  Media(libVLC, Uri.parse(path)).apply {
                    setHWDecoderEnabled(true, false)
                    mediaPlayer?.media = this
                }.release()
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun playOrPause() {
        playBtn.postValue(true)
//        try {
//            if (mediaPlayer?.isPlaying == true) {
//                pause()
//                isPausedByUser = true
//            } else {
//                mediaPlayer?.play()
//                isPausedByUser = false
//            }
//        } catch (e: Exception) { }
    }

    fun pause() {
        try {
            if (mediaPlayer?.isPlaying == true) {
                time = mediaPlayer?.time?: 0L
                mediaPlayer?.pause()
                isPlaying.postValue(false)
            }
        } catch (e: Exception) { }
    }

    fun playNext() {
        if (fileIndex + 1 < fileList.size) {
            play(++fileIndex)
        } else if (fileIndex != -1) {
            /** Last video*/
            setSource(fileList[fileIndex])
        }
    }

    fun playPrevious() {
        if (fileIndex - 1 >= 0) {
            playPre(--fileIndex)
        }
    }

    private fun seek(time: Long) {
        mediaPlayer?.time = time
    }

    fun play() {
        try {
            seek(time)
            mediaPlayer?.scale = 1f
            mediaPlayer?.play()

        } catch (e: Exception) {}
    }

    var playUrl :Uri?=null
    private fun play(index: Int) {
        try {
            if (index >= 0 && index <= fileList.size) {
                playUrl = setSource2(fileList[index])
                nextBtn.postValue(true)
            }
        } catch (e: Exception) {}
    }

    private fun playPre(index: Int) {
        try {
            if (index >= 0 && index <= fileList.size) {
                playUrl = setSource2(fileList[index])
                nextBtn.postValue(true)
            }
        } catch (e: Exception) {}
    }

    private fun getCurFileIndex(fileName: String): Int {
        for (i in 0 until fileList.size) {
            if (fileName == fileList[i].name) {
                return i
            }
        }
        return 0
    }

    private fun getPlayUrl(fileInfo: FileInfo, type: Int) : String {
        val ip = AppConst.IP
        val root = DPBInfo.config.fileDirRoot
        var fileName = fileInfo.name
        if (isDownload) {
            return if (fileInfo.path != AppConst.EMPTY && !isTrimmedVideo) {
                fileInfo.path
            } else {
                getDownloadPath(type) + fileName
            }
        } else {
            return if (type == AppConst.TYPE_VIDEO_NORMAL) {
                val dir = if (DPBInfo.config.isTmpFileAvailable) {
                    AppConst.DIR_TEMP
                } else {
                    AppConst.DIR_VIDEO
                }
                "http://$ip/$root/$dir/$fileName"
            } else if (type == AppConst.TYPE_VIDEO_EMR) {
                val dir = if (DPBInfo.config.isTmpFileAvailable) {
                    AppConst.DIR_TEMP
                } else {
                    AppConst.DIR_VIDEO
                }
                val emr = AppConst.DIR_EMR
                "http://$ip/$root$emr/$dir/$fileName"
            } else {
                val dir = AppConst.DIR_AUDIO
                "http://$ip/$root/$dir/$fileName"
            }
        }
    }

    private fun updateFileInfo(info: FileInfo) {
        fileInfo.postValue(info)
        fileName.postValue(info.name)
    }

    private fun getFilePath(): String {
        var file = fileList[fileIndex].name
        return file
    }

    fun getCurFileName(): String? {
        return if (fileIndex >= 0 && fileIndex < fileList.size) {
            fileList[fileIndex].name
        } else {
            null
        }
    }

    private fun initProgressObserver() {
        progressObserver = fixedRateTimer("videoProgressWatcher", false, 0, Time.INTERVAL_GET_VIDEO_PROGRESS) {
            var playing = isPlaying.value
            if (playing == true) updateProgressBar()
        }
    }

    fun updateProgressBar() {
        try {
            var position = mediaPlayer?.position?: 0f
            if (mediaPlayer != null && position > 0) {
                val curTime = ceil(getVideoDuration()*position).toInt()
                duration.postValue(getDisplayTime(getVideoDuration()))
                current.postValue(getDisplayTime(curTime))
                if (isReachEnd(position)) {
                    progress.postValue(100)
                } else {
                    progress.postValue((position.times(100)).toInt())
                }
            }
            if (progress.value == 100) {
                playNext()
            }
        } catch (e: Exception) {}
    }

    /**Remaining time is less than 1 second*/
    private fun isReachEnd(position: Float) : Boolean {
        return getVideoDuration() * (1-position) < 1
    }

    private fun resetProgress() {
        time = 0L
        progress.postValue(0)
        current.postValue(AppConst.INIT_VIDEO_TIME)
    }

    private fun getVideoDuration(): Int {
        return msToSecs(mediaPlayer?.length?.toInt()?: 0)
    }

    private fun msToSecs(ms: Int): Int {
        val seconds = ms / 1000f
        return seconds.roundToInt()
    }

    private fun getDisplayTime(seconds: Int): String {
        var seconds = seconds
        val ss = seconds % 60
        seconds /= 60
        val df = DecimalFormat("00")
        return df.format((seconds % 60).toLong()) + ":" + df.format(ss.toLong())
    }

    fun downloadFile(newFileName: String = AppConst.EMPTY) {
        isPausedByUser = true
        if (fileIndex >= 0 && fileIndex< fileList.size) {
            if(DPBInfo.model==Model.DPB10C||DPBInfo.model==Model.DPB10D){
                isLoading.postValue(true)
            }
            downloadFile(fileType, fileList[fileIndex], newFileName)
        }
    }

    fun deleteFile() {
//        viewModelScope.launch(Dispatchers.IO) {
            if (fileInfo.value != null) {
                var list = ArrayList<FileInfo>()
                list.add(fileInfo.value!!)
                deleteFile(list, fileType, isDownload)
            }
            refreshList(fileIndex)
            play(fileIndex)
//        }
    }

    private fun load(index: Int) {
        if (index >= 0 && index < fileList.size) {
            fileIndex = index
            updateFileName(fileList[fileIndex].name)
        }
    }

    private fun updateFileName(name: String) {
        fileName.postValue(name)
    }

    private fun refreshList(removeIndex: Int) {
        fileList.removeAt(removeIndex)
        if (fileIndex >= fileList.size) {
            fileIndex = fileList.size - 1
        }
        fileCount.postValue(fileList.size)
    }

    fun getCurFilePath(): String? {
        return if (fileIndex >= 0 && fileIndex < fileList.size) {
            if (FileUtils.useMediaStoreAPI(context) && fileList[fileIndex].uri != null) {
                fileList[fileIndex].uri.toString()
            } else {
                if (fileList[fileIndex].path.contains(AppConst.DIR_DRIVEPROBODY)) {
                    fileList[fileIndex].path
                } else {
                    getDownloadPath(AppConst.TYPE_DOWNLOAD_VIDEO) + fileList[fileIndex].path
                }
            }
        } else {
            null
        }
    }

    fun releasePlayer() {
        try {
            viewModelScope.launch(Dispatchers.IO) {
                mediaPlayer?.stop()
                mediaPlayer?.release()
                libVLC?.release()
                if(parcelFileDescriptor!=null){
                    parcelFileDescriptor?.close()
                }
                cancelProgressObserver()
            }
        } catch (e: Exception){}
    }

    fun cancelProgressObserver() {
        progressObserver?.cancel()
        progressObserver = null
    }

    override fun onCleared() {
        super.onCleared()
        releasePlayer()
    }
}