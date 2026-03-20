package com.transcend.bcr.browser

import android.app.Application
import android.content.Intent
import android.os.Environment
import androidx.lifecycle.viewModelScope
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import com.transcend.bcr.CommandManager
import com.transcend.bcr.command.Command
import com.transcend.bcr.command.Firebase
import com.transcend.bcr.constant.AppConst
import com.transcend.bcr.constant.Event
import com.transcend.bcr.constant.Model
import com.transcend.bcr.constant.State
import com.transcend.bcr.data.FileInfo
import com.transcend.bcr.home.DPBInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.lang.Exception
import java.util.regex.Pattern

open class BrowserViewModel(application: Application) : BaseBrowserViewModel(application) {

    private var allFiles = HashMap<Int, ArrayList<FileInfo>>()

    fun getFileInfo(callback: ()->Unit) {
        isLoading.postValue(true)
        CommandManager.execute(Command.GET_FILE_LIST_FAST) { result, status ->
            isLoading.postValue(false)
            if (status == State.SUCCESS) {
                var info = parseResponse(result)
                var fileNum = info.size / 3
                allFiles = parseFileList(info)
                if (allFiles[AppConst.TYPE_AUDIO]?.size == 0 &&
                    DPBInfo.config.useNativeAudioCommand(DPBInfo.fwVersion)) {
                    getAudioList(callback)
                } else {
                    callback()
                }
                Firebase.logInfo("Files", fileNum.toString())
            } else {
                /** Retry one more time when DPB is busy */
                if (result.contains("<Status>-256</Status>") ||
                    result.contains("<Status>-3</Status>") ||
                    status == State.SOCKET_TIMEOUT) {
                    backToHome()
                }
            }
        }
    }

    private fun getAudioList(callback: ()->Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val response = CommandManager.getAudioList()
                val fileNamePattern = Pattern.compile("<b>[^<]+</b>")
                val fileNameMatcher = fileNamePattern.matcher(response)

                val sizePattern = Pattern.compile("<td align=right>[^<]+B")
                val sizeMatcher = sizePattern.matcher(response)
                while (fileNameMatcher.find() && sizeMatcher.find()) {
                    var fileName = fileNameMatcher.group().replace(Regex(AppConst.HTML_TAG), "")
                    var size = sizeMatcher.group().replace(Regex(AppConst.HTML_TAG), "")
                    val path = AppConst.HTTP_HOST_IP + "/" + DPBInfo.model + "/" + AppConst.DIR_AUDIO + "/" + fileName
                    var fileInfo = FileInfo(path, AppConst.TYPE_AUDIO, com.transcend.bcr.utils.FileUtils.getBytes(size))
                    allFiles[AppConst.TYPE_AUDIO]?.add(fileInfo)
                }
            } catch (e: Exception) {}
            callback()
        }
    }

    fun getFileList(type: Int): ArrayList<FileInfo>? {
        /** Only DPB20/52 has emr videos*/
        return allFiles[type]
    }

    private fun parseResponse(response: String): ArrayList<String> {
        var result = ArrayList<String>()
        val pattern = Pattern.compile(AppConst.HTML_RAW)
        val matcher = (pattern as Pattern).matcher(response)
        while (matcher.find()) {
            var data = matcher.group()
            var info = data.replace(Regex(AppConst.HTML_TAG), "")
            result.add(info)
        }
        return result
    }

    private fun parseFileList(info: ArrayList<String>): HashMap<Int, ArrayList<FileInfo>> {
        var result = HashMap<Int, ArrayList<FileInfo>>()
        result[AppConst.TYPE_VIDEO_NORMAL] = ArrayList()
        result[AppConst.TYPE_VIDEO_EMR] = ArrayList()
        result[AppConst.TYPE_PHOTO] = ArrayList()
        result[AppConst.TYPE_AUDIO] = ArrayList()
        for (i in 0 until info.size step 3) {
            if (i+2 >= info.size) break
            var path = info[i]
            var type = info[i+1]
            var size = info[i+2].toLong()
            var typeCode = when (type) {
                "E-Video" -> AppConst.TYPE_VIDEO_EMR
                "Image"   -> AppConst.TYPE_PHOTO
                "Audio"   -> AppConst.TYPE_AUDIO
                else      -> AppConst.TYPE_VIDEO_NORMAL
            }
            var fileInfo = FileInfo(path, typeCode, size)
            result[typeCode]?.add(fileInfo)
        }
        return result
    }

    fun getDownloadPath(type: Int): String {
        return if (type == AppConst.TYPE_DOWNLOAD_AUDIO) {
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC).path + AppConst.DIR_DRIVEPROBODY
        } else {
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM).path + AppConst.DIR_DRIVEPROBODY
        }
    }

    private fun backToHome() {
        if(DPBInfo.model!= Model.DPB10C&&DPBInfo.model!= Model.DPB10D){
            var broadcast = LocalBroadcastManager.getInstance(context)
            val intent = Intent(AppConst.DPB_EVENT)
            intent.putExtra(AppConst.EVENT, Event.BACK_HOME)
            broadcast.sendBroadcast(intent)
        }

    }

    fun disconnect() {
        CommandManager.disconnectBle()
    }
}