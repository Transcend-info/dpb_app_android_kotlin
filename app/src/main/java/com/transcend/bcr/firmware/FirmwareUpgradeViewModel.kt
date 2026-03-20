package com.transcend.bcr.firmware

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiManager
import android.net.wifi.WifiNetworkSpecifier
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.core.net.toUri
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import com.transcend.bcr.CommandManager
import com.transcend.bcr.R
import com.transcend.bcr.command.Command
import com.transcend.bcr.constant.*
import com.transcend.bcr.home.DPBInfo
import com.transcend.bcr.preference.AppPref
import com.transcend.bcr.settings.ScsiCommand
import com.transcend.bcr.utils.*
import kotlinx.coroutines.*
import java.io.*
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.Charset
import java.text.SimpleDateFormat

class FirmwareUpgradeViewModel(application: Application) : AndroidViewModel(application) {
    private val TAG = "FirmwareUpgrade"
    private val UPGRADE_CMD = "3027"
    private val BUFFER = 4096
    private val BOUNDARY = "*****"
    private val HYPHENS = "--"
    private val CRLF = "\r\n"
    private val UTF_8 = Charset.forName("UTF-8")

    private val context = application

    var isUpgrading = MutableLiveData<Boolean>().apply { value = false }
    var isUpgradeDone = MutableLiveData<Boolean>().apply { value = false }
    var isUpgradeFail = MutableLiveData<Boolean>().apply { value = false }
    var isLoading = MutableLiveData<Boolean>().apply { value = false }
    var isDPBWifiOn = MutableLiveData<Boolean>().apply { value = false }
    var startCheckUpgrade = MutableLiveData<Boolean>().apply { value = false }
    var isConnectFail = MutableLiveData<Boolean>().apply { value = false }
    var hintText = MutableLiveData<String>().apply { value = AppConst.EMPTY }
    var isDisconnect = false

    private var countDownTimer = Runnable {
        onUpgradeSuccess()
    }
    private var firmwareCheckTimer = Runnable {
        checkUpgradeStatus()
    }
    private var wifiTimer: Job = Job()

    /** Wi-Fi */
    @kotlin.jvm.Throws(Exception::class)
    fun connectDPBWifi(ssid: String, password: String){
        Log.d(TAG, "Connect ssid:$ssid password:$password")
        if (SDKUtils.isOverT()) {
            isLoading.postValue(true)
        }
        var deferred = CompletableDeferred<Boolean>()
        if (SDKUtils.isOverQ()) {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val networkRequest = NetworkRequest.Builder()
                .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
                .setNetworkSpecifier(
                    WifiNetworkSpecifier.Builder()
                        .setSsid(ssid)
                        .setWpa2Passphrase(password)
                        .build()
                )
                .build()

            var networkCallback = object: ConnectivityManager.NetworkCallback() {
                override fun onUnavailable() {
                    Log.d(TAG, "Network unavailable")
                    deferred.complete(false)
                    isLoading.postValue(false)
                    isConnectFail.postValue(true)
                }

                override fun onAvailable(network: Network) {
                    Log.d(TAG, "Network available")
                    cm.bindProcessToNetwork(network)
                    deferred.complete(true)
                    if (isWifiConnected()) {
                        broadcastEvent(Event.WIFI_CONNECT)
                        isLoading.postValue(false)
                    }
                }
            }
            cm.requestNetwork(networkRequest, networkCallback, Time.TIMEOUT_WIFI_CONNECT)
        }
    }

    fun onDisconnected() {
        isDisconnect = true
    }

    fun prepareUpgrade(model: String) {
        isLoading.postValue(true)
        if(DPBInfo.model!=Model.DPB5071&& DPBInfo.model!=Model.DPB5070){
            CommandManager.execute(Command.RECORDING_MODE, Parameter.STOP_REC) { _, status ->
                if (status == State.SUCCESS) {
                    clearAndUpload(model)
                } else {
                    CommandManager.execute(Command.RECORDING_MODE) { value, status ->
                        if (status == State.SUCCESS && value == State.RECORD_MODE_PAUSE_RECORD) {
                            clearAndUpload(model)
                        }
                    }
                }
            }
        }else{
            writeFa992("00030E0",model)
        }

    }

    private fun writeFa992(data:String,model: String) {
        CommandManager.execute2(Command.FA99,data) { value, status ->
            if (status == State.SUCCESS) {
                Handler(Looper.getMainLooper()).postDelayed({
                    clearAndUpload(model)
                },3000)

            }
        }
    }

    fun prepareUpgrade() {
        viewModelScope.launch(Dispatchers.IO) {
            isUpgrading.postValue(true)

            val isFindDevice = UsbUtils.isOtgDeviceExist(context!!)
            if(isFindDevice){
                ScsiCommand.init()
                UsbUtils.uuid = AppPref.getuuid(context!!)!!
                android.os.Handler(Looper.getMainLooper()).postDelayed({
                    var destDFile=  DocumentFile.fromTreeUri(context!!, "content://com.android.externalstorage.documents/tree/${UsbUtils.uuid}%3A/document/${UsbUtils.uuid}%3A".toUri())
                    val fwDir = File(context!!.cacheDir.toURI())
                    var filePath: File? = null
                    for (file in fwDir.listFiles()!!) {
                        if (file.name.replace("FWDB", "DPB").contains(DPBInfo.model)) {
                            filePath = file
                        }
                    }
                    val dir = File(filePath?.path!!)
//                        dir.setWritable(true)
//                        context!!.grantUriPermission(context!!.packageName, destDFile?.uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
                    val dFile = destDFile?.createFile(UsbUtils.getFileTypeDetail(dir.absolutePath), filePath.name)
                    val resolver = context.contentResolver
                    val outputStream = resolver.openOutputStream(dFile!!.uri)
                    copyFile(dir, outputStream)
                    outputStream?.flush()
                    outputStream?.close()
                    UsbUtils.fixDFileSizeIsZero(dFile)
                    Thread.sleep(5000)
                    fwUpgrade()
                }, 10)
            }
        }

    }

    val EOF: Int = -1
    protected fun copyFile(source: File, output: OutputStream?): Long {
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var count: Long = 0
        val fis = FileInputStream(source)
        try {
            var n = 0
            while (EOF != fis.read(buffer).also { n = it }) {
                output?.write(buffer, 0, n)
                count += n.toLong()
            }
        } finally {
            output?.flush()
            fis.close()
            output?.close()
        }
        return count
    }

    fun fwUpgrade(){
        ScsiCommand.rebotCommand(0x4D.toByte())
        DPBInfo.isMSDC = false
        android.os.Handler(Looper.getMainLooper()).postDelayed({
            isUpgrading.postValue(false)
        },3000)
    }

    private fun clearAndUpload(model: String) {
        isLoading.postValue(false)
        AppPref.setAttemptUpgradeModel(context, model)
        viewModelScope.launch(Dispatchers.IO) {
            isUpgrading.postValue(true)
            CommandManager.execute(Command.CLEAR_DIR) { _, status ->
                Log.d(TAG, "CLEAR_DIR: $status")
                if (status == State.SUCCESS) {
                    viewModelScope.launch(Dispatchers.IO) {
                        if (uploadFirmware(model)) {
                            if (needChangeRecordMode())  {
                                switchToRecording()
                            } else {
                                delay(Time.DELAY_CLEAR_SYSTEM_DIR)
                                startUpgrade()
                            }
                        } else {
                            onUpgradeFail()
                        }
                    }
                } else {
                    onUpgradeFail()
                }
            }
        }
    }

    /**
     * Workaround flow for specific firmware version which not reboot to upgrade
     * Switch DPB into recording to receive reboot event
     * */
    private fun needChangeRecordMode(): Boolean {
        return if (DPBInfo.pid == "5033" && (DPBInfo.fwVersion == "1.4.0" || DPBInfo.fwVersion == "1.4.1")) {
            true
        } else if (DPBInfo.pid == "5060" && DPBInfo.fwVersion == "1.1.1") {
            true
        } else {
            false
        }
    }

    private fun switchToRecording() {
        CommandManager.execute(Command.RECORDING_MODE, Parameter.START_REC) { _, _ ->
            viewModelScope.launch(Dispatchers.IO) {
                delay(Time.DELAY_START_RECORD)
                startUpgrade()
            }
        }
    }

    private fun startUpgrade() {
        CommandManager.execute(Command.UPGRADE_FIRMWARE) { response, status ->
            Log.d(TAG, "UPGRADE_FIRMWARE $status")
            if (status == State.SUCCESS) {
                startUpgradeCountdown()
            } else {
                if (!DPBInfo.hasBluetooth) {
                    onUpgradeFail()
                } else {
                    /** Some DPB does not respond upgrade command status
                     * and reboot directly*/
                    startUpgradeCountdown()
                }
            }
        }
    }

    private fun uploadFirmware(model: String): Boolean {
        return try {
            val ip = AppConst.IP
            val path = "//"
            val task = "http://$ip$path"
            val firmware = AppPref.getCloudFwBinName(context, model)
            val response = uploadFirmware(context, task, firmware)
            Log.d(TAG, "UploadFirmware response $response")
            if((DPBInfo.model== Model.DPB5071) && VersionUtils.numberOf(DPBInfo.fwVersion) < VersionUtils.numberOf("1.5.0")&&isUploadSuccess(response)){
                uploadFirmware(context, task, "LD96580A.bin")
            }
            isUploadSuccess(response)
        } catch (e: Exception) {
            Log.d(TAG, "UploadFirmware $e")
            if (DPBInfo.model == Model.DPB5033 && isOldFirmware(DPBInfo.fwVersion, "1.2.3")) {
                true // Some firmware version of DPB5033 not respond uploading result
            } else if (DPBInfo.model == Model.DPB5060 && isOldFirmware(DPBInfo.fwVersion, "1.2")) {
                true // Some firmware version of DPB5060 not respond uploading result
            } else {
                false
            }
        }
    }

    @Throws(IOException::class)
    fun uploadFirmware(context: Context, task: String, path: String): String? {
        Log.d("qweqweqw=",path)
        var connection = newHttpURLConnection(task)
        connection.connect()
        var dos = DataOutputStream(connection.outputStream)
        dos.writeBytes(HYPHENS + BOUNDARY + CRLF)
        dos.writeBytes(contentDisposition(path) + CRLF)
        dos.writeBytes(contentType(path) + CRLF)
        dos.writeBytes(CRLF)
        var inputStream = newInputStreamFromCache(context, path)
        val total = inputStream?.available()
        if (inputStream == null || total == 0) {
            return ""
        }
        var length = 0
        val buffer = ByteArray(BUFFER)
        while (hasBuffer(inputStream.read(buffer).also {
                if (it != null) {
                    length = it
                }
            })) {
            dos.write(buffer, 0, length)
        }
        dos.writeBytes(CRLF)
        dos.writeBytes(HYPHENS + BOUNDARY + HYPHENS)
        if (isHttpOK(connection)) {
            var reader = newBufferedReader(connection)
            val buf = StringBuilder()
            var data: String?
            while (hasLine(reader.readLine().also { data = it })) {
                buf.append(data)
                if (data?.contains("</Function>") == true) {
                    break
                }
            }
            return buf.toString()
        }
        return ""
    }
    /*
    /** Upload md5 information for fw checking */
    private fun uploadMD5File(model: String): Boolean {
        return try {
            val ip = AppConst.IP
            val path = "/SYSTEM/"
            val task = "http://$ip$path"
            val md5 = AppPref.getFwBinCheckSumFromCloud(context, model).substring(8)
            val md5File = File(context.cacheDir.path+"/$md5")
            md5File.createNewFile()
            var inputStream = FileInputStream(md5File)
            var connection = newHttpURLConnection(task)
            connection.connect()
            var dos = DataOutputStream(connection.outputStream)
            dos.writeBytes(HYPHENS + BOUNDARY + CRLF)
            dos.writeBytes("Content-Disposition: form-data; name=\"$md5\"; filename=\"$md5\"" + CRLF)
            dos.writeBytes(contentType(path) + CRLF)
            dos.writeBytes(CRLF)

            if (inputStream == null) {
                return false
            }
            var length = 0
            val buffer = ByteArray(BUFFER)
            while (hasBuffer(inputStream?.read(buffer).also {
                    if (it != null) {
                        length = it
                    }
                })) {
                dos.write(buffer, 0, length)
            }
            dos.writeBytes(CRLF)
            dos.writeBytes(HYPHENS + BOUNDARY + HYPHENS)
            if (isHttpOK(connection)) {
                var reader = newBufferedReader(connection)
                val buf = StringBuilder()
                var data: String?
                while (hasLine(reader.readLine().also { data = it })) {
                    buf.append(data)
                    if (data?.contains("</Function>") == true) {
                        break
                    }
                }
                return isUploadSuccess(buf.toString())
            }
            false
        } catch (e: Exception) {
            Log.d(TAG, "UploadMD5File $e")
            false
        }
    }*/

    @Throws(IOException::class)
    private fun newHttpURLConnection(task: String): HttpURLConnection {
        val TIMEOUT = 5 * 1000
        val url = URL(task)
        val conn = url.openConnection() as HttpURLConnection
        conn.readTimeout = TIMEOUT
        conn.connectTimeout = TIMEOUT
        conn.requestMethod = "POST"
        conn.useCaches = false
        conn.doInput = true
        conn.doOutput = true
        conn.setRequestProperty("Connection", "Keep-Alive")
        conn.setRequestProperty("Content-Type", "multipart/form-data; boundary=$BOUNDARY")
        return conn
    }

    private fun contentDisposition(path: String): String {
        val title = PathUtils.getTitle(path)
        val name = PathUtils.getName(path)
        return "Content-Disposition: form-data; name=\"$title\"; filename=\"$name\""
    }

    private fun contentType(path: String): String {
        return "Content-Type: null"
    }

    @Throws(IOException::class)
    private fun newBufferedReader(conn: HttpURLConnection): BufferedReader {
        val inputStream = conn.inputStream
        val isr = InputStreamReader(inputStream, UTF_8)
        return BufferedReader(isr)
    }

    @Throws(IOException::class)
    private fun newInputStreamFromCache(context: Context, path: String): InputStream? {
        val fwBinFile = getDownloadedFwFile(context, path) ?: return null
        return FileInputStream(fwBinFile)
    }

    private fun getDownloadedFwFile(context: Context, fileName: String?): File? {
        val dir = File(context.cacheDir.toURI())
        if (dir.exists() && dir.listFiles() != null) {
            for (f in dir.listFiles()) {
                if (f.name.contains(PathUtils.getTitle(fileName))) {
                    return f
                }
            }
        }
        return null
    }

    @Throws(IOException::class)
    private fun isHttpOK(conn: HttpURLConnection): Boolean {
        return conn.responseCode == HttpURLConnection.HTTP_OK
    }

    private fun hasBuffer(length: Int): Boolean {
        return length > 0
    }

    private fun hasLine(s: String): Boolean {
        return !isEmpty(s)
    }

    private fun isEmpty(s: String?): Boolean {
        return null == s || s.isEmpty()
    }

    private fun startUpgradeCountdown() {
        if(DPBInfo.model==Model.DPB5071|| DPBInfo.model==Model.DPB5070){
            android.os.Handler(Looper.getMainLooper()).postDelayed(countDownTimer, 90 * 1000L)
            android.os.Handler(Looper.getMainLooper()).postDelayed(firmwareCheckTimer, 50 * 1000L)
        }else{
            android.os.Handler(Looper.getMainLooper()).postDelayed(countDownTimer, DPBInfo.config.fwUpgradeTime)
            android.os.Handler(Looper.getMainLooper()).postDelayed(firmwareCheckTimer, Time.DELAY_CHECK_UPGRADE_STATUS)
        }

    }

    private fun isUploadSuccess(response: String?): Boolean {
        return response?.contains(UPGRADE_CMD) == true && response.contains(State.COMMAND_SUCCESS)
    }

    /** If upgrading process starts, DPB will disconnect and shutdown
     * If DPB does not shutdown, we consider it as failed to upgrade firmware
     * */
    private fun checkUpgradeStatus() {
//        if (!isDisconnect) {
//            onUpgradeFail()
//        }
        startCheckUpgrade.postValue(true)
    }

    private fun onUpgradeSuccess() {
        isUpgrading.postValue(false)
        isUpgradeDone.postValue(true)
    }

    fun onUpgradeNotify() {
        onUpgradeSuccess()
        Handler(Looper.getMainLooper()).removeCallbacks(countDownTimer)
    }

    fun onUpgradeFail() {
        hintText.postValue(context.resources.getString(R.string.msg_upgrade_firmware_failed))
        isUpgrading.postValue(false)
        isUpgradeDone.postValue(true)
        isUpgradeFail.postValue(true)
        Handler(Looper.getMainLooper()).removeCallbacks(countDownTimer)
        setDelayUpgradeFw(false, Time.DELAY_HOUR_FIRMWARE_UPGRADE)
    }

    fun setDelayUpgradeFw(isReset: Boolean, hoursLater: Long) {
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
        AppPref.setDelayUpgradeFw(context, timeLater)
    }

    fun isWifiConnected(): Boolean {
        val info = (context.getSystemService(Context.WIFI_SERVICE) as WifiManager).connectionInfo
        return DPBInfo.name == info.ssid.replace("\"", "")
    }

    fun openDPBWifi() {
        isLoading.postValue(true)

        if (shouldForce2Ghz()) {
            CommandManager.execute(Command.WIFI_BAND, Parameter.BAND_2POINT4_GHZ) { _, status ->
                if (status == State.SUCCESS) {
                    executeWifiOpen()
                }
            }
        } else {
            executeWifiOpen()
        }

        setWifiNotifyTimeout()
    }
    private fun shouldForce2Ghz(): Boolean {
        return hasMultiWifiChannel() && !NetworkUtils.is5GBandSupported(context)
    }
    private fun isDp507x(): Boolean {
        return DPBInfo.model == Model.DPB5071 || DPBInfo.model == Model.DPB5070
    }
    private fun executeWifiOpen() {
        if (isDp507x()) {
            CommandManager.execute2(Command.FA99, "0003101") { value, _ ->
                Log.d(TAG, "openDPBWifi: $value")
                wifiTimer.cancel()
            }
        } else {
            CommandManager.execute(Command.WIFI, Parameter.OPEN_WIFI) { value, _ ->
                Log.d(TAG, "openDPBWifi: $value")
                wifiTimer.cancel()
            }
        }
    }


    private fun setWifiNotifyTimeout() {
        wifiTimer = viewModelScope.launch {
            delay(Time.TIMEOUT_WAIT_WIFI_NOTIFY)

            if (isDp507x()) {
                CommandManager.execute2(Command.FA99, "000210") { value, _ ->
                    Log.d(TAG, "openDPBWifi: $value")
                    isDPBWifiOn.postValue(true)
                }
            } else {
                CommandManager.execute(Command.WIFI) { value, _ ->
                    Log.d(TAG, "Wifi status: $value")
                    if (value != State.WIFI_OFF) {
                        isDPBWifiOn.postValue(true)
                    }
                }
            }
        }
    }


    private fun hasMultiWifiChannel(): Boolean {
        return DPBInfo.config.hasMultiWifiChannel
    }

    private fun isOldFirmware(currentVer: String, targetFwVer: String): Boolean {
        if (!RegexUtils.isVersion(currentVer)) {
            return false
        }
        val current = VersionUtils.numberOf(currentVer)
        val target = VersionUtils.numberOf(targetFwVer)
        return target > current
    }

    private fun broadcastEvent(event: String, value: String = "") {
        var broadcast = LocalBroadcastManager.getInstance(context)
        val intent = Intent(AppConst.DPB_EVENT)
        intent.putExtra(AppConst.EVENT, event)
        intent.putExtra(AppConst.VALUE, value)
        broadcast.sendBroadcast(intent)
    }
}