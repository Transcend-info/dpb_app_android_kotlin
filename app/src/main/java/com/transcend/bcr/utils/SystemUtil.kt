package com.transcend.bcr.utils

import android.content.Context
import android.os.Build
import android.os.storage.StorageManager
import java.io.File
import java.lang.reflect.InvocationTargetException

object SystemUtil {
    fun getDeviceName(): String {
        val manufacturer = Build.MANUFACTURER
        val model = Build.MODEL
        return if (model.startsWith(manufacturer)) {
            capitalize(model)
        } else {
            capitalize(manufacturer) + " " + model
        }
    }
    private fun capitalize(s: String?): String {
        if (s == null || s.length == 0) {
            return ""
        }
        val first = s[0]
        return if (Character.isUpperCase(first)) {
            s
        } else {
            Character.toUpperCase(first) + s.substring(1)
        }
    }
    fun getUsbPath(context: Context): String? {
        val TYPE_PUBLIC = 0
        var file: File? = null
        var usbPath: String? = null
        val mStorageManager = context.getSystemService(StorageManager::class.java)
        var mVolumeInfo: Class<*>? = null
        var mDiskInfo: Class<*>? = null
        try {
            mDiskInfo = Class.forName("android.os.storage.DiskInfo")
            val method_isSd = mDiskInfo!!.getMethod("isSd")
            val method_isUsb = mDiskInfo.getMethod("isUsb")

            mVolumeInfo = Class.forName("android.os.storage.VolumeInfo")
            val getVolumes = mStorageManager.javaClass.getMethod("getVolumes")
            val volType = mVolumeInfo!!.getMethod("getType")
            val isMount = mVolumeInfo.getMethod("isMountedReadable")
            val getPath = mVolumeInfo.getMethod("getPath")
            val getDisk = mVolumeInfo.getMethod("getDisk")

            val internalPath = mVolumeInfo.getDeclaredField("internalPath")


            val mListVolumeinfo = getVolumes.invoke(mStorageManager) as List<Any>

            for (i in mListVolumeinfo.indices) {
                val mType = volType.invoke(mListVolumeinfo[i]) as Int
                var isSd = false
                var isUsb = false
                val diskInfo = getDisk.invoke(mListVolumeinfo[i])

                if (diskInfo != null) {
                    isSd = method_isSd.invoke(diskInfo) as Boolean
                    isUsb = method_isUsb.invoke(diskInfo) as Boolean
                }

                if (mType == TYPE_PUBLIC && !isSd && isUsb) {
                    val misMount = isMount.invoke(mListVolumeinfo[i]) as Boolean
                    if (misMount) {
                        file = getPath.invoke(mListVolumeinfo[i]) as File
                        usbPath = file.absolutePath
                        return usbPath
                    }
                }
            }

        } catch (e: Exception) {
            e.printStackTrace()
        } catch (e: ClassNotFoundException) {
            e.printStackTrace()
        } catch (e: NoSuchMethodException) {
            e.printStackTrace()
        } catch (e: IllegalAccessException) {
            e.printStackTrace()
        } catch (e: IllegalArgumentException) {
            e.printStackTrace()
        } catch (e: InvocationTargetException) {
            e.printStackTrace()
        }

        return null
    }
}