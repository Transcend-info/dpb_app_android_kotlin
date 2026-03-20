package com.transcend.bcr.firmware

import android.app.Application
import android.os.LocaleList
import android.util.Base64
import android.util.Log
import androidx.lifecycle.MutableLiveData
import com.google.firebase.database.*
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageReference
import com.transcend.bcr.constant.AppConst
import com.transcend.bcr.constant.Model
import com.transcend.bcr.home.BaseViewModel
import com.transcend.bcr.preference.AppPref
import com.transcend.bcr.utils.SDKUtils
import com.transcend.bcr.utils.VersionUtils
import org.json.JSONObject
import java.io.BufferedReader
import java.io.File
import java.io.FileInputStream
import java.io.InputStreamReader
import java.lang.StringBuilder
import java.math.BigInteger
import java.text.ParseException
import java.text.SimpleDateFormat
import java.util.*
import kotlin.collections.ArrayList


class FirmwareSyncViewModel(application: Application) : BaseViewModel(application) {
    private val TAG = "FirmwareSync"

    private val FIREBASE_FW_REFERENCE_NAME = "DriveProBody"
    private val FIREBASE_DEVICE_REFERENCE_NAME = "SpecialList"
    private val FIREBASE_KEY_FIRMWARE = "firmware"
    private val FIREBASE_KEY_VERSION = "version"
    private val FIREBASE_KEY_NOTE = "note"
    private val DEFAULT_REGION = "en"

    private val context = application
    var updateList = ArrayList<String>()

    var needDownloadFw = MutableLiveData<Boolean>()

    fun hasConnectedDevice(): Boolean {
        try {
            val dpList = JSONObject(AppPref.getConnectedHistory(context))
            val keysToModify = mutableListOf<Pair<String, String>>()
            dpList.keys().forEach { key ->
                if (key.startsWith("DPB40/")) {
                    val obj = dpList.getJSONObject(key)
                    val pid = obj.optString("TAG_DPB_PID", "")
                    if (pid.isNotEmpty()) {
                        val newKey = "DPB$pid/DPB40_"
                        keysToModify.add(key to newKey)
                    }
                }
            }
            keysToModify.forEach { (oldKey, newKey) ->
                val value = dpList.getJSONObject(oldKey)
                dpList.remove(oldKey)
                dpList.put(newKey, value)
            }
            AppPref.setConnectedHistory(context, dpList.toString())
            return dpList.keys().hasNext()
        } catch (e: Exception) {}
        try {
            var dpList = JSONObject(readOldFileList())
            return dpList.keys().hasNext()
        } catch (e: Exception) {}
        return false
    }

    fun syncFirmwareInfo() {
        getCloudDB()?.addValueEventListener(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                snapshot.children.forEach { data ->
                    var model = data.key
                    val fileName= data.child(FIREBASE_KEY_FIRMWARE)
                    val version = data.child(FIREBASE_KEY_VERSION)
                    val note = data.child(FIREBASE_KEY_NOTE).child(getRegion())
                    val defaultNote = data.child(FIREBASE_KEY_NOTE).child(DEFAULT_REGION)
                    if (model != null) {
                        setCloudFwBinName(model, fileName)
                        setCloudFwVersion(model, version)
                        if (note.value != null) {
                            setCloudFwReleaseNote(model, note)
                        } else {
                            setCloudFwReleaseNote(model, defaultNote)
                        }
                    }
                }
                onSyncInfoDone()
            }

            override fun onCancelled(error: DatabaseError) {
                needDownloadFw.postValue(false)
            }
        })
        if (getCloudDB() == null) {
            needDownloadFw.postValue(false)
        }
    }

    private fun syncFirmwareFileInfo() {
        if (updateList.size == 0) {
            needDownloadFw.postValue(false)
            syncSpecialList()
        }
        for (i in updateList.indices) {
            var model = updateList[i]
            var fileName = AppPref.getCloudFwBinName(context, model)
            if (fileName.isNotEmpty()) {
                getCloudFirmware(fileName)?.metadata?.addOnSuccessListener {
                    if (it.name != null && it.md5Hash!= null) {
                        Log.d(TAG, "$model size: "+it.sizeBytes)
                        AppPref.setFwBinSizeFromCloud(context, model, it.sizeBytes)
                        AppPref.setFwBinCheckSumFromCloud(context, model, convertMd5FromBase64ToHex(it.md5Hash!!))
                    }
                    //Get all model size info
                    if (i == updateList.size-1) {
                        if (updateList.isNotEmpty()) {
                            needDownloadFw.postValue(true)
                            syncSpecialList()
                        } else {
                            needDownloadFw.postValue(false)
                        }
                    }
                }?.addOnFailureListener {
                    needDownloadFw.postValue(false)
                }
            }
        }
    }

    fun onSyncInfoDone() {
        getUpdateList()
        syncFirmwareFileInfo()
    }

    private fun syncSpecialList() {
        getSpecialListReference()?.addValueEventListener(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                try {
                    val checkAllOS = snapshot.child("rtsp_disable_mobile_network").child("checkAllOS")
                            .value.toString()
                    AppPref.setRTSPCheckAllAndroidVersion(context, checkAllOS == "true")
                    val iterator = snapshot.child("rtsp_disable_mobile_network").child("device_list")
                            .children.iterator()
                    val phoneMap = JSONObject()
                    while (iterator.hasNext()) {
                        val data = iterator.next() as DataSnapshot
                        val versionNumList = data.value.toString().replace("[", "").replace("]", "").replace(" ", "")
                        phoneMap.put(data.key, versionNumList)
                    }
                    AppPref.setDisableMobileDeviceMap(context, phoneMap.toString())
                } catch (e: Exception) { }
            }

            override fun onCancelled(error: DatabaseError) { }
        })
    }

    fun isFwUpdatePostponed(): Boolean {
        return AppPref.getDelayUpdateFw(context) > System.currentTimeMillis()
    }

    private fun getUpdateList() {
        getConnectedModelList().forEach { model ->

            var cacheVer = AppPref.getCacheFwVersion(context, model)
            var cloudVer = AppPref.getCloudFwVersion(context, model)
            Log.d(TAG, "$model cloud version v$cloudVer, cache version v$cacheVer")
            if (cacheVer != AppConst.FW_MIN_VERSION && VersionUtils.hasLatestFirmware(cacheVer, cloudVer)) {
                Log.d(TAG, "$model v$cacheVer has new version v$cloudVer")
                if (!needToolboxToUpgrade(model, cacheVer)) {
                    updateList.add(model)
                }
            }
        }
    }

    private fun setCloudFwBinName(model: String, fwName: DataSnapshot) {
        var fileName = fwName.value.toString().replace("\\[|\\]".toRegex(), "")
        AppPref.setCloudFwBinName(context, model, fileName)
    }

    private fun setCloudFwVersion(model: String, version: DataSnapshot) {
        AppPref.setCloudFwVersion(context, model, version.value.toString())
    }

    private fun setCloudFwReleaseNote(model: String, note: DataSnapshot) {
        AppPref.setCloudFwReleaseNote(context, model, note.value.toString().replace("\\[|\\]".toRegex(), ""))
    }

    private fun getCloudDB(): DatabaseReference {
        return FirebaseDatabase.getInstance().getReference(FIREBASE_FW_REFERENCE_NAME)
    }

    private fun getSpecialListReference(): DatabaseReference {
        return FirebaseDatabase.getInstance().getReference(FIREBASE_DEVICE_REFERENCE_NAME)
    }

    private fun getCloudFirmware(model: String): StorageReference? {
        return try {
            FirebaseStorage.getInstance().reference.child(model)
        } catch (e: Exception) {
            null
        }
    }

    private fun getRegion(): String {
        val locale = if (SDKUtils.isOverN()) {
            LocaleList.getDefault()[0]
        } else {
            Locale.getDefault()
        }
        return locale.country.lowercase()
    }

    private fun getConnectedModelList(): ArrayList<String> {
        var list = ArrayList<String>()
        try {
            var dpList = JSONObject(AppPref.getConnectedHistory(context))
            dpList.keys().forEach {
                val model = it.split("/")[0]
                if(model== Model.DPB5071||model== Model.DPB5070){
                    dpList.keys().forEach { key ->
                        val innerObj = dpList.getJSONObject(key)

                        // 取得 TAG_DPB_PID
                        val pid = innerObj.optString("TAG_DPB_PID", "0")

                        if(pid.contains("5070")){
                            list.add(Model.DPB5070)
                        }else{
                            list.add(Model.DPB5071)
                        }
                    }
                }else{
                    list.add(model)
                }
            }
        } catch (e: Exception) {}
        return list
    }

    private fun convertMd5FromBase64ToHex(md5Hash: String): String {
        val decoded = Base64.decode(md5Hash, Base64.DEFAULT)
        return String.format("%040x", BigInteger(1, decoded))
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
        } catch (ex: java.lang.Exception) { }
        return result
    }

    private fun needToolboxToUpgrade(model: String, version: String): Boolean {
        return (model == Model.DPB5060 && version == "1.1.1")
    }
}