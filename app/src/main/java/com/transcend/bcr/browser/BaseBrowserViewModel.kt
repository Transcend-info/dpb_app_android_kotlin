package com.transcend.bcr.browser

import android.Manifest
import android.app.Application
import android.content.ContentUris
import android.content.ContentValues
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Looper
import android.provider.MediaStore
import android.util.Log
import androidx.core.net.toUri
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.transcend.bcr.CommandManager
import com.transcend.bcr.R
import com.transcend.bcr.SingleLiveEvent
import com.transcend.bcr.command.Firebase
import com.transcend.bcr.constant.AppConst
import com.transcend.bcr.constant.Model
import com.transcend.bcr.constant.Time
import com.transcend.bcr.data.FileInfo
import com.transcend.bcr.home.BaseViewModel
import com.transcend.bcr.home.DPBInfo
import com.transcend.bcr.home.MainActivity
import com.transcend.bcr.home.TAG
import com.transcend.bcr.home.TAG.CMD
import com.transcend.bcr.preference.AppPref
import com.transcend.bcr.utils.*
import com.transcend.bcr.view.Toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.*
import java.net.HttpURLConnection
import java.net.URL

open class BaseBrowserViewModel(application: Application) : BaseViewModel(application) {
    private val BUFFER_SIZE = 4096
    private val API_FILE_SYSTEM = "file_system"
    private val API_MEDIA_STORE = "media_store"

    val context = application
    var downloadJob: Job = Job()
    var commandJob: Job = Job()
    var totalByte = 0L

    private var curFileUri: Uri? = null
    private var curFile: File? = null

    private var downloadSequence = 0
    private var isCanceling = false
    private var hasCanceled = false
    private var startDownloadTime = 0L

    var isDPBusy = false
    var isLoading = MutableLiveData<Boolean>().apply { value = true }
    var isDeleting = MutableLiveData<Boolean>()
    var isClearingSocket = MutableLiveData<Boolean>().apply { value = false }
    var downloadBytes = SingleLiveEvent<Long>().apply { value = 0 }
    var isDownloading = MutableLiveData<Boolean>().apply { value = false }
    var isDownloadFail = MutableLiveData<Boolean>().apply { value = false }

    fun executeCmd(cmd: String, par: String = "", str: String = ""): String {
        return try {
            addLog(CMD, "$cmd $par $str")
            CommandManager.execute(cmd, par)
        } catch (e: Exception) {
            isDPBusy = true
            ""
        }
    }

    fun downloadFile(type: Int, fileInfo: FileInfo?, newFileName: String = AppConst.EMPTY) {
        if (fileInfo != null) {
            downloadJob = viewModelScope.launch(Dispatchers.IO) {
                if(DPBInfo.model==Model.DPB10C||DPBInfo.model==Model.DPB10D){
                    val resolver = context.contentResolver
                    val name = if (newFileName != AppConst.EMPTY) newFileName else fileInfo.name
                    val extension = name.substringAfterLast(".", "").lowercase()
                    val mimeType = when (extension) {
                        "avi" -> "video/x-msvideo"
                        "mp4" -> AppConst.MIME_TYPE_MP4
                        "mov" -> AppConst.MIME_TYPE_MOV
                        else  -> "video/*"  // fallback
                    }

                    val contentValues = ContentValues()
                    val uri: Uri
                    val fos: OutputStream?

                    if (type == AppConst.TYPE_AUDIO) {
                        // --------- Audio ---------
                        contentValues.put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                        contentValues.put(MediaStore.MediaColumns.MIME_TYPE, AppConst.MIME_TYPE_WAV)
                        contentValues.put(MediaStore.MediaColumns.OWNER_PACKAGE_NAME, AppConst.PACKAGE_NAME)

                        // API 29+ 使用 RELATIVE_PATH
                        contentValues.put(
                            MediaStore.Audio.Media.RELATIVE_PATH,
                            Environment.DIRECTORY_MUSIC + AppConst.DIR_DRIVEPROBODY
                        )

                        uri = resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, contentValues)!!

                    } else {
                        // --------- Video ---------
                        contentValues.put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                        contentValues.put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                        contentValues.put(MediaStore.MediaColumns.OWNER_PACKAGE_NAME, AppConst.PACKAGE_NAME)

                        contentValues.put(
                            MediaStore.Video.Media.RELATIVE_PATH,
                            Environment.DIRECTORY_DCIM + AppConst.DIR_DRIVEPROBODY
                        )

                        uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, contentValues)!!
                    }

                    fos = resolver.openOutputStream(uri, "w")   // ← 不再用 FileOutputStream

                    // --------- Copying data ---------
                    val inputStream = resolver.openInputStream(fileInfo.uri!!)!!
                    val buffer = ByteArray(BUFFER_SIZE)
                    var length: Int
                    var count = 0L

                    while (inputStream.read(buffer).also { length = it } > 0 && isDownloadActive()) {
                        fos!!.write(buffer, 0, length)
                        count += length
                        downloadBytes.postValue(count)
                    }

                    fos?.close()
                    inputStream.close()

                    isLoading.postValue(false)
                    toastStatus(R.string.download_done)
                }
                else{
                    downloadFile(type, fileInfo.name, newFileName)
                    /** Record mapping first because we can not infer file modified time after file name being updated*/
                    if (newFileName != AppConst.EMPTY) {
                        try {
                            val fileName = newFileName.split(".")[0]
                            setFileModifiedTime(fileName, fileInfo.getLastModified())
                        } catch (e: Exception) {}
                    }
                }
            }
        }
    }

    private fun toastStatus(msgId: Int) {
        Looper.prepare()
        var toast = Toast()
        context?.apply { toast.show(this, this.resources.getString(msgId)) }
        Looper.loop()
    }

    fun downloadFile(type: Int, fileName: String, newFileName: String = AppConst.EMPTY) {
        var fileUrl = getDownloadUrl(type, fileName)
        var url = URL(fileUrl)
        Log.d(AppConst.TAG, "downloadFile $fileUrl")
        var connection = url.openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = Time.TIMEOUT_DOWNLOAD
            connection.readTimeout = Time.TIMEOUT_DOWNLOAD
            connection.connect()
        } catch (e: Exception) {
//            broadcastEvent(AppConst.ACTION_CAMERA_DISCONNECT)
            return
        }

        var root = if (type == AppConst.TYPE_AUDIO) {
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC)
        } else {
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM)
        }
        var dir = root.path + AppConst.DIR_DRIVEPROBODY

        try {
            if (isHttpOK(connection)) {
                totalByte = connection.contentLength.toLong()
                downloadBytes.postValue(0)
                isDownloading.postValue(true)
                isDownloadFail.postValue(false)
                if (DiskUtils.isStorageSpaceEnough(totalByte)) {
                    if (FileUtils.useMediaStoreAPI(context)) {
                        var path = downloadByUri(connection, if (newFileName != AppConst.EMPTY) newFileName else fileName)
                        if (path != null && type != AppConst.TYPE_PHOTO) {
                            checkFile(path)
                        }
                    } else {
                        var name = if (newFileName != AppConst.EMPTY) newFileName else fileName
                        download(connection, name, dir)
                    }
                } else {
                    sendDownloadFailEvent("full storage")
                }
                isDownloading.postValue(false)
            }
        } catch (e: Exception) {
            isDownloadFail.postValue(true)
            sendDownloadFailEvent(e.javaClass.toString())
        }
    }

    private fun getDownloadUrl(type: Int, fileName: String): String {
        var ip = getIP()
        var root = getRootDir()
        return if (type == AppConst.TYPE_VIDEO_NORMAL) {
            val dir = AppConst.DIR_VIDEO
            "http://$ip/$root/$dir/$fileName"
        } else if (type == AppConst.TYPE_VIDEO_EMR) {
            val dir = AppConst.DIR_VIDEO
            val emr = AppConst.DIR_EMR
            "http://$ip/$root$emr/$dir/$fileName"
        } else if (type == AppConst.TYPE_PHOTO) {
            val dir = AppConst.DIR_PHOTO
            "http://$ip/$root/$dir/$fileName"
        } else {
            val dir = AppConst.DIR_AUDIO
            "http://$ip/$root/$dir/$fileName"
        }
    }

    private fun downloadByUri(connection: HttpURLConnection, uniqueName: String): String? {
        var uri: Uri?
        var length: Int
        var count = 0L
        val resolver = context.contentResolver
        val contentValues = ContentValues()
        try {
            contentValues.put(MediaStore.MediaColumns.OWNER_PACKAGE_NAME, AppConst.PACKAGE_NAME)
            contentValues.put(MediaStore.MediaColumns.DISPLAY_NAME, uniqueName)
            //contentValues.put(MediaStore.MediaColumns.SIZE, total)
            if (uniqueName.lowercase().contains(AppConst.EXTENSION_JPG)) {
                contentValues.put(MediaStore.MediaColumns.MIME_TYPE, AppConst.MIME_TYPE_JPG)
                contentValues.put(
                    MediaStore.Images.Media.RELATIVE_PATH,
                    Environment.DIRECTORY_DCIM + AppConst.DIR_DRIVEPROBODY
                )
                uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues)
            } else {
                if (uniqueName.lowercase().contains(AppConst.EXTENSION_MOV)) {
                    contentValues.put(MediaStore.MediaColumns.MIME_TYPE, AppConst.MIME_TYPE_MOV)
                    contentValues.put(
                        MediaStore.Video.Media.RELATIVE_PATH,
                        Environment.DIRECTORY_DCIM + AppConst.DIR_DRIVEPROBODY
                    )
                    uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, contentValues)
                } else if (uniqueName.lowercase().contains(AppConst.EXTENSION_WAV)) {
                    contentValues.put(MediaStore.MediaColumns.MIME_TYPE, AppConst.MIME_TYPE_WAV)
                    contentValues.put(
                        MediaStore.Video.Media.RELATIVE_PATH,
                        Environment.DIRECTORY_MUSIC + AppConst.DIR_DRIVEPROBODY
                    )
                    uri = resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, contentValues)
                } else {
                    contentValues.put(MediaStore.MediaColumns.MIME_TYPE, AppConst.MIME_TYPE_MP4)
                    contentValues.put(
                        MediaStore.Video.Media.RELATIVE_PATH,
                        Environment.DIRECTORY_DCIM + AppConst.DIR_DRIVEPROBODY
                    )
                    uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, contentValues)
                }
            }
            curFileUri = uri
            if (uri != null) {
                startDownloadTime = System.currentTimeMillis()
                val fos = resolver.openOutputStream(uri, "rw")
                var inputStream = connection.inputStream
                val buffer = ByteArray(BUFFER_SIZE)
                while ((inputStream.read(buffer).also { length = it }) > 0 && isDownloadActive()) {
                    fos?.write(buffer, 0, length)
                    count += length
                    downloadBytes.postValue(count)
                }
                fos?.flush()
                fos?.close()
                inputStream?.close()
                connection?.disconnect()
            }

            if (!uniqueName.lowercase().contains(AppConst.EXTENSION_JPG)) {
                val endTime = System.currentTimeMillis()
                if (endTime - startDownloadTime >= 1000) {
                    val downloadRate = ((count / 1024) / ((endTime - startDownloadTime) / 1000)).toInt()
                    analyzeDownloadResult(getFileType(uniqueName), Firebase.VALUE_DOWNLOAD_SUCCESS, downloadRate, 0)
                }
            }
        } catch (e: Exception) {
            isDownloadFail.postValue(true)
            delCurFile()
            analyzeDownloadResult(getFileType(uniqueName), Firebase.VALUE_DOWNLOAD_FAIL, 0, 0)
            sendDownloadFailEvent(e.javaClass.toString(), API_MEDIA_STORE)
            return ""
        }
        return uri?.path
    }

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
            while ((inputStream.read(buffer).also { length = it }) > 0 && isDownloadActive()) {
                fos?.write(buffer, 0, length)
                count += length
                downloadBytes.postValue(count)
            }
            fos?.close()
            inputStream?.close()
            connection?.disconnect()
            if (!uniqueName.lowercase().contains(AppConst.EXTENSION_JPG) &&
                !uniqueName.lowercase().contains(AppConst.EXTENSION_WAV)) {
                val endTime = System.currentTimeMillis()
                if (endTime - startDownloadTime >= 1000) {
                    val downloadRate = ((count / 1024) / ((endTime - startDownloadTime) / 1000)).toInt()
                    analyzeDownloadResult(getFileType(uniqueName), Firebase.VALUE_DOWNLOAD_SUCCESS, downloadRate, 0)
                }
            }
        } catch (e: Exception) {
            delCurFile()
            analyzeDownloadResult(getFileType(uniqueName), Firebase.VALUE_DOWNLOAD_FAIL, 0, 0)
            sendDownloadFailEvent(e.javaClass.toString(), API_FILE_SYSTEM)
            return ""
        }
        return file.absolutePath
    }

    fun setCancelState() {
        downloadJob.cancel()
    }

    @Throws(Exception::class)
    private fun checkFile(outputPath: String) {
        try {
            if (FileUtils.useMediaStoreAPI(context)) {
                var path = ""
                if (curFileUri != null) {
                    val id = curFileUri?.lastPathSegment
                    val selection = MediaStore.Video.VideoColumns._ID + "=?"
                    val args = arrayOf(id)
                    val columns = arrayOf(
                        MediaStore.Video.VideoColumns._ID,
                        MediaStore.Video.Media.DATA
                    )
                    val cursor = context.contentResolver.query(
                        MediaStore.Video.Media.EXTERNAL_CONTENT_URI, columns,
                        selection, args, null
                    )
                    if (cursor != null && cursor.count > 0) {
                        cursor.moveToNext()
                        path = cursor.getString(cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATA))
                    }
                }
                val file = File(path)
                if (file.length() > 0 && file.length() != totalByte) {
                    delCurFile()
                    isDownloadFail.postValue(true)
                    AppPref.setIncompleteDownload(context, true)
                    sendDownloadFailEvent("incomplete download", API_MEDIA_STORE)
                }
            } else {
                if (!isFile(outputPath)) {
                    isDownloadFail.postValue(true)
                    sendDownloadFailEvent("file not exists", API_FILE_SYSTEM)
                }
            }
        } catch (e: Exception) {}
    }

    private fun isFile(path: String?): Boolean {
        return if (null == path) false else isFile(File(path))
    }

    private fun isFile(file: File): Boolean {
        return isExist(file) && file.isFile
    }

    private fun isExist(file: File?): Boolean {
        return null != file && file.exists()
    }

    private fun delCurFile() {
        if (curFileUri != null) {
            val id = curFileUri?.lastPathSegment
            val resolver = context.contentResolver
            if (curFileUri?.path?.contains("video") == true) {
                resolver.delete(
                    MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                    MediaStore.Video.VideoColumns._ID + "=?", arrayOf(id)
                )
            } else {
                resolver.delete(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    MediaStore.Images.ImageColumns._ID + "=?", arrayOf(id)
                )
            }
        } else {
            if (curFile?.delete() == false) { Log.d(AppConst.TAG, "Fail to delete file") }
        }
    }

    fun deleteFile(files: List<FileInfo>, fileType: Int, isDownload: Boolean) {
        commandJob = viewModelScope.launch(Dispatchers.IO) {
            isDeleting.postValue(true)
            try {
                files.forEach { fileInfo ->
                    if (isDownload) {
                        deleteDownloadFile(fileInfo)
                    } else if(DPBInfo.model==Model.DPB10C||DPBInfo.model==Model.DPB10D){
                        UsbUtils.deleteFileSize += fileInfo.size
                        if(fileType==AppConst.TYPE_PHOTO){
                            val dFile = DocumentFile.fromSingleUri(context, fileInfo.path.toUri())
                            dFile?.delete()
                        }else{
                            val dFile = DocumentFile.fromSingleUri(context, fileInfo.uri!!)
                            dFile?.delete()
                        }
                    } else {
                        deleteRemoteFile(fileInfo.path)
                        delay(Time.DELAY_DELETE_VIDEO)
                        if (DPBInfo.config.isTmpFileAvailable && fileType != AppConst.TYPE_PHOTO) {
                            val ip = getIP()
                            val root = getRootDir()
                            val dir =  AppConst.DIR_TEMP
                            val fileName =  fileInfo.name
                            if (fileType == AppConst.TYPE_VIDEO_EMR) {
                                val emr = AppConst.DIR_EMR
                                deleteRemoteFile("http://$ip/$root$emr/$dir/$fileName")
                            } else {
                                deleteRemoteFile("http://$ip/$root/$dir/$fileName")
                            }
                            delay(Time.DELAY_DELETE_TMP_VIDEO)
                        }
                    }
                }
            } catch (e: Exception) {}
            isDeleting.postValue(false)
        }
    }

    private fun deleteRemoteFile(path : String) {
        val httpPath = path + AppConst.HTTP_DEL_FILE_CMD
        try {
            val url = URL(httpPath)
            val urlConnection = url.openConnection() as HttpURLConnection
            urlConnection.connect()
            if (urlConnection.responseCode == HttpURLConnection.HTTP_OK) {
                urlConnection.disconnect()
            }
        } catch (ex: Exception) {
            Log.e(AppConst.TAG, "Exception: $ex")
        }
    }

    fun deleteDownloadFile(fileInfo: FileInfo) {
        if (FileUtils.useMediaStoreAPI(context)) {
            if (fileInfo.uri == null) {
                fileInfo.uri = findUri(fileInfo)
            }
            val uri = fileInfo.uri
            val id = uri?.lastPathSegment
            val resolver = context.contentResolver
            val result = if (uri == null) {
                0
            } else if (uri.toString().contains("video")) {
                resolver.delete(
                    MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                    MediaStore.Video.VideoColumns._ID + "=?", arrayOf(id)
                )
            } else if (uri.toString().contains("audio")) {
                resolver.delete(
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                    MediaStore.Audio.AudioColumns._ID + "=?", arrayOf(id)
                )
            } else {
                resolver.delete(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    MediaStore.Images.ImageColumns._ID + "=?", arrayOf(id)
                )
            }
            if (result == 0) {
                var file = File(getDownloadPath(fileInfo.type) + fileInfo.name)
                if (!file.delete()) { Log.d(AppConst.TAG, "Fail to delete file") }
            }
        } else {
            var file = File(getDownloadPath(fileInfo.type) + fileInfo.name)
            if (!file.delete()) { Log.d(AppConst.TAG, "Fail to delete file") }
        }
    }

    private fun findUri(fileInfo: FileInfo): Uri? {
        return try {
            when (fileInfo.type) {
                AppConst.TYPE_DOWNLOAD_PHOTO -> findPhotoUri(fileInfo)
                AppConst.TYPE_DOWNLOAD_AUDIO -> findAudioUri(fileInfo)
                else                         -> findVideoUri(fileInfo)
            }
        } catch (e: Exception) {
            null
        }
    }

    @Throws(Exception::class)
    private fun findVideoUri(fileInfo: FileInfo): Uri? {
        val columns = arrayOf(
            MediaStore.Video.VideoColumns._ID,
            MediaStore.Video.Media.DISPLAY_NAME
        )
        val selection = "owner_package_name=?"
        val args = arrayOf(AppConst.PACKAGE_NAME)
        val cursor = context.contentResolver.query(
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI, columns,
            selection, args, null
        )
        if (cursor != null && cursor.count > 0) {
            while (cursor.moveToNext()) {
                val uri = ContentUris.withAppendedId(
                    MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                    cursor.getInt(cursor.getColumnIndexOrThrow(MediaStore.Video.VideoColumns._ID)).toLong()
                )
                val name = cursor.getString(cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME))
                if (name == fileInfo.name) {
                    return uri
                }
            }
        }
        return null
    }

    @Throws(Exception::class)
    private fun findPhotoUri(fileInfo: FileInfo): Uri? {
        val columns = arrayOf(
            MediaStore.Images.ImageColumns._ID,
            MediaStore.Images.Media.DISPLAY_NAME
        )
        val selection = "owner_package_name=?"
        val args = arrayOf(AppConst.PACKAGE_NAME)
        val cursor = context.contentResolver.query(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI, columns,
            selection, args, null
        )
        if (cursor != null && cursor.count > 0) {
            while (cursor.moveToNext()) {
                val uri = ContentUris.withAppendedId(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    cursor.getInt(cursor.getColumnIndexOrThrow(MediaStore.Images.ImageColumns._ID)).toLong()
                )
                val name = cursor.getString(cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME))
                if (name == fileInfo.name) {
                    return uri
                }
            }
        }
        return null
    }

    @Throws(Exception::class)
    private fun findAudioUri(fileInfo: FileInfo): Uri? {
        val columns = arrayOf(
            MediaStore.Audio.AudioColumns._ID,
            MediaStore.Audio.Media.DISPLAY_NAME
        )
        val selection = "owner_package_name=?"
        val args = arrayOf(AppConst.PACKAGE_NAME)
        val cursor = context.contentResolver.query(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, columns,
            selection, args, null
        )
        if (cursor != null && cursor.count > 0) {
            while (cursor.moveToNext()) {
                val uri = ContentUris.withAppendedId(
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                    cursor.getInt(cursor.getColumnIndexOrThrow(MediaStore.Audio.AudioColumns._ID)).toLong()
                )
                val name = cursor.getString(cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME))
                if (name == fileInfo.name) {
                    return uri
                }
            }
        }
        return null
    }

    private fun getDownloadPath(fileType: Int): String {
        return if (fileType == AppConst.TYPE_DOWNLOAD_AUDIO) {
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC).path + AppConst.DIR_DRIVEPROBODY
        } else {
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM).path + AppConst.DIR_DRIVEPROBODY
        }
    }

    private fun isHttpOK(connection: HttpURLConnection): Boolean {
        return connection.responseCode == HttpURLConnection.HTTP_OK
    }

    fun getRootDir(): String {
        return DPBInfo.config.fileDirRoot
    }

    fun getIP(): String {
        return AppConst.IP
    }

    fun getUri(): String {
        return AppConst.IP
    }

    fun playTmpFile(): Boolean {
        return true
    }

    fun cancelDownload() {
        addLog(CMD, "Cancel download")
        downloadJob.cancel()
        delCurFile()
        val cancelTime = (System.currentTimeMillis() - startDownloadTime) / 1000
        downloadBytes.value?.apply {
            if (cancelTime > 0) {
                val downloadRate = ((this / 1024) / cancelTime).toInt()
                analyzeDownloadResult("", Firebase.VALUE_DOWNLOAD_CANCEL, downloadRate, cancelTime.toInt())
            }
        }
    }

    fun isDownloadActive(): Boolean {
        return downloadJob.isActive && !isCanceling
    }

    fun checkPermission(activity: MainActivity) : Boolean {
        if (SDKUtils.isOverS()) {
            return true
        }
        if (context != null &&
            (!PermissionUtils.isWritePermissionGranted(context) ||
                    !PermissionUtils.isReadPermissionGranted(context))) {
            activity.requestStoragePermission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            return false
        }
        return true
    }

    private fun getFileType(fileName: String): String {
        return if (fileName.lowercase().contains(AppConst.EXTENSION_WAV)) {
            Firebase.VALUE_DOWNLOAD_AUDIO
        } else if (fileName.lowercase().contains(AppConst.EXTENSION_JPG)) {
            Firebase.VALUE_DOWNLOAD_IMAGE
        } else {
            Firebase.VALUE_DOWNLOAD_VIDEO
        }
    }

    private fun setFileModifiedTime(fileName: String, datetime: Long) {
        AppPref.setFileModifiedTime(context, fileName, datetime)
    }

    private fun analyzeDownloadResult(fileType: String, status: String, rate: Int, cancelTime: Int) {
        Firebase.analyzeDownloadResult(context, fileType, status, rate, cancelTime)
    }

    private fun sendDownloadFailEvent(reason: String, downloadAPI: String = "none") {
        Firebase.sendDownloadFailEvent(context, reason, downloadAPI)
    }
}