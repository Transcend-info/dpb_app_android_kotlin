package com.transcend.bcr.home


import android.content.Intent
import android.util.Log
import com.google.android.gms.wearable.*
import com.google.android.gms.wearable.WearableListenerService
import com.transcend.bcr.CommandManager
import com.transcend.bcr.DeviceInfo
import com.transcend.bcr.constant.AppConst
import com.transcend.bcr.constant.AppConst.TAG
import com.transcend.bcr.constant.Model
import com.transcend.bcr.preference.AppPref
import com.transcend.bcr.utils.WearOSSupport.isSupportWearOS
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import org.json.JSONObject
import java.util.ArrayList

class WearDataListenerService : WearableListenerService() {
    override fun onDataChanged(dataEvents: DataEventBuffer) {
        Log.d("WearDataListenerService", "Received action:")
        for (event in dataEvents) {
            if (event.type == DataEvent.TYPE_CHANGED) {
                val dataItem = event.dataItem
                if (dataItem.uri.path == "/wear_to_phone") {
                    val dataMap = DataMapItem.fromDataItem(dataItem).dataMap
                    val action = dataMap.getString("message")
                    if (action.toString().contains("device")) {
                        connectedList = getDeviceHistory()
                    } else if (action.toString().contains("open_app")) {
                        val context = applicationContext
                        val intent =
                            context.packageManager.getLaunchIntentForPackage("com.transcend.bcr")
                        intent?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        context.startActivity(intent)
                    } else if (action.toString().contains("now_connect")) {
                        val deviceName = dataMap.getString("deviceName")
                        if (deviceName == DPBInfo.macAddress && DPBInfo.isInit) {
                            sendStateToWear("now_connect", true)
                        }else{
                            sendStateToWear("now_connect", false)
                        }
                    } else if (action.toString().contains("disconnect")) {
                        CommandManager.disconnectBle()
                    }else if (action.toString().contains("now_ble_connect")) {
                        if (DPBInfo.isInit) {
                            sendStateToWear("now_ble_connect", DPBInfo.name)
                        }else{
                            sendStateToWear("now_ble_connect", "false")
                        }
                    }
                }
            }
        }
    }

    var connectedList = ArrayList<DeviceInfo>()

    private fun getDeviceHistory(): ArrayList<DeviceInfo> {
        val history = ArrayList<DeviceInfo>()
        try {
            applicationContext?.apply {
                var list = AppPref.getConnectedHistory(this)
                var deviceList = JSONObject(list)
                val keysToRemove = mutableListOf<String>()
                deviceList.keys().forEach { key ->
                    val model = key.substringBefore("/")
                    if (isSupportWearOS(model)) {
                        keysToRemove.add(key)
                    }
                }
                keysToRemove.forEach { key -> deviceList.remove(key) }
                sendStateToWear("device", deviceList)
            }
        } catch (e: Exception) {
        }
        history.sortWith(compareByDescending { it.lastConnectedTime })
        return history
    }



    private fun sendStateToWear(state: String, value: JSONObject) {
        CoroutineScope(Dispatchers.IO).launch {
            val nodes = Wearable.getNodeClient(applicationContext).connectedNodes.await()
            for (node in nodes) {
                val jsonBytes = value.toString().toByteArray(Charsets.UTF_8)

                Wearable.getMessageClient(applicationContext)
                    .sendMessage(node.id, state, jsonBytes)
                    .await()
            }
        }
    }
    private fun sendStateToWear(state: String, value: String) {
        CoroutineScope(Dispatchers.IO).launch {
            val nodes = Wearable.getNodeClient(applicationContext).connectedNodes.await()
            for (node in nodes) {
                Wearable.getMessageClient(applicationContext)
                    .sendMessage(node.id, state, value.toByteArray(Charsets.UTF_8))
                    .await()
            }
        }
    }

    private fun sendStateToWear(state: String, value: Boolean) {
        Log.d("WearOS_all", "=$value")

        CoroutineScope(Dispatchers.IO).launch {
            val nodes = Wearable.getNodeClient(applicationContext).connectedNodes.await()
            for (node in nodes) {
                val jsonBytes = value.toString().toByteArray(Charsets.UTF_8)

                Wearable.getMessageClient(applicationContext)
                    .sendMessage(node.id, state, jsonBytes)
                    .await()
            }
        }
    }
}