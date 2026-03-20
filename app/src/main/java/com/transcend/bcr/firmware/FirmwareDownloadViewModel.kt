package com.transcend.bcr.firmware

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.MutableLiveData
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageReference
import com.transcend.bcr.R
import com.transcend.bcr.constant.AppConst
import com.transcend.bcr.constant.Model
import com.transcend.bcr.constant.Time
import com.transcend.bcr.preference.AppPref
import com.transcend.bcr.utils.FileUtils
import java.io.File
import java.text.SimpleDateFormat
import java.util.*


class FirmwareDownloadViewModel(application: Application) : AndroidViewModel(application) {
    private val TAG = "FirmwareDownload"
    private val MSG_DELETE_FILE_FAILED = "Fail to delete file"

    val context = application

    var isDownloading = MutableLiveData<Boolean>().apply { value = false }
    var isDownloadDone = MutableLiveData<Boolean>().apply { value = false }
    var btnText = MutableLiveData<String>().apply { value = application.resources.getString(R.string.string_download_done) }

    fun downloadFirmware(list: ArrayList<String>) {
        isDownloading.postValue(true)
        var remaining = list.size

        for (model in list) {
            downloadSingleFirmware(model) { modelName, fwFile, fwName, cloudVer, success ->
                if (!success) {
                    handleDownloadFailure(fwFile)
                    return@downloadSingleFirmware
                }

                // 下載成功：遞減剩餘數量
                if (--remaining == 0) {
                    checkMD5CheckSum(list)
                }

                // 若需額外下載 LD 檔
                if (shouldDownloadLd(cloudVer, modelName)) {
                    downloadLdFile(modelName, fwName)
                }
            }
        }
    }
    private fun downloadSingleFirmware(
        model: String,
        callback: (String, File, String, String, Boolean) -> Unit
    ) {
        val fwName = AppPref.getCloudFwBinName(context, model)
        val cloudVer = AppPref.getCloudFwVersion(context, model)

        if (fwName.isEmpty()) {
            callback(model, File(""), fwName, cloudVer, false)
            return
        }

        val fwFile = File.createTempFile(fwName, "")
        val firmwareRef = getCloudFirmware(fwName)

        firmwareRef?.getFile(fwFile)
            ?.addOnSuccessListener {
                Log.d(TAG, "$model firmware download complete")
                callback(model, fwFile, fwName, cloudVer, true)
            }
            ?.addOnFailureListener { e ->
                Log.d(TAG, "$model firmware download fail: $e")
                callback(model, fwFile, fwName, cloudVer, false)
            }
    }
    private fun shouldDownloadLd(cloudVer: String, model: String): Boolean {
        return cloudVer.contains("1.5") && model == Model.DPB5071
    }
    private fun downloadLdFile(model: String, fwName: String) {
        val ldFile = File.createTempFile("LD96580A.bin", "")
        getCloudFirmware(fwName)
            ?.getFile(ldFile)
            ?.addOnSuccessListener {
                Log.d(TAG, "$model LD download complete")
            }
    }

    private fun handleDownloadFailure(fwFile: File) {
        try {
            if (!fwFile.delete()) {
                Log.d(AppConst.TAG, MSG_DELETE_FILE_FAILED)
            }
        } catch (e: Exception) {
            Log.e(AppConst.TAG, MSG_DELETE_FILE_FAILED, e)
        }

        onDownloadFail()
        isDownloading.postValue(false)
        isDownloadDone.postValue(true)
    }


    fun deleteCacheFirmware(list: ArrayList<String>) {
        val fwDir = File(context.cacheDir.toURI())
        for (model in list) {
            fwDir.listFiles()
                ?.filter { it.name.contains(model) }
                ?.forEach { file ->
                    if (!file.delete()) {
                        Log.d(AppConst.TAG, "Fail to delete file")
                    }
                }
        }
    }


    private fun checkMD5CheckSum(list: ArrayList<String>) {
        for (model in list) {
            val expectedCheckSum = AppPref.getFwBinCheckSumFromCloud(context, model)
            val fwDir = File(context.cacheDir.toURI())
            for (file in fwDir.listFiles()) {
                if (file.name.replace("FWDB", "DPB").contains(model)) {
                    val exactCheckSum = FileUtils.calculateMD5(file)?: ""
                    if (expectedCheckSum.endsWith(exactCheckSum)) {
                        var version = AppPref.getCloudFwVersion(context, model)
                        setCacheFwVersion(model, version)
                    } else {
                        try {
                            if (!file.delete()) { Log.d(AppConst.TAG, "Fail to delete file") }
                        } catch (e: Exception) {}
                        onDownloadFail()
                    }
                }
            }
        }
        isDownloading.postValue(false)
        isDownloadDone.postValue(true)
    }

    fun getDownloadSize(list: ArrayList<String>): Long {
        var total = 0L
        for (model in list) {
            total += AppPref.getFwBinSizeFromCloud(context, model)
        }
        return total
    }

    private fun onDownloadFail() {
        btnText.postValue(context.resources.getString(R.string.download_failed))
        setDelayUpdateFw(false, Time.DELAY_HOUR_FIRMWARE_DOWNLOAD)
    }

    private fun setCacheFwVersion(model: String, version: String) {
        AppPref.setCacheFwVersion(context, model, version)
    }

    private fun getCloudFirmware(model: String): StorageReference? {
        return FirebaseStorage.getInstance().reference.child(model)
    }

    fun setDelayUpdateFw(isReset: Boolean, hoursLater: Long) {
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
        AppPref.setDelayUpdateFw(context, timeLater)
    }
}