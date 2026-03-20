package com.transcend.bcr.browser

import android.app.Application
import android.content.ContentValues
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Looper
import android.provider.MediaStore
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.transcend.bcr.R
import com.transcend.bcr.constant.AppConst
import com.transcend.bcr.constant.Model
import com.transcend.bcr.data.FileInfo
import com.transcend.bcr.home.DPBInfo
import com.transcend.bcr.preference.AppPref
import com.transcend.bcr.utils.FileUtils
import com.transcend.bcr.utils.UsbUtils
import com.transcend.bcr.view.Toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.MalformedURLException
import java.net.URL

class PhotoViewerViewModel(context: Application) : BaseBrowserViewModel(context) {

    var photoCounts = MutableLiveData<ArrayList<FileInfo>>()

    var fileList = ArrayList<FileInfo>()
    var fileName = MutableLiveData<String>().apply { value = "" }
    var fileInfo = MutableLiveData<FileInfo>().apply { value = FileInfo("",  0, 0L) }
    var isDownload = false
    var isTypeC = false
    var fileIndex = 0

    fun load(index: Int) {
        if (index >= 0 && index < fileList.size) {
            fileIndex = index
            updateFileName(fileList[fileIndex].name)
            updateFileInfo(fileList[fileIndex])
        }
    }
    fun load() {
        if (fileIndex >= 0 && fileIndex < fileList.size) {
            updateFileName(fileList[fileIndex].name)
            updateFileInfo(fileList[fileIndex])
        }
    }
    fun getFileIndex(fileName: String): Int {
        for (i in 0 until fileList.size) {
            if (fileList[i].name == fileName) {
                return i
            }
        }
        return -1
    }

    private fun updateFileName(name: String) {
        fileName.postValue(name)
    }

    private fun updateFileInfo(info: FileInfo) {
        fileInfo.postValue(info)
    }
    private val BUFFER_SIZE = 4096
    fun downloadFile(newFileName: String = AppConst.EMPTY) {
        downloadJob = viewModelScope.launch(Dispatchers.IO) {
            if (fileIndex >= 0 && fileIndex < fileList.size) {
                if(DPBInfo.model==Model.DPB10C||DPBInfo.model==Model.DPB10D){
                    val resolver = context.contentResolver
                    var root = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM)
                    var dir = root.path + AppConst.DIR_DRIVEPROBODY
                    val name = if(newFileName!=AppConst.EMPTY){
                        newFileName
                    }else{
                        fileList[fileIndex].name
                    }
                    val fos : OutputStream?

                    if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.R){
                        val contentValues = ContentValues()
                        contentValues.put(MediaStore.MediaColumns.MIME_TYPE, AppConst.MIME_TYPE_JPG)
                        contentValues.put(MediaStore.MediaColumns.OWNER_PACKAGE_NAME, AppConst.PACKAGE_NAME)
                        contentValues.put(MediaStore.MediaColumns.DISPLAY_NAME,name)
                        contentValues.put(
                            MediaStore.Images.Media.RELATIVE_PATH,
                            Environment.DIRECTORY_DCIM + AppConst.DIR_DRIVEPROBODY
                        )

                        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues)
                        fos = resolver.openOutputStream(uri!!, "rw")
                    }else{
                        val file = File(dir, name)
                        fos = FileOutputStream(file)
                    }

                    val inputStream = resolver.openInputStream(fileList[fileIndex].uri!!)
                    val buffer = ByteArray(BUFFER_SIZE)
                    var length: Int
                    var count = 0L
                    while ((inputStream!!.read(buffer).also { length = it }) > 0 && isDownloadActive()) {
                        fos?.write(buffer, 0, length)
                        count += length
                        downloadBytes.postValue(count)
                    }
                    fos?.close()
                    inputStream?.close()
                    toastStatus(R.string.download_done)
                }else{
                    downloadFile(AppConst.TYPE_PHOTO, fileList[fileIndex].name, newFileName)
                    /** Record mapping first because we can not infer file modified time after file name being updated*/
                    if (newFileName != AppConst.EMPTY) {
                        try {
                            val fileName = newFileName.split(".")[0]
                            AppPref.setFileModifiedTime(context, fileName, fileList[fileIndex].getLastModified())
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

    fun deleteFile() {
        if (fileIndex >= 0 && fileIndex < fileList.size) {
            var fileInfo = fileList[fileIndex]
            var path =""
            path = if((DPBInfo.model==Model.DPB10C||DPBInfo.model==Model.DPB10D)&&!isDownload){
                getDownloadUrlTypeC(fileInfo)
            }else{
                getDownloadUrl(fileInfo)
            }
            viewModelScope.launch(Dispatchers.IO) {
                isLoading.postValue(true)
                var fileType = if (isDownload) AppConst.TYPE_DOWNLOAD_PHOTO else AppConst.TYPE_PHOTO
                var list = ArrayList<FileInfo>()
                list.add(FileInfo(path, fileType, 0L))
                deleteFile(list, fileType, isDownload)
                isLoading.postValue(false)
                refreshList(fileIndex)
//                load(fileIndex)
            }
        }
    }

    private fun refreshList(removeIndex: Int) {
        fileList.removeAt(removeIndex)
        if (fileIndex >= fileList.size) {
            fileIndex = fileList.size-1
        }
        photoCounts.postValue(ArrayList(fileList))
    }

    fun getCurFilePath(): String? {
        return if (fileIndex >= 0 && fileIndex < fileList.size) {
            if (FileUtils.useMediaStoreAPI(context)) {
                fileList[fileIndex].uri.toString()
            } else {
                fileList[fileIndex].path
            }
        } else {
            null
        }
    }

    fun getCurFileName(): String? {
        return if (fileIndex >= 0 && fileIndex < fileList.size) {
            fileList[fileIndex].name
        } else {
            AppConst.EMPTY
        }
    }

    fun getDownloadUrlTypeC(fileInfo: FileInfo) : String {
        UsbUtils.uuid = AppPref.getuuid(context)!!
        fileInfo.path = fileInfo.path.substring(0,fileInfo.path.length).replace("/","%2F")
        return "content://com.android.externalstorage.documents/tree/"+ UsbUtils.uuid +"%3A/document/"+ UsbUtils.uuid +"%3A"+fileInfo.path
    }
    fun getDownloadUrl(fileInfo: FileInfo) : String {
        val fileName = fileInfo.name
        if(isTypeC){
            UsbUtils.uuid = AppPref.getuuid(context)!!
            fileInfo.path = fileInfo.path.substring(1,fileInfo.path.length).replace("/","%2F")
            return "content://com.android.externalstorage.documents/tree/"+ UsbUtils.uuid +"%3A/document/"+ UsbUtils.uuid +"%3A"+fileInfo.path
        }else if(isDownload){
            return if (fileInfo.path != AppConst.EMPTY) {
                fileInfo.path
            } else {
                getDownloadPath() + fileName
            }
        }else {
            var ip = AppConst.IP
            val root = DPBInfo.config.fileDirRoot
            var dir = AppConst.DIR_PHOTO
            return "http://$ip/$root/$dir/$fileName"
        }
    }

    private fun getDownloadPath(): String {
        return Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM).path + AppConst.DIR_DRIVEPROBODY
    }
}