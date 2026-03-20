package com.transcend.bcr.browser

import android.annotation.SuppressLint
import android.app.Application
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.StatFs
import android.provider.DocumentsContract
import android.util.Log
import androidx.core.net.toUri
import androidx.lifecycle.viewModelScope
import com.transcend.bcr.constant.AppConst
import com.transcend.bcr.data.DPBFileFilter
import com.transcend.bcr.data.FileFilter
import com.transcend.bcr.data.FileInfo
import com.transcend.bcr.preference.AppPref
import com.transcend.bcr.utils.Constant
import com.transcend.bcr.utils.MainApplication
import com.transcend.bcr.utils.MimeUtil
import com.transcend.bcr.utils.UsbUtils
import com.transcend.bcr.utils.UsbUtils.uuid
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader

class OTGViewModel(application: Application) : BaseBrowserViewModel(application) {

    private val fileTypes = arrayOf(AppConst.TYPE_DOWNLOAD_VIDEO, AppConst.TYPE_DOWNLOAD_PHOTO, AppConst.TYPE_DOWNLOAD_AUDIO)

    var allFiles = HashMap<Int, ArrayList<FileInfo>>()
    val mFileList = ArrayList<FileInfo>()
    fun getFileList() {
        try{
            viewModelScope.launch(Dispatchers.IO) {
                isLoading.postValue(true)
                fileTypes.forEach { type ->
                    getFileList(type)
                }
                isLoading.postValue(false)
            }
        }catch (E:Exception){

        }

    }

    fun getFileList(type: Int) {
        isLoading.postValue(true)
        try {
            if(type == 0){
                videoList.clear()
                timeLapseList.clear()
                allList.clear()
                isNTFS(context)
                uuid = AppPref.getuuid(context)!!
                if(uuid.length<5){
                    isLoading.postValue(true)
                    Handler(Looper.getMainLooper()).postDelayed({
                        isNTFS(context)
                        uuid = AppPref.getuuid(context)!!
                        scanOTGAllMedia(type,("content://com.android.externalstorage.documents/tree/$uuid%3A/document/$uuid%3A").toUri(),mFileList)
                        isLoading.postValue(false)
                    },5000)
                }else{
                    scanOTGAllMedia(type,("content://com.android.externalstorage.documents/tree/$uuid%3A/document/$uuid%3A").toUri(),mFileList)
                }
                allFiles[0] = videoList
                allFiles[3] = timeLapseList
            }
            if(type == 1){
                imageList.clear()
                allList.clear()
                isNTFS(context)
                uuid = AppPref.getuuid(context)!!
                scanOTGAllMedia(type,("content://com.android.externalstorage.documents/tree/$uuid%3A/document/$uuid%3A").toUri(),mFileList)
                allFiles[1] = imageList
            }
            if(type == 2){
                audioList.clear()
                allList.clear()
                isNTFS(context)
                uuid = AppPref.getuuid(context)!!
                scanOTGAllMedia(type,("content://com.android.externalstorage.documents/tree/$uuid%3A/document/$uuid%3A").toUri(),mFileList)
                allFiles[2] = audioList
            }
            isLoading.postValue(false)
        } catch (e: Exception) {}

    }
    var uuu = ""
    fun isNTFS(context: Context){
        val p: Process?
        val listMount = java.util.ArrayList<String>()

        try {
            p = Runtime.getRuntime().exec("mount")
            val in2 = BufferedReader(InputStreamReader(p.inputStream))
            var line: String
            while (in2.readLine().also { line = it } != null) {
                listMount.add(line)
                if (line.contains("media_rw")&&!line.contains("sdcard")) {
                    uuu = line.split("media_rw","type")[1].replace("/","").trim()
                    AppPref.setuuid(context, uuu)
                }
            }
        } catch (e: java.lang.Exception) {
            // manage exception
        }
    }
    var proj = arrayOf(
        DocumentsContract.Document.COLUMN_SIZE,
        DocumentsContract.Document.COLUMN_DOCUMENT_ID,
        DocumentsContract.Document.COLUMN_DISPLAY_NAME,
        DocumentsContract.Document.COLUMN_LAST_MODIFIED,
        DocumentsContract.Document.COLUMN_MIME_TYPE
    )
    var DIR = "directory"
    val allList = ArrayList<FileInfo>()
    val videoList = ArrayList<FileInfo>()
    val imageList = ArrayList<FileInfo>()
    val audioList = ArrayList<FileInfo>()
    val timeLapseList = ArrayList<FileInfo>()
    @SuppressLint("Range")
    private fun scanOTGAllMedia(mediaType: Int, rootUri: Uri?, fileList: ArrayList<FileInfo>): ArrayList<FileInfo>{
        if (rootUri == null) return allList

        val uri = DocumentsContract.buildChildDocumentsUriUsingTree(rootUri, DocumentsContract.getDocumentId(rootUri))
        val otherFiles = ArrayList<FileInfo>()

        var cursor: Cursor? = null
        try {
            cursor = context.contentResolver.query(uri, proj, null, null, null)
            if (cursor == null) return allList
            val cursor_index_ID = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            while (cursor.moveToNext()) {
                if (cursor.getString(cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)) != null) {
                    if (cursor.getString(cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)).isNotEmpty()) {
                        if (cursor.getString(cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)).substring(0, 1) != ".") {
                            val split = cursor.getString(cursor_index_ID).split(":".toRegex()).toTypedArray()
                            val type = cursor.getString(cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE))
                            if (type.contains(DIR)) {
                                scanOTGAllMedia(mediaType, DocumentsContract.buildChildDocumentsUriUsingTree(uri, cursor.getString(cursor_index_ID)), fileList)
                            } else if (split != null) {
                                if (split.size == 2) {
                                    val path = "/" + split[1]
                                    if (!type.contains(DIR)){
                                        val name = cursor.getString(cursor.getColumnIndex(
                                            DocumentsContract.Document.COLUMN_DISPLAY_NAME))
                                        val item = FileInfo(path,
                                            AppConst.TYPE_DOWNLOAD_VIDEO,cursor.getLong(cursor.getColumnIndex(
                                                DocumentsContract.Document.COLUMN_SIZE)))
                                        when (MimeUtil.getFileType(item.path)) {
                                            Constant.TYPE_VIDEO -> {
                                                var fileInfo = FileInfo(path, AppConst.TYPE_VIDEO_NORMAL, cursor.getLong(cursor.getColumnIndex(
                                                    DocumentsContract.Document.COLUMN_SIZE)))
                                                fileInfo.uri = DocumentsContract.buildDocumentUriUsingTree(
                                                    uri,
                                                    cursor.getString(cursor_index_ID)
                                                )
                                                if (fileInfo.getLastModified() == 0L) {
                                                    val fileName = fileInfo.name.split(".")[0]
                                                    fileInfo.fileDateTime = AppPref.getFileModifiedTime(context, fileName)
                                                }
                                                if(mediaType==0){
                                                    fileInfo.type=0
                                                    if(fileInfo.name.contains(".avi")){
                                                        timeLapseList.add(fileInfo)
                                                    }else{
                                                        videoList.add(fileInfo)
                                                    }
                                                }

                                            }
                                            Constant.TYPE_IMAGE -> {
                                                var fileInfo = FileInfo(path, AppConst.TYPE_VIDEO_NORMAL, cursor.getLong(cursor.getColumnIndex(
                                                    DocumentsContract.Document.COLUMN_SIZE)))
                                                fileInfo.uri = DocumentsContract.buildDocumentUriUsingTree(
                                                    uri,
                                                    cursor.getString(cursor_index_ID)
                                                )
                                                if (fileInfo.getLastModified() == 0L) {
                                                    val fileName = fileInfo.name.split(".")[0]
                                                    fileInfo.fileDateTime = AppPref.getFileModifiedTime(context, fileName)
                                                }
                                                if(mediaType==1){
                                                    fileInfo.type=1
                                                    imageList.add(fileInfo)
                                                }
                                            }
                                            Constant.TYPE_MUSIC -> {
                                                var fileInfo = FileInfo(path, AppConst.TYPE_AUDIO, cursor.getLong(cursor.getColumnIndex(
                                                    DocumentsContract.Document.COLUMN_SIZE)))
                                                fileInfo.uri = DocumentsContract.buildDocumentUriUsingTree(
                                                    uri,
                                                    cursor.getString(cursor_index_ID)
                                                )
                                                if (fileInfo.getLastModified() == 0L) {
                                                    val fileName = fileInfo.name.split(".")[0]
                                                    fileInfo.fileDateTime = AppPref.getFileModifiedTime(context, fileName)
                                                }
                                                if(mediaType==2){
                                                    fileInfo.type=2
                                                    audioList.add(fileInfo)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } catch (e: IllegalArgumentException) {   //若發生例外情形，將目前組成的列表往上呈，IllegalArgumentException: Failed to determine if 8765-4321:DCIM is child of 8765-4321:: java.io.FileNotFoundException: No root for 8765-4321
            //若發生例外情形，將目前組成的列表往上呈，IllegalArgumentException: Failed to determine if 8765-4321:DCIM is child of 8765-4321:: java.io.FileNotFoundException: No root for 8765-4321
//            FirebaseAnalyticsFactory().getInstance().cLogNonFatalException(e)
//            if(e.toString().contains("No root"))
//                mError = context.getString(R.string.no_otg)
        } catch (e: NullPointerException){  //query可能會有null的情況發生，此處攔截
//            FirebaseAnalyticsFactory().getInstance().cLogNonFatalException(e)
            Log.e("OTG Scanner", e.toString())
        }  catch (e: Exception){  //query可能會有null的情況發生，此處攔截
//            FirebaseAnalyticsFactory().getInstance().cLogNonFatalException(e)
        } finally {
            cursor?.close()
        }
        return allList
    }

    private fun getDownloadFiles(type: Int): ArrayList<FileInfo> {
        val list = ArrayList<FileInfo>()

        var root = if (type == AppConst.TYPE_DOWNLOAD_AUDIO) {
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC)
        } else {
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM)
        }

        var filter = if (isFileNameEditable()) FileFilter(type) else DPBFileFilter(type)
        val dpbDir = File(root.path + AppConst.DIR_DRIVEPROBODY)
        if (!dpbDir.exists()) {
            if (!dpbDir.mkdir()) {
                Log.d(AppConst.TAG, "Fail to create directory")
            }
        }
        if (dpbDir.listFiles(filter) != null) {
            val files = dpbDir.listFiles(filter)
            files.forEach { file ->
                var fileInfo = FileInfo(file.path, type, files.size.toLong())
                if (fileInfo.getLastModified() == 0L) {
                    try {
                        val fileName = file.name.split(".")[0]
                        fileInfo.fileDateTime = AppPref.getFileModifiedTime(context, fileName)
                    } catch (e: Exception) {}
                }
                list.add(fileInfo)
            }
        }
        return list
    }

    private fun isFileNameEditable(): Boolean {
        return AppPref.hasEditedVideo(context)
    }

    fun deleteFile(files: List<FileInfo>, fileType: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            isDeleting.postValue(true)
            try {
                deleteFile(files, fileType, false)
            } catch (e: Exception) {}
            isDeleting.postValue(false)
        }
    }

    private fun isNotThumbnail(path: String) : Boolean {
        return !path.contains(AppConst.DIR_THUMBNAIL)
    }

    fun cancelCmd() {
        downloadJob.cancel()
    }
}