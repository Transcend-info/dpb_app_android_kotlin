package com.transcend.bcr.browser

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.util.Log
import androidx.core.content.ContentProviderCompat.requireContext
import androidx.core.net.toUri
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.arthenica.ffmpegkit.FFmpegKit
import com.arthenica.ffmpegkit.FFmpegKitConfig
import com.arthenica.ffmpegkit.ReturnCode
import com.transcend.bcr.R
import com.transcend.bcr.command.Firebase
import com.transcend.bcr.constant.AppConst
import com.transcend.bcr.constant.Model
import com.transcend.bcr.constant.Time
import com.transcend.bcr.data.FileInfo
import com.transcend.bcr.home.DPBInfo
import com.transcend.bcr.utils.UsbUtils
import kotlinx.coroutines.*
import kotlinx.coroutines.Dispatchers.IO
import org.videolan.libvlc.LibVLC
import org.videolan.libvlc.Media
import org.videolan.libvlc.MediaPlayer
import java.io.File
import java.util.*
import kotlin.collections.ArrayList
import kotlin.concurrent.fixedRateTimer


class TrimVideoViewModel(context: Application) : BaseBrowserViewModel(context) {

    var fileName = MutableLiveData<String>().apply { value = "" }
    var fileInfo = MutableLiveData<FileInfo>().apply { value = FileInfo("", 0, 0L) }
    var isTypeC = false
    var current = MutableLiveData<String>().apply { value = AppConst.INIT_VIDEO_TIME }
    var duration = MutableLiveData<String>().apply { value = AppConst.INIT_VIDEO_TIME }
    var trimProgress = MutableLiveData<Int>().apply { value = 0 }

    var isPlaying = MutableLiveData<Boolean>().apply { value = true }
    var isProcessVideo = MutableLiveData<Boolean>().apply { value = false }
    var isProcessImage = MutableLiveData<Boolean>()
    var isGettingThumbnail = MutableLiveData<Boolean>()
    var myGettingThumbnail = MutableLiveData<Bitmap>()
    var isLoadingVideo = MutableLiveData<Boolean>().apply { value = true }
    var isProcessFail = MutableLiveData<Boolean>().apply { value = false }

    var isVideoEnd = MutableLiveData<Boolean>()
    var isBuffering = MutableLiveData<Boolean>()

    var progressObserver: Timer? = null
    var libVLC: LibVLC? = null
    var mediaPlayer: MediaPlayer? = null

    var fileType = AppConst.TYPE_VIDEO_NORMAL
    var isDownload = false
    var time = 0L
    var endTime = 0L
    var thumbnailStartTime = 0L
    var thumbnailEndTime = 0L
    var maxVisibleThumbnailCount = 20
    var thumbnailList = ArrayList<Bitmap>()
    var isAllThumbnailGet = false
    var isSeekMode = false
    var isEndReached = false
    var exoDuration = 0L
//    var exoPlay = MutableLiveData<Boolean>().apply { value = false }
    var exoSeek = MutableLiveData<Long>().apply { value = 0 }

    private var parcelFileDescriptor: ParcelFileDescriptor? = null

    fun setSource2(file: String, type: Int = AppConst.TYPE_VIDEO_NORMAL):Uri {
        val path : String = if(DPBInfo.model==Model.DPB10C||DPBInfo.model==Model.DPB10D){
            UsbUtils.uri
        }else{
            getTempPlayUrl(file, type)
        }
        fileName.postValue(file)
        return Uri.parse(path)
    }
    fun setSource(file: String, type: Int = AppConst.TYPE_VIDEO_NORMAL) {
        val path : String = if(DPBInfo.model==Model.DPB10C||DPBInfo.model==Model.DPB10D){
            UsbUtils.uri
        }else{
            getTempPlayUrl(file, type)
        }

        fileName.postValue(file)
        try {
            if (isDownload && DPBInfo.model!=Model.DPB10C) {
                Media(libVLC, path).apply {
                    setHWDecoderEnabled(true, false)
                    mediaPlayer?.media = this
                }.release()
            } else if(DPBInfo.model==Model.DPB10C||DPBInfo.model==Model.DPB10D){
                parcelFileDescriptor = context.contentResolver.openFileDescriptor(
                    Uri.parse(path),
                    "r"
                )
                val fileDescriptor = parcelFileDescriptor?.fileDescriptor
                val media = Media(libVLC, fileDescriptor)
                mediaPlayer?.media = media
                media.release()
            }else {
                Media(libVLC, Uri.parse(path)).apply {
                    setHWDecoderEnabled(true, false);
                    mediaPlayer?.media = this
                }.release()
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun pause() {
        try {
            isPlaying.postValue(false)
        } catch (e: Exception) { }
    }

    fun seekForBrowsing(ms: Long) {
        if (isEndReached) {
            fileName.value?.let { it1 -> setSource(it1) }
            isEndReached = false
        }
//        play()
        seek(ms)
    }

    fun seek(ms: Long) {
        exoSeek.postValue(ms)
//        mediaPlayer?.time = ms
    }

//    fun play() {
//        try {
//            exoPlay.postValue(true)
////            mediaPlayer?.play()
//        } catch (e: Exception) {}
//    }

     fun getTempPlayUrl(fileName: String, type: Int = AppConst.TYPE_VIDEO_NORMAL) : String {
       fileType = type
        var ip = getIP()
        var root = getRootDir()
        return if (DPBInfo.hasBluetooth) {
            "http://$ip/$root/${AppConst.DIR_VIDEO}/$fileName"
        } else if(DPBInfo.model==Model.DPB10C||DPBInfo.model==Model.DPB10D){
            UsbUtils.uri
        } else {
            if (type == AppConst.TYPE_VIDEO_NORMAL) {
                "http://$ip/$root/${AppConst.DIR_TEMP}/$fileName"
            } else {
                "http://$ip/$root${AppConst.DIR_EMR}/${AppConst.DIR_TEMP}/$fileName"
            }
        }
    }

    private fun getVideoUrl(fileName: String, type: Int = AppConst.TYPE_VIDEO_NORMAL) : String {
        fileType = type
        var ip = getIP()
        var root = getRootDir()
        return if (type == AppConst.TYPE_VIDEO_NORMAL) {
                "http://$ip/$root/${AppConst.DIR_VIDEO}/$fileName"
            } else {
                "http://$ip/$root${AppConst.DIR_EMR}/${AppConst.DIR_VIDEO}/$fileName"
            }
    }

    private fun checkProgress() {
        try {
            if (mediaPlayer?.time!! > endTime) {
                isVideoEnd.postValue(true)
                pause()
            }
        } catch (e: Exception) {}
    }

    fun releasePlayer() {
        try {
            mediaPlayer?.stop()
            mediaPlayer?.release()
            libVLC?.release()
            cancelProgressObserver()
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
    var thumbnailsCount = 0
    fun getThumbnails(frameSampleRate: Int) {
        if (fileName.value != null && !isAllThumbnailGet) {
            viewModelScope.launch(IO) {
                isGettingThumbnail.postValue(true)
                thumbnailStartTime = thumbnailEndTime
                /** Get thumbnail from temp file with less process time */
//                val path = getTempPlayUrl(fileName.value!!, fileType)
                val path : String = if(DPBInfo.model==Model.DPB10C||DPBInfo.model==Model.DPB10D){
                    UsbUtils.uri
                }else{
                    getTempPlayUrl(fileName.value!!, fileType)
                }
                var i = if (thumbnailStartTime == 0L) 0 else 1
                thumbnailsCount = (exoDuration/10000).toInt()
                while ((thumbnailStartTime + i*frameSampleRate) < exoDuration.div(1000)) {
                    isAllThumbnailGet = true
                    if(i<thumbnailsCount){
                        var time = thumbnailStartTime + i*frameSampleRate
                        thumbnailEndTime = time
                        getThumbnail(path, time.toInt())?.apply {
                            thumbnailList.add(this)
                            myGettingThumbnail.postValue(this)
                        }
                        delay(Time.DELAY_GET_THUMBNAIL)
                        i++
                    }else{
                        break
                    }

                }
                isGettingThumbnail.postValue(false)
            }
        }
    }

    private fun getThumbnail(path: String, time: Int): Bitmap? {
        return try {
            val root = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM)
            var dir = root.path + AppConst.DIR_DRIVEPROBODY
            if (!File(dir).exists()) {
                File(dir).mkdirs()
            }
            var outputFilePath = dir + "thumbnail.jpg"
            val time = getTimeStr(time)
            val command:String? = if(DPBInfo.model==Model.DPB10C||DPBInfo.model==Model.DPB10D){
                val uri = FFmpegKitConfig.getSafParameterForRead(context, UsbUtils.uri.toUri())
                "-y -hwaccel mediacodec -ss $time -i $uri -vframes:v 1 \"$outputFilePath\""
            }else{
                "-y -hwaccel mediacodec -ss $time -i $path -vframes:v 1 \"$outputFilePath\""
            }
            val session = FFmpegKit.execute(command)
            if (ReturnCode.isSuccess(session.returnCode)) {
                val bitmap = getThumbnail(outputFilePath)
                if (!File(outputFilePath).delete()) {
                    Log.d(AppConst.TAG, "Fail to delete file")
                }
                Log.d("getFrame","time"+time)
                return bitmap
            } else {
//                isProcessFail.postValue(true)
                var bundle = Bundle()
                bundle.putString(Firebase.KEY_TRIM_STATUS, Firebase.KEY_TRIM_FAIL)
                bundle.putString(Firebase.KEY_TRIM_DESCRIPTION, session.returnCode.toString())
                Firebase.logEvent(context, Firebase.EVENT_TRIM_VIDEO, bundle)
                Log.d("TrimVideo", String.format("Command failed with state %s and rc %s.%s", session.state, session.returnCode, session.failStackTrace));
                null
            }
        } catch (e: Exception) {
//            isProcessFail.postValue(true)
            var bundle = Bundle()
            bundle.putString(Firebase.KEY_TRIM_STATUS, Firebase.KEY_TRIM_FAIL)
            bundle.putString(Firebase.KEY_TRIM_DESCRIPTION, e.javaClass.simpleName)
            Firebase.logEvent(context, Firebase.EVENT_TRIM_VIDEO, bundle)
            null
        }
    }

    private fun getThumbnail(path: String) : Bitmap? {
        val options = BitmapFactory.Options()
        options.inPreferredConfig = Bitmap.Config.ARGB_8888
        return BitmapFactory.decodeFile(path, options)
    }

    private fun getTimeStr(time: Int) : String {
        val minute = if (time/60 > 9) (time/60).toString() else "0" + (time/60).toString()
        val second = if (time%60 > 9) (time%60).toString() else "0" + (time%60).toString()
        return "00:$minute:$second.000"
    }

    private fun getBoundTimeStr(time: Int) : String {
        val minute = if (time/60 > 9) (time/60).toString() else "0" + (time/60).toString()
        val second = if (time%60 > 9) (time%60).toString() else "0" + (time%60).toString()
        return "$minute:$second"
    }

    fun startTrimVideo(startSecond: Int, length: Int, removeAudio: Boolean = false, newFileName: String = AppConst.EMPTY) {
        val path = if(isTypeC){
            UsbUtils.uri
        }else{
            getVideoUrl(fileName.value?: AppConst.EMPTY, fileType)
        }
        val root = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM)
        var dir = root.path + AppConst.DIR_DRIVEPROBODY
        var outputFilePath = if (newFileName == AppConst.EMPTY) {
            (dir + fileName.value).replace(".MP4", "_Clip.MP4").replace(".MOV", "_Clip.MOV")
        } else {
            dir + newFileName
        }
        val startTimeStr = getBoundTimeStr(startSecond)
        val lengthStr = getBoundTimeStr(length)
        val param = if (removeAudio) " -vcodec copy -an " else " -codec copy "
        val command: String = if(DPBInfo.model==Model.DPB10C||DPBInfo.model==Model.DPB10D){
            val uri = FFmpegKitConfig.getSafParameterForRead(context, UsbUtils.uri.toUri())
            "-y -ss $startTimeStr -i $uri $param -t $lengthStr \"$outputFilePath\""
        }else{
            "-y -ss $startTimeStr -i $path $param -t $lengthStr \"$outputFilePath\""
        }
        isProcessVideo.postValue(true)
        viewModelScope.launch(IO) {
           FFmpegKit.executeAsync(command,
                { session ->
                    if (ReturnCode.isSuccess(session.returnCode)) {
                        isProcessVideo.postValue(false)
                        trimProgress.postValue(100)
                        var bundle = Bundle()
                        bundle.putString(Firebase.KEY_TRIM_STATUS, Firebase.KEY_TRIM_SUCCESS)
                        Firebase.logEvent(context, Firebase.EVENT_TRIM_VIDEO, bundle)
                    } else if (ReturnCode.isCancel(session.returnCode)) {
                        isProcessVideo.postValue(false)
                    } else {
                        isProcessVideo.postValue(false)
//                        isProcessFail.postValue(true)
                        var bundle = Bundle()
                        bundle.putString(Firebase.KEY_TRIM_STATUS, Firebase.KEY_TRIM_FAIL)
                        bundle.putString(Firebase.KEY_TRIM_DESCRIPTION, session.returnCode.toString())
                        Firebase.logEvent(context, Firebase.EVENT_TRIM_VIDEO, bundle)
                        Log.d("TrimVideo", String.format("Command failed with state %s and rc %s.%s", session.state, session.returnCode, session.failStackTrace))
                    }
                }, {
                   var progress = getProgress(it.message)
                   if (progress > 0) {
                       trimProgress.postValue((progress * 100) / (length * 1000))
                   }
                }) {
            }
        }
    }

    fun startScreenshot(startSecond: Int, newFileName: String = AppConst.EMPTY) {
        val path = if(isTypeC){
            UsbUtils.uri
        }else{
            getVideoUrl(fileName.value?: AppConst.EMPTY, fileType)
        }
        val root = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM)
        var dir = root.path + AppConst.DIR_DRIVEPROBODY
        var outputFilePath = if (newFileName == AppConst.EMPTY) {
            (dir + fileName.value).replace(".MP4", "_Clip.jpg").replace(".MOV", "_Clip.jpg")
        } else {
            dir + newFileName
        }
        val finalOutputPath = generateUniqueFileName(outputFilePath, "jpg")
        val startTimeStr = getBoundTimeStr(startSecond)
        val command: String = if(DPBInfo.model==Model.DPB10C||DPBInfo.model==Model.DPB10D){
            val uri = FFmpegKitConfig.getSafParameterForRead(context, UsbUtils.uri.toUri())
            "-y -ss $startTimeStr -i $uri  -vframes 1 -q:v 1 \"$finalOutputPath\""
        }else{
            "-y -ss $startTimeStr -i $path -vframes 1 -q:v 1 \"$finalOutputPath\""
        }
        viewModelScope.launch(IO) {
            FFmpegKit.executeAsync(command,
                { session ->
                    if (ReturnCode.isSuccess(session.returnCode)) {
                        isProcessImage.postValue(true)
                    } else if (ReturnCode.isCancel(session.returnCode)) {
                        isProcessImage.postValue(false)
                    }
                }, {

                }) {
            }
        }
    }

        fun stopFFmpeg() {
        FFmpegKit.cancel()
    }

    fun generateUniqueFileName(basePath: String, extension: String): String {
        var fileIndex = 0
        var uniqueFilePath = "$basePath.$extension"

        while (File(uniqueFilePath).exists()) {
            fileIndex++
            uniqueFilePath = "${basePath}_$fileIndex.$extension"
        }

        return uniqueFilePath
    }

    private fun getProgress(log: String): Int {
        try {
            if (log.contains("time=")) {
                var timeStr = log.substring(log.indexOf("time=")+5, log.indexOf("bitrate=")-1)
                var minute = timeStr.substring(3,5).toInt()
                var second = timeStr.substring(6,8).toInt()
                var millis = timeStr.substring(9,11).toInt() * 10
                return (minute * 60 + second) * 1000 + millis
            }
        } catch (e: Exception) {}
        return 0
    }
}

