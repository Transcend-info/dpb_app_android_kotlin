package com.transcend.bcr.epo

import android.app.Application
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.appcompat.app.AlertDialog
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageReference
import com.transcend.bcr.R
import com.transcend.bcr.command.Firebase
import com.transcend.bcr.constant.AppConst
import com.transcend.bcr.constant.Time
import com.transcend.bcr.preference.AppPref
import com.transcend.bcr.utils.FileUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.ArrayList

class EpoDownloadViewModel (application: Application) : AndroidViewModel(application) {
    private val TAG = "FirmwareDownload"

    val context = application

    var isDownloading = MutableLiveData<Boolean>().apply { value = false }
    var isDownloadDone = MutableLiveData<Boolean>().apply { value = false }
    var isFailed = MutableLiveData<Boolean>().apply { value = false }

    var btnText = MutableLiveData<String>().apply { value = application.resources.getString(R.string.string_download_done) }

    private val BUFFER_SIZE = 4096
    var downloadJob: Job = Job()
    private var downloadList = ArrayList<Int>()

    fun downloadEpo(){
        isDownloading.postValue(true)
        downloadJob = viewModelScope.launch(Dispatchers.IO) {
            for(i in 1 until 11){
                downloadFile("https://download.transcendcloud.com/EPO/EPO_GPS_3_$i.DAT","EPO_GPS_3_$i.DAT")
            }
            val root = context.cacheDir
            for(i in 1 until 11){
                val file = File(root.path+"/EPO_GPS_3_$i.DAT")
                if(!file.exists()){
                    downloadList.add(i)
                }
            }
            if(downloadList.isEmpty()){
                isDownloading.postValue(false)
                isDownloadDone.postValue(true)
                setDelayDownloadEpo(false, Time.NEXT_DAY_EPO_DOWNLOAD)
                logEvent(true)
            }else{
                retryDownloadEpo()
                logEvent(false)
            }
        }
    }

    private fun logEvent(result:Boolean){
        val bundle = Bundle()
        bundle.putBoolean(Firebase.KEY_EPO_DOWNLOAD, result)
        Firebase.logEvent(context, Firebase.EVENT_EPO_INFO, bundle)
    }
    private fun retryDownloadEpo(){
        isDownloading.postValue(true)
        downloadJob = viewModelScope.launch(Dispatchers.IO) {
            for(i in 0 until downloadList.size){
                downloadFile("https://download.transcendcloud.com/EPO/EPO_GPS_3_${downloadList[i]}.DAT","EPO_GPS_3_${downloadList[i]}.DAT")
            }
            downloadList.clear()
            val root = context.cacheDir
            for(i in 1 until 11){
                val file = File(root.path+"/EPO_GPS_3_$i.DAT")
                if(!file.exists()){
                    downloadList.add(i)
                }
            }
            isDownloading.postValue(false)
            isDownloadDone.postValue(true)
            if(downloadList.isEmpty()){
                setDelayDownloadEpo(false, Time.NEXT_DAY_EPO_DOWNLOAD)
            }else{
                isFailed.postValue(true)
                btnText.postValue(context.resources.getString(R.string.download_failed))
                setDelayDownloadEpo(false, Time.NEXT_DAY_EPO_DOWNLOAD)
                isDownloading.postValue(false)
                isDownloadDone.postValue(true)
            }
        }
    }
    fun downloadFile(url: String,title:String){
        val connection = URL(url).openConnection() as HttpURLConnection
        val root = context.cacheDir
        try {
            connection.connectTimeout = Time.TIMEOUT_DOWNLOAD
            connection.readTimeout = Time.TIMEOUT_DOWNLOAD
            connection.connect()
            download(connection, title, root.path)
        } catch (e: Exception) {
        }
    }

    private var curFile: File? = null
    private var startDownloadTime = 0L

    private fun download(connection: HttpURLConnection, uniqueName: String, dest: String): String? {
        var length: Int
        var count = 0L
        var dir = File(dest)
        if (!dir.exists()) {
            dir.mkdirs()
        }
        val file = File(dest, uniqueName)
        curFile = file
        try {
            startDownloadTime = System.currentTimeMillis()
            var fos = FileOutputStream(file)
            var inputStream = connection.inputStream
            val buffer = ByteArray(BUFFER_SIZE)
            while ((inputStream.read(buffer).also { length = it }) > 0 ) {
                fos?.write(buffer, 0, length)
                count += length
            }
            fos?.close()
            inputStream?.close()
            connection?.disconnect()
        } catch (e: Exception) {
            return ""
        }
        return file.absolutePath
    }

    fun downloadFile(url: URL, fileName: String) {
        url.openStream().use { inp ->
            BufferedInputStream(inp).use { bis ->
                FileOutputStream(fileName).use { fos ->
                    val data = ByteArray(1024)
                    var count: Int
                    while (bis.read(data, 0, 1024).also { count = it } != -1) {
                        fos.write(data, 0, count)
                    }
                }
            }
        }
    }


    fun deleteCacheEpo(list: ArrayList<String>) {
        for (name in list) {
            val fwDir = File(context.cacheDir.toURI())
            for (file in fwDir.listFiles()) {
                if (file.name.contains(name)) {
                    if (!file.delete()) { Log.d(AppConst.TAG, "Fail to delete file") }
                }
            }
        }
    }

    fun getDownloadSize(list: ArrayList<String>): Long {
        var total = 0L
        for (model in list) {
            total += AppPref.getFwBinSizeFromCloud(context, model)
        }
        return total
    }

    fun setDelayDownloadEpo(isReset: Boolean, hoursLater: Long) {
        val now = System.currentTimeMillis()
        val timeLater: Long
        if (isReset) {
            timeLater = now
            Log.i(TAG, "setDelayUpdateFw, now: $now")
        } else {
            val ms = hoursLater * 60 * 60 * 1000.toLong()
            timeLater = now + ms
        }
        val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss")
        val postponeTime = dateFormat.format(timeLater)
        Log.i(TAG, "setDelayUpdateFw, postponeTime: $postponeTime")
        AppPref.setDownloadEpo(context, timeLater)
    }
}