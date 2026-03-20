package com.transcend.bcr.home

import android.app.Application
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.transcend.bcr.R
import com.transcend.bcr.command.Command
import com.transcend.bcr.constant.AppConst
import com.transcend.bcr.constant.Model
import com.transcend.bcr.constant.State
import com.transcend.bcr.settings.ScsiCommand
import com.transcend.bcr.utils.TimeLapse
import com.transcend.bcr.utils.UsbUtils
import com.transcend.bcr.utils.VersionUtils
import com.transcend.bcr.utils.parseSchedule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.Charset


class ScsiHomeViewFragment  (application: Application) : BaseViewModel(application) {
    private val context = application
    var isLoading = MutableLiveData<Boolean>().apply { value = false }
    var isMSDCLoading = MutableLiveData<Boolean>().apply { value = false }
    var isGetInfoDone = MutableLiveData<Boolean>()
    var isMSDCDone = MutableLiveData<Boolean>()
    var ssid = MutableLiveData<String>().apply { value = AppConst.EMPTY }
    var isLoopRec = MutableLiveData<Boolean>().apply { value = false }
    var statusText = MutableLiveData<String>().apply { value = AppConst.EMPTY }
    var videoLength = MutableLiveData<String>().apply { value = AppConst.EMPTY }
    var resolution = MutableLiveData<String>().apply { value = AppConst.EMPTY }
    var microphone = MutableLiveData<String>().apply { value = AppConst.EMPTY }
    var isRecording = MutableLiveData<Boolean>().apply { value = false }
    var productName = MutableLiveData<String>().apply { value = DPBInfo.productName }
    var isStorage = MutableLiveData<String>().apply { value = application.getString(R.string.updating) }
    var isLoopRecord = MutableLiveData<Boolean>().apply { value = false }
    var isMsdcOn = MutableLiveData<Boolean>().apply { value = false }
    var timeLapse = MutableLiveData<String>().apply { value = AppConst.EMPTY }
    var weekLapse = MutableLiveData<String>().apply { value = AppConst.EMPTY }
    var nextDay = MutableLiveData<String>().apply { value = AppConst.EMPTY }
    var storagOrTimeLaspe = MutableLiveData<String>().apply { value = application.getString(R.string.storage)}
    val storageVisible = MutableLiveData<Boolean>().apply { value = true }
    var timeInterval = MutableLiveData<String>().apply { value = AppConst.EMPTY }
    var batteryState = MutableLiveData<String>().apply { value = AppConst.EMPTY }
    var charge = false


    var tryCount = 0
    var ms = 0


    fun getSetting(){
        UsbUtils.init()
        checkSettingsStatus()
        clearDirtyBit()
        viewModelScope.launch(Dispatchers.Main) {
                isMSDCLoading.postValue(false)
                isGetInfoDone.postValue(true)
                Handler(Looper.getMainLooper()).postDelayed({
                    reOpenMSDC()
                    timer(true)
                },3000)
                val time = if(UsbUtils.isLargeSize){
                    15000
                }else{
                    8000
                }
                Handler(Looper.getMainLooper()).postDelayed({
                    isMSDCDone.postValue(true)
                    if(UsbUtils.needRefreshStorage && !UsbUtils.isLargeSize){
                        onGetStorage()
                    }
                },time.toLong())
        }
    }

    fun timer(state:Boolean) {
        Thread {
            while (state) {
                Thread.sleep(1)
                ms++
            }
            if(!state){
                DPBInfo.waitTime = ms
            }
        }.start()
    }

    val commandList = ArrayList<Byte>()
    val BufferAllocate = 4
    var cmd_82h_csw_result = -1

    fun waitMSDC(){
        tryCount+=1
        viewModelScope.launch(Dispatchers.Main) {
            Handler(Looper.getMainLooper()).postDelayed({
//                onGetStorage()
                DPBInfo.isMSDC = false
            },8000)
        }
    }
    fun reOpenMSDC(){
        UsbUtils.needMSDC = false
        DPBInfo.isMSDC = true
        if(DPBInfo.model==Model.DPB10D){
            ScsiCommand.scsiDPBCommandFirst(0xcc.toByte(),4)
        }else{
            ScsiCommand.scsiDPBCommandFirst(0xc8.toByte(),4)
        }
        val byteReceive = ByteBuffer.allocate(BufferAllocate)
        receiveCommand(byteReceive)
    }

    fun clearDirtyBit(){
        if(UsbUtils.needClearDirtyBit && (VersionUtils.numberOf(DPBInfo.fwVersion) >= VersionUtils.numberOf("1.1.0"))){
            DPBInfo.isMSDC = true
            ScsiCommand.scsiDPBCommandFirst(0xc7.toByte(),4)
            val byteReceive = ByteBuffer.allocate(BufferAllocate)
            receiveCommand(byteReceive)
            DPBInfo.isMSDC = false
            UsbUtils.needClearDirtyBit = false
        }
    }
    lateinit var timeLapseBuffer: ByteBuffer
    lateinit var schedule: TimeLapse
    val intervalOptions = listOf(context.resources.getString(R.string.second5), context.resources.getString(R.string.min1),context.resources.getString(R.string.min5), context.resources.getString(R.string.min10), context.resources.getString(R.string.min60))

    private fun checkSettingsStatus(){
        try{

            commandList.add(0x0F)//Command.ChargingStatus

            if(DPBInfo.model==Model.DPB10D){
                commandList.add(0x53)//Command.STORAGE
                commandList.add(0x39)
                commandList.add(0x51)//Command.TimeLapse
            }else{
                commandList.add(0x4B)//Command.STORAGE
                commandList.add(0x39)
            }
            commandList.add(0x34)//Command.BATTERY_STATUS
            commandList.add(0x00)//Command.RESOLUTION
            commandList.add(0x01)//Command.LOOP_RECORD
            commandList.add(0x02)//Command.VIDEO_LENGTH
            commandList.add(0x04)//Command.MICROPHONE
            commandList.add(0x11)//Command.FIRMWARE_VERSION
//            commandList.add(0x39)

            for(i in 0 until commandList.size){
                if(commandList[i]==(0x11).toByte()){
                    ScsiCommand.scsiDPBCommandFirst(commandList[i],5)
                    val byteReceive = ByteBuffer.allocate(5)
                    if (receiveCommand(byteReceive)) {
                        Thread.sleep(10)
                        ScsiCommand.scsiDPBCommandSecond(commandList[i],5)
                        val byteReceive2 = ByteBuffer.allocate(5)
                        if (receiveCommand(byteReceive2)) {
                            parsingResult(byteReceive2,commandList[i])
                        }
                    }
                }else if(commandList[i]==(0x39).toByte()){

                    ScsiCommand.scsiDPBCommandFirst(commandList[i],8)
                    val byteReceive = ByteBuffer.allocate(8)
                    if (receiveCommand(byteReceive)) {
                        Thread.sleep(10)
                        ScsiCommand.scsiDPBCommandSecond(commandList[i],8)
                        val byteReceive2 = ByteBuffer.allocate(8)
                        if (receiveCommand(byteReceive2)) {
                            parsingResult(byteReceive2,commandList[i])
                        }
                    }
                } else if(commandList[i]==(0x4B).toByte()||commandList[i]==(0x53).toByte()){

                    ScsiCommand.scsiDPBCommandFirst(commandList[i],28)
                    val byteReceive = ByteBuffer.allocate(28)
                    if (receiveCommand(byteReceive)) {
                        Thread.sleep(20)
                        ScsiCommand.scsiDPBCommandSecond(commandList[i],28)
                        val byteReceive2 = ByteBuffer.allocate(28)
                        if (receiveCommand(byteReceive2)) {
                            parsingResult(byteReceive2,commandList[i])
                        }
                    }
                }else if(commandList[i]==(0x51).toByte()){
                    Log.d("ScsiCommandsss",""+commandList[i])
                    ScsiCommand.scsiDPBCommandFirst(commandList[i],4)
                    val byteReceive = ByteBuffer.allocate(4)
                    if (receiveCommand(byteReceive)) {
                        Thread.sleep(10)
                        ScsiCommand.scsiDPBCommandSecond(commandList[i],4)
                        timeLapseBuffer = ByteBuffer.allocate(4)
                        if (receiveCommand(timeLapseBuffer)) {
                            schedule = parseSchedule(timeLapseBuffer)

                            if(schedule.index!=0){
                                storageVisible.postValue(false)
                                storagOrTimeLaspe.postValue(context.getString(R.string.time_lapse_interval))
                                val timeText = String.format("%02d:00", schedule.startHour)+" - "+String.format("%02d:00",  schedule.endHour)
                                timeLapse.postValue(timeText)
                                val weekText =  getWeekdayString(schedule.weekdays)
                                weekLapse.postValue(weekText)
                                var selectedIndex = 0
                                //5s 1m 5m 10 60
                                //0 5s 15 30 1m 5m 10 60
                                when (schedule.index) {
                                    0 -> {
                                        selectedIndex = 0
                                    }
                                    1 -> {
                                        selectedIndex = 0
                                    }
                                    4 -> {
                                        selectedIndex = 1
                                    }
                                    5 -> {
                                        selectedIndex = 2
                                    }
                                    6 -> {
                                        selectedIndex = 3
                                    }
                                    7 -> {
                                        selectedIndex = 4
                                    }
                                }
                                timeInterval.postValue(intervalOptions[selectedIndex])
                                if(schedule.startHour >= schedule.endHour){
                                    nextDay.postValue(context.getString(R.string.next_day))
                                }else{
                                    nextDay.postValue("0")
                                }


                            }else{
                                storageVisible.postValue(true)
                            }

                        }
                    }
                }else{
                    Log.d("ScsiCommand",""+commandList[i])
                    ScsiCommand.scsiDPBCommandFirst(commandList[i],4)
                    val byteReceive = ByteBuffer.allocate(BufferAllocate)
                    if (receiveCommand(byteReceive)) {
                        Thread.sleep(20)
                        ScsiCommand.scsiDPBCommandSecond(commandList[i],4)
                        val byteReceive2 = ByteBuffer.allocate(BufferAllocate)
                        if (receiveCommand(byteReceive2)) {
                            parsingResult(byteReceive2,commandList[i])
                        }
                    }
                }

            }
        }catch (e:Exception){

        }

    }

    val weekdayNames = listOf(context.getString(R.string.s_sunday),context.getString(R.string.s_monday),context.getString(R.string.s_tuesday),context.getString(R.string.s_wednesday),context.getString(R.string.s_thursday),context.getString(R.string.s_friday),context.getString(R.string.s_saturday))
    fun getWeekdayString(weekdays: List<Boolean>): String =
        weekdays.mapIndexedNotNull { index, enabled ->
            if (enabled) weekdayNames[index] else null
        }.joinToString(" / ")


    private fun checkStorageStatus(){
        try{
            commandList.clear()
//            if(VersionUtils.numberOf(DPBInfo.fwVersion) >= VersionUtils.numberOf("1.0.9")){
//                commandList.add(0x39)//Command.ReservedSpaceAndVideoSize
            commandList.add(0x53)
                for(i in 0 until commandList.size){
                    ScsiCommand.scsiDPBCommandFirst(commandList[i],8)
                    val byteReceive = ByteBuffer.allocate(8)
                    if (receiveCommand(byteReceive)) {
                        Thread.sleep(10)
                        ScsiCommand.scsiDPBCommandSecond(commandList[i],8)
                        val byteReceive2 = ByteBuffer.allocate(8)
                        if (receiveCommand(byteReceive2)) {
                            parsingResult(byteReceive2,commandList[i])
                        }
                    }
                }
//            }

        }catch (e:Exception){
        }
    }

    fun receiveCommand(byteReceive: ByteBuffer): Boolean {
        byteReceive.order(ByteOrder.LITTLE_ENDIAN)
        var tryGetInfo = true
        var count = 0
        while (tryGetInfo) {
            try {
                if (UsbUtils.usbDeviceConnection == null)
                    UsbUtils.usbDeviceConnection = UsbUtils.usbManager?.openDevice(UsbUtils.usbDevice)
                if (UsbUtils.usbDeviceConnection != null &&
                    UsbUtils.usbDeviceConnection!!.bulkTransfer(UsbUtils.usbEndpointIn, byteReceive.array(), byteReceive.capacity(), 1000) > 0){
                    val cmd_82h_csw = ByteBuffer.allocate(13)
//                    var cmd_82h_csw_result = -1
                    cmd_82h_csw_result = UsbUtils.usbDeviceConnection!!.bulkTransfer(UsbUtils.usbEndpointIn, cmd_82h_csw.array(), cmd_82h_csw.capacity(), 1000)
                    //bCSWStatus if 0 = command passed; 1 = command fail; 2 = phase error
                    return true
                } else {
                    if(DPBInfo.isMSDC){
                        return true
                    }else{
                        count++
                        if (count > 1){
                            tryGetInfo = false
                        }
                    }
                }
                Thread.sleep(20)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
        return false
    }
    var storageState = 0.0
    var resolutionIndex = 0
    var reservedSpace = 0
    var totalSize = 0L
    var freeSize = 0L

    private fun parsingResult(IDTableArray: ByteBuffer, setting: Byte) {
        if(setting==0x00.toByte()){
            val options = DPBInfo.config.getSettingOptions(Command.RESOLUTION)
            resolution.postValue(options[IDTableArray.get(0).toInt()])
            resolutionIndex = IDTableArray.get(0).toInt()
        }else if(setting==0x01.toByte()){
            if(IDTableArray.get(0).toString() == State.ON){
                isLoopRecord.postValue(true)
            }else{
                isLoopRecord.postValue(false)
            }
        }else if(setting==0x02.toByte()){
            val options = DPBInfo.config.getSettingOptions(Command.VIDEO_LENGTH)
            val resourceId = context.resources.getIdentifier(options[IDTableArray.get(0).toInt()], "string", context.packageName)
            val str = context.resources.getString(resourceId).replace("\n", " ").replace("Mins", "Min")
            videoLength.postValue(str)
        }else if(setting==0x04.toByte()){
            if (IDTableArray.get(0).toString() == State.ON) {
                microphone.postValue(context.getString(R.string.on))
            } else {
                microphone.postValue(context.getString(R.string.off))
            }
        }else if(setting==0x34.toByte()){
            if(!charge){
                batteryState.postValue(IDTableArray.get(0).toString())
            }
        }else if(setting==0x39.toByte()){
            val bytes :ByteArray
            var count = 0
            for (i in 0 until IDTableArray.remaining()) {
                if(IDTableArray.get(i).toString()!="0"){
                    count+=1
                }else
                    break
            }
            bytes = ByteArray(count)
            for(i in 0 until count){
                bytes[i] = IDTableArray.get(i)
            }
            val newContent = String(bytes, Charset.forName("UTF-8")).replace("\\s+", "")
            storageState = newContent.split("-")[1].trim().toDouble()
            reservedSpace = newContent.split("-")[0].trim().toInt()
        }else if(setting==0x11.toByte()){
            var count = 0
            for (i in 0 until IDTableArray.remaining()) {
                if(IDTableArray.get(i).toString()!="0"){
                    count+=1
                }else
                    break
            }
            val bytes = ByteArray(count)
            for(i in 0 until IDTableArray.remaining()){
                bytes[i] = IDTableArray.get(i)
            }
            val newContent = String(bytes, Charset.forName("UTF-8")).replace("\\s+", "")
            DPBInfo.fwVersion = newContent
        }else if(setting==0x0F.toByte()){
            if(IDTableArray.get(0).toString()=="1"){
                charge = true
                batteryState.postValue("1")
            }
        }else if(setting==0x4B.toByte()||setting==0x53.toByte()){
            var count = 0
            for (i in 0 until IDTableArray.remaining()) {
                if(IDTableArray.get(i).toString()!="0"){
                    count+=1
                }else
                    break
            }
            val bytes = ByteArray(count)
            for(i in 0 until count){
                bytes[i] = IDTableArray.get(i)
            }
            val newContent = String(bytes, Charset.forName("UTF-8")).replace("\\s+", "")
            val data = (newContent.split("."))[0].split("-")
            totalSize = data[1].toLong()
            freeSize = data[0].toLong()
            if(totalSize>1000000000000){
                UsbUtils.isLargeSize = true
            }
            if(!UsbUtils.needRefreshStorage || UsbUtils.isLargeSize){
                onGetStorage()
            }


        }
    }

    private fun onGetStorage(){
        if(!isLoopRecord.value!!){
//            if(UsbUtils.storage==""){
                viewModelScope.launch(Dispatchers.Main) {
                    var otgUsedSize = totalSize-freeSize
                    var otgTotalSize = totalSize
                    val remainingSize:Double?
                    if(UsbUtils.needRefreshStorage && !UsbUtils.isLargeSize) {
//                        if (UsbUtils.checkOTGPermission(context)) {
                            if ((otgUsedSize == 0L || otgTotalSize == 0L)) {
                                UsbUtils.getUsedAndTotalSize(context)
                                otgUsedSize = UsbUtils.getUsedSize()
                                otgTotalSize = UsbUtils.getTotalSize()
                                UsbUtils.needRefreshStorage = false
                            }
//                        }
                    }

                    if(UsbUtils.isLargeSize){
                        freeSize+=UsbUtils.deleteFileSize
                    }
                    val reverSpace =
                        if (DPBInfo.model == Model.DPB10C) {
                            600
                        } else {
                            if (resolutionIndex == 0 || resolutionIndex == 1) 2000 else 1400
                        }

                        remainingSize = (otgTotalSize - otgUsedSize).toDouble()/(1024*1024)
                        UsbUtils.size = remainingSize
                        var remainingTime = 0.0
                        if(remainingSize>0){
                            if(storageState != 0.0){
                                remainingTime = ((remainingSize-reservedSpace)/(storageState))*180
                                Log.d("dddddd","="+remainingTime)

                            }else{
                                remainingTime -=reverSpace
                                when (resolutionIndex) {
                                    0 -> {
                                        //3minutes 1080P/60fps : 346 MB  (1.95...MB/s)
                                        if(DPBInfo.model == Model.DPB10C){
                                            remainingTime = (remainingSize/346)*180
                                        }else{
                                            remainingTime = (remainingSize/235)*180
                                        }
                                    }
                                    1 -> {
                                        //3minutes 1080P/30fps : 214 MB  (1.4555...MB/s)
                                        if(DPBInfo.model == Model.DPB10C){
                                            remainingTime = (remainingSize/214)*180
                                        }else{
                                            remainingTime = (remainingSize/235)*180
                                        }
                                    }
                                    2 -> {
                                        //3minutes 720P/60fps : 153 MB  (0.86666...MB/s)
                                        if(DPBInfo.model == Model.DPB10C){
                                            remainingTime = (remainingSize/153)*180
                                        }else{
                                            remainingTime = (remainingSize/112)*180
                                        }
                                    }
                                    3 -> {
                                        //3minutes 720P/30fps : 82.7 MB  (0.47888...MB/s)
                                        if(DPBInfo.model == Model.DPB10C){
                                            remainingTime = (remainingSize/82.7)*180
                                        }else{
                                            remainingTime = (remainingSize/112)*180
                                        }
                                    }
                                }
                            }
                            val hour = remainingTime.toInt() / 3600
                            val min = (remainingTime.toInt() - (hour * 3600)) / 60
                            Log.d("dddddd","="+hour+".."+min)

                            if(otgTotalSize==0L){
                                if(tryCount<3){
                                    isMSDCDone.postValue(false)
                                }else{
                                    isStorage.postValue(context.getString(R.string.sdcard_error))
                                }
                            }else{
                                isStorage.postValue(hour.toString() + context.getString(R.string.hr) + " " +
                                        min.toString() + context.getString(R.string.min))

                                UsbUtils.storage = hour.toString() + context.getString(R.string.hr) + " " +
                                        min.toString() + context.getString(R.string.min)
                            }
                        }else{
                            isStorage.postValue("00" + context.getString(R.string.hr) + "00"+context.getString(R.string.min))
                        }

//                    }else{
//                        if(tryCount<3){
//                            isMSDCDone.postValue(false)
//                        }else{
//                            isStorage.postValue(context.getString(R.string.sdcard_error))
//                        }
//                    }
                }
//            }

//            else{
//                val remainingSize:Double?
//                remainingSize = UsbUtils.size
//                var remainingTime = 0.0
//                if(storageState != 0.0){
//                    remainingTime = (remainingSize/(storageState-reservedSpace))*180
//                }else{
//                    when (resolutionIndex) {
//                        0 -> {
//                            //3minutes 1080P/60fps : 346 MB  (1.95...MB/s)
//                            remainingTime = (remainingSize/346)*180
//                        }
//                        1 -> {
//                            //3minutes 1080P/30fps : 214 MB  (1.4555...MB/s)
//                            remainingTime = (remainingSize/214)*180
//                        }
//                        2 -> {
//                            //3minutes 720P/60fps : 153 MB  (0.86666...MB/s)
//                            remainingTime = (remainingSize/153)*180
//                        }
//                        3 -> {
//                            //3minutes 720P/30fps : 82.7 MB  (0.47888...MB/s)
//                            remainingTime = (remainingSize/82.7)*180
//                        }
//                    }
//                }
//                val hour = remainingTime.toInt() / 3600
//                val min = (remainingTime.toInt() - (hour * 3600)) / 60
//                isStorage.postValue(hour.toString() + context.getString(R.string.hr) + " " +
//                        min.toString() + context.getString(R.string.min))
//                UsbUtils.storage = hour.toString() + context.getString(R.string.hr) + " " +
//                        min.toString() + context.getString(R.string.min)
//                isMSDCDone.postValue(true)
//            }
//
        }else{
            isStorage.postValue(context.getString(R.string.video_looping))
            isMSDCDone.postValue(true)
        }
        DPBInfo.isConnect = true
        isMSDCLoading.postValue(false)
//        DPBInfo.isMSDC = false
        isGetInfoDone.postValue(true)
    }
}