package com.transcend.bcr.home

import android.app.Application
import android.os.Environment
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.transcend.bcr.constant.AppConst
import com.transcend.bcr.constant.Time
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

private var logs: Queue<String> = LinkedList()

object TAG {
    val CMD = "CMD"
    val PAGE = "PAGE"
    val STATUS = "STATUS"
    val EVENT = "EVENT"
}

open class BaseViewModel(application: Application) : AndroidViewModel(application) {
    private val context = application
    private val logFileRootDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
    private val dpDir = "DriveProBody"
    private val logSize = 50
    private val logFile = "log.txt"

    fun addLog(tag: String, input: String) {
        val log = "${getTime()},$tag,$input"
        if (logs.size > logSize) {
            logs.remove()
        }
        logs.add(log)
    }

    fun writeLog() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val logFile = File(context.cacheDir, logFile)
                if (!logFile.exists()) {
                    logFile.createNewFile()
                }
                var iterator = logs.iterator()
                while (iterator.hasNext()) {
                    logFile?.appendText("${iterator.next()} \n")
                }
                logs.clear()
            } catch (e: java.lang.Exception) {}
        }
    }

    private fun getTime(): String {
        val format = SimpleDateFormat("yyyy-MM-dd_HH:mm:ss.SSS")
        val calendar = Calendar.getInstance()
        return format.format(calendar.timeInMillis)
    }

    suspend fun getLog() = CoroutineScope(Dispatchers.IO).async {
        var result = JSONObject()
        try {
            val logFile = File(context.cacheDir, logFile)
            if (logFile.exists()) {
                logFile?.forEachLine {
                    var logInfo = it.split(",")
                    var logObject = JSONObject()
                    logObject.put("TAG", logInfo[1])
                    logObject.put("CmdData", logInfo[2])
                    result.put(logInfo[0], logObject)
                }
            }
        } catch (e: Exception) {}
        return@async result.toString()
    }.await()

    fun clearLog() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val logFile = File(context.cacheDir, logFile)
                if (logFile.exists()) {
                    /** Remove old log was recorded more than one day */
                    if (System.currentTimeMillis() - logFile.lastModified() > Time.DURATION_MAX_COMMAND_LOG) {
                        if (!logFile.delete()) { Log.d(AppConst.TAG, "Fail to delete file") }
                    }
                }
            } catch (e: java.lang.Exception) {}
        }
    }
}