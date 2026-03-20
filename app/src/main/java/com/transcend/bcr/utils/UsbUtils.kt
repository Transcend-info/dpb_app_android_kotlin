package com.transcend.bcr.utils

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.hardware.usb.*
import android.net.Uri
import android.os.Build
import android.os.storage.StorageManager
import android.provider.DocumentsContract
import android.system.Os
import android.system.StructStatVfs
import androidx.documentfile.provider.DocumentFile
//import com.github.mjdev.libaums.UsbMassStorageDevice
import com.transcend.bcr.usb.UsbMassStorageDevice
import com.transcend.bcr.home.DPBInfo
import com.transcend.bcr.preference.AppPref
import java.io.File
import java.io.FileNotFoundException
import java.lang.reflect.InvocationTargetException
import java.net.URLConnection

object UsbUtils {
    val ACTION_USB_PERMISSION = "com.transcend.bcr.USB_PERMISSION"
    var usbManager: UsbManager? = null
    var usbDevice: UsbDevice? = null
    var uuid: String = ""
    var uri = ""
    var devices : Array<UsbMassStorageDevice>? = null
    var storage:String = ""
    var size:Double = 0.0
    var needMSDC = false
    var isLargeSize = false
    var deleteFileSize = 0L
    var needRefreshStorage = true
    var needClearDirtyBit = true
    var usbDeviceConnection: UsbDeviceConnection? = null
    var usbEndpointIn: UsbEndpoint? = null
    var usbEndpointOut: UsbEndpoint? = null
    var usbInterface: UsbInterface? = null

    fun getUsedSize(): Long{
        return usedSize
    }
    fun isUsbInitialized(): Boolean {
        return usbInterface != null
    }
    fun getTotalSize(): Long{
        return totalSize
    }
    private var usedSize: Long = 0L
    private var totalSize: Long = 0L
     fun getUsedAndTotalSize(context: Context){
        if (hasUSBPermission()) {  //有權限才索取OTG空間大小
            val usbPath = getUsbPath(context)
            if (usbPath != null) {
                    val docTreeUri = DocumentsContract.buildDocumentUriUsingTree(
                        rootUri, DocumentsContract.getTreeDocumentId(
                            rootUri
                        )
                    )
                    try {
                        val stats = getFileStats(docTreeUri)
                        val blockSize = stats!!.f_bsize
                        val totalSpace = stats.f_blocks * blockSize
                        val freeSpace = stats.f_bfree * blockSize
                        val usedSpace = totalSpace - freeSpace
                        usedSize = usedSpace
                        totalSize = totalSpace
                    } catch (e: Exception) {
                    } catch (e: FileNotFoundException) {
                    }

            }
        }
    }

    fun getFileStats(docTreeUri: Uri): StructStatVfs? {
//        val providerClient: ContentProviderClient = context.contentResolver?.acquireContentProviderClient(uri)
       try {
           val pfd = MainApplication.getInstance()?.contentResolver?.openFileDescriptor(
               docTreeUri,
               "r"
           )
           val statFs = Os.fstatvfs(pfd?.fileDescriptor)
           pfd?.close()
           return statFs
       }catch (e:Exception){

       }
       return null
    }

    fun getUsbPath(context: Context): String? {
        val TYPE_PUBLIC = 0
        var file: File? = null
        var usbPath: String? = null
        val mStorageManager =context.getSystemService(Context.STORAGE_SERVICE) as StorageManager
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

    fun isOtgDeviceExist(context: Context): Boolean{
        try{
            usbManager = context.getSystemService(Context.USB_SERVICE) as UsbManager
            devices = UsbMassStorageDevice.getMassStorageDevices(context)
            if (devices!!.size == 0) {
//                clear()
//            SecurityScsi.clearAll()
                return false
            }
            usbDevice = devices!![0].usbDevice
            DPBInfo.pid =  Integer.toHexString(devices!![0].usbDevice.productId)
            Constant.OTG_ROOT = "/"
            return true
        }catch (e:Exception){
            return false
        }
    }
    fun init() {
        var EndIn: UsbEndpoint? = null
        var EndOut: UsbEndpoint? = null
        if (usbDevice != null && usbDevice!!.interfaceCount > 0) {
            usbInterface = usbDevice!!.getInterface(0)
            for (i in 0 until usbInterface!!.endpointCount) {
                if (usbInterface!!.getEndpoint(i).type == UsbConstants.USB_ENDPOINT_XFER_BULK) {
                    if (usbInterface!!.getEndpoint(i).direction == UsbConstants.USB_DIR_IN) {
                        EndIn = usbInterface!!.getEndpoint(i)
                    } else {
                        EndOut = usbInterface!!.getEndpoint(i)
                    }
                }
            }
        }
        if (EndIn != null && EndOut != null) {
            usbEndpointIn = EndIn
            usbEndpointOut = EndOut
        }
    }
    fun checkOTGPermission(context: Context): Boolean{   //確認是否有權限，沒有的話則索求權限
        if (hasUSBPermission()){
            return checkOTGPermission(context,true)
        } else {
            doUSBRequestPermission(context)
        }
        return false
    }

    fun checkOTGPermission(context: Context, needRequest:Boolean): Boolean {
        val devices = UsbMassStorageDevice.getMassStorageDevices(context)
        if (devices.isEmpty())  return false

        try {
            val otgKey = AppPref.getOTGKey(context, devices[0].usbDevice.serialNumber)
            if (!otgKey.equals("")) {
                val uriSDKey = Uri.parse(otgKey)
                val f = DocumentFile.fromTreeUri(context, uriSDKey)
                if (f != null) {
                    var count = 0   //判斷該檔案存不存在，給予權限後可能會有延遲所以在此處做等待
                    while (!f.exists() && count < 2){
                        Thread.sleep(500)
                        count ++
                    }
                    if (f.exists()) {
                        setRoot(context, Uri.parse(otgKey))
                        return true
                    }
                }
            }
        } catch (e: SecurityException){
        }
        return false
    }
    var rootUri: Uri? = null
    var rootFile: DocumentFile? = null
    fun setRoot(context: Context, uri: Uri){
        rootUri = uri
        rootFile = DocumentFile.fromTreeUri(context, uri)
        Constant.OTG_ROOT = "/"
    }

    fun fixDFileSizeIsZero(changeNameDFile: DocumentFile) {
        //android10在寫入usb檔案之後，再下一次插拔之後，檔案會變成0kb，測試發現，要重write過檔案，
        //下次插拔才會正常顯示，故這邊採用rename的方式 2019/11/1 → 20200615更新
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val realName = changeNameDFile.name
            val tmpName = "_$realName"
            val isASuccess = changeNameDFile.renameTo("_FWDB5013.bin")
            if (isASuccess) {
                val isBSuccess = changeNameDFile.renameTo("FWDB5013.bin")
            }
        }
    }

    fun getFileTypeDetail(absPath: String?): String{
        val fileNameMap = URLConnection.getFileNameMap()
        var type: String = ""
        try {
            if (absPath != null && !absPath.contains("#")) {
                type = fileNameMap.getContentTypeFor("/data/user/0/com.transcend.bcr/cache/FWDB5013.bin")
            }
        } catch (e: IllegalStateException){
        } catch (e:NullPointerException){

        }

        return type
    }

    fun hasUSBPermission(): Boolean {
        if (usbManager == null || usbDevice == null)
            return false
        return usbManager?.hasPermission(usbDevice) ?: false
    }

    fun doUSBRequestPermission(context: Context) {
        if (usbManager == null || usbDevice == null)
            if(!isOtgDeviceExist(context)) {
                return
            }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val explicitIntent = Intent(ACTION_USB_PERMISSION)
            explicitIntent.setPackage(context.packageName)
            val permissionIntent = PendingIntent.getBroadcast(
                context,
                0,
                explicitIntent,
                 PendingIntent.FLAG_MUTABLE
            )
            usbManager?.requestPermission(usbDevice, permissionIntent)
        }else {
            val permissionIntent = PendingIntent.getBroadcast(
                context,
                0,
                Intent(ACTION_USB_PERMISSION),
                PendingIntent.FLAG_UPDATE_CURRENT
            )
            usbManager?.requestPermission(usbDevice, permissionIntent)
        }
    }
}