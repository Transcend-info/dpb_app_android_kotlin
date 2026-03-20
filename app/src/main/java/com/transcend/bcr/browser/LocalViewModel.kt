package com.transcend.bcr.browser

import android.app.Application
import android.content.ContentUris
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import androidx.lifecycle.viewModelScope
import com.transcend.bcr.constant.AppConst
import com.transcend.bcr.data.DPBFileFilter
import com.transcend.bcr.data.FileFilter
import com.transcend.bcr.data.FileInfo
import com.transcend.bcr.preference.AppPref
import com.transcend.bcr.utils.FileUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.File

class LocalViewModel(application: Application) : BaseBrowserViewModel(application) {

    private val fileTypes = arrayOf(AppConst.TYPE_DOWNLOAD_VIDEO, AppConst.TYPE_DOWNLOAD_PHOTO, AppConst.TYPE_DOWNLOAD_AUDIO, AppConst.TYPE_DOWNLOAD_TIME_LAPSE)

    var allFiles = HashMap<Int, ArrayList<FileInfo>>()

    fun getFileList() {
        viewModelScope.launch(Dispatchers.IO) {
            isLoading.postValue(true)
            fileTypes.forEach { type ->
                getFileList(type)
            }
            isLoading.postValue(false)
        }
    }

    fun getFileList(type: Int) {
        isLoading.postValue(true)
        try {
            allFiles[type] =  if (FileUtils.useMediaStoreAPI(context)) getDownloadFilesOverQ(type) else getDownloadFiles(type)
        } catch (e: Exception) {}
        isLoading.postValue(false)
    }

    @Throws(Exception::class)
    private fun getDownloadFilesOverQ(type: Int): ArrayList<FileInfo> {
        val list = ArrayList<FileInfo>()
        val selection = "owner_package_name=?"
        val args = arrayOf(AppConst.PACKAGE_NAME)
        if (type == AppConst.TYPE_DOWNLOAD_VIDEO) {
            val columns = arrayOf(
                MediaStore.Video.VideoColumns._ID,
                MediaStore.Video.Media.DISPLAY_NAME,
                MediaStore.Video.Media.DATA,
                MediaStore.MediaColumns.SIZE
            )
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
                    val path = cursor.getString(cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATA))
                    val size = cursor.getInt(cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE))
//
                    val fileInfo = FileInfo(path, if(name.contains(".avi"))AppConst.TYPE_DOWNLOAD_TIME_LAPSE else type, size.toLong())

                    fileInfo.uri = uri
                    if (fileInfo.getLastModified() == 0L) {
                        val fileName = fileInfo.name.split(".")[0]
                        fileInfo.fileDateTime = AppPref.getFileModifiedTime(context, fileName)
                    }
                    if(!name.contains(".avi")){
                        list.add(fileInfo)
                    }
                }
            }
            /**
             * Handle trimmed files without app package name data in some phones over Q
             * Those files can not be queried by MediaStore api, using file io to get complete file list
             * */
            if (AppPref.hasTrimmedVideo(context) || AppPref.hasIncompleteLocalList(context)) {
                var diff = ArrayList<FileInfo>()
                var listByFileIO = getDownloadFiles(type)
                for (info in listByFileIO) {
                    var exist = false
                    for (fileInfo in list) {
                        if (fileInfo.name == info.name) {
                            exist = true
                        }
                    }
                    if (!exist) diff.add(info)
                }
                if (diff.size > 0) {
                    list.plusAssign(diff)
                    AppPref.setIncompleteLocalList(context, true)
                }
            }
            if (AppPref.hasTrimmedVideo(context)) {
                AppPref.setHasTrimmedVideo(context, false)
            }
        } else if (type == AppConst.TYPE_DOWNLOAD_PHOTO) {
            val columns = arrayOf(
                MediaStore.Images.ImageColumns._ID,
                MediaStore.Images.Media.DISPLAY_NAME,
                MediaStore.Images.Media.DATA,
                MediaStore.MediaColumns.SIZE
            )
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
                    val path = cursor.getString(cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATA))
                    val size = cursor.getInt(cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE))
                    if (isNotThumbnail(path)) {
                        var fileInfo = FileInfo(path, type, size.toLong())
                        fileInfo.uri = uri
                        if (fileInfo.getLastModified() == 0L) {
                            val fileName = fileInfo.name.split(".")[0]
                            fileInfo.fileDateTime = AppPref.getFileModifiedTime(context, fileName)
                        }
                        list.add(fileInfo)
                    }
                }
            }
        } else if (type == AppConst.TYPE_DOWNLOAD_AUDIO) {
            val columns = arrayOf(
                MediaStore.Audio.AudioColumns._ID,
                MediaStore.Audio.Media.DISPLAY_NAME,
                MediaStore.Audio.Media.DATA,
                MediaStore.MediaColumns.SIZE
            )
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
                    val path = cursor.getString(cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA))
                    val size = cursor.getInt(cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE))
                    if (isNotThumbnail(path)) {
                        var fileInfo = FileInfo(path, type, size.toLong())
                        fileInfo.uri = uri
                        if (fileInfo.getLastModified() == 0L) {
                            val fileName = fileInfo.name.split(".")[0]
                            fileInfo.fileDateTime = AppPref.getFileModifiedTime(context, fileName)
                        }
                        list.add(fileInfo)
                    }
                }
            }
        }else if (type == AppConst.TYPE_DOWNLOAD_TIME_LAPSE) {
            val columns = arrayOf(
                MediaStore.Video.VideoColumns._ID,
                MediaStore.Video.Media.DISPLAY_NAME,
                MediaStore.Video.Media.DATA,
                MediaStore.MediaColumns.SIZE
            )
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
                    val path = cursor.getString(cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATA))
                    val size = cursor.getInt(cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE))
//
                    val fileInfo = FileInfo(path, if(name.contains(".avi"))AppConst.TYPE_DOWNLOAD_TIME_LAPSE else type, size.toLong())

                    fileInfo.uri = uri
                    if (fileInfo.getLastModified() == 0L) {
                        val fileName = fileInfo.name.split(".")[0]
                        fileInfo.fileDateTime = AppPref.getFileModifiedTime(context, fileName)
                    }
                    if(name.contains(".avi")){
                        list.add(fileInfo)
                    }
                }
            }
            /**
             * Handle trimmed files without app package name data in some phones over Q
             * Those files can not be queried by MediaStore api, using file io to get complete file list
             * */
            if (AppPref.hasTrimmedVideo(context) || AppPref.hasIncompleteLocalList(context)) {
                var diff = ArrayList<FileInfo>()
                var listByFileIO = getDownloadFiles(type)
                for (info in listByFileIO) {
                    var exist = false
                    for (fileInfo in list) {
                        if (fileInfo.name == info.name) {
                            exist = true
                        }
                    }
                    if (!exist) diff.add(info)
                }
                if (diff.size > 0) {
                    list.plusAssign(diff)
                    AppPref.setIncompleteLocalList(context, true)
                }
            }
            if (AppPref.hasTrimmedVideo(context)) {
                AppPref.setHasTrimmedVideo(context, false)
            }
        }
        return list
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
                files.forEach { fileInfo ->
                    deleteDownloadFile(fileInfo)
                }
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