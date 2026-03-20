package com.transcend.bcr.support

import android.content.Context
import android.content.pm.ActivityInfo
import android.os.Bundle
import android.util.Log
import android.view.*
import android.widget.ImageView
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.transcend.bcr.DeviceInfo
import com.transcend.bcr.R
import com.transcend.bcr.constant.AppConst
import com.transcend.bcr.constant.Model
import com.transcend.bcr.home.BaseFragment
import com.transcend.bcr.home.DPBInfo
import com.transcend.bcr.preference.AppPref
import org.json.JSONObject
import java.io.BufferedReader
import java.io.File
import java.io.FileInputStream
import java.io.InputStreamReader
import kotlin.collections.ArrayList

class DeviceListFragment : BaseFragment() {
//    private var connectedList = ArrayList<DeviceInfo>()
    private var historyAdapter : DeviceHistoryAdapter? = null
    private var recyclerview : RecyclerView? = null

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        val root = inflater.inflate(R.layout.fragment_device_list, container, false)
        title = context?.resources?.getString(R.string.location_history)?: AppConst.EMPTY

        recyclerview = root.findViewById(R.id.device_history)
        recyclerview?.layoutManager = LinearLayoutManager(context)
        connectedList = getDeviceHistory()
        historyAdapter = context?.let { DeviceHistoryAdapter(it, connectedList) }
        recyclerview?.adapter = historyAdapter

        return root
    }

    override fun onResume() {
        super.onResume()
        val fromMap = arguments?.getBoolean("FROM_MAP")?: false
        if (connectedList.size == 1 && !fromMap) {
            var bundle = Bundle()
            bundle.putString("DEVICE_NAME", connectedList[0].name)
            bundle.putString("DEVICE_MODEL", connectedList[0].model)
            findNavController().navigate(R.id.nav_find_dpb, bundle)
        }
    }

    private fun getDeviceHistory(): ArrayList<DeviceInfo> {
        val history = ArrayList<DeviceInfo>()
        try {
            context?.apply {
                var list = AppPref.getConnectedHistory(this)
                if (list == AppConst.EMPTY) {
                    list = readOldFileList()
                    if (list != null) {
                        copyOldDeviceList(list)
                        deleteOldDeviceList()
                    }
                }
                var deviceList = JSONObject(list)
                deviceList.keys().forEach { key ->
                    var deviceObj = deviceList.get(key) as JSONObject
                    val model = key.substring(0, key.indexOf("/"))
                    var info = DeviceInfo(model)
                    info.name = deviceObj.getString(AppConst.TAG_DPB_WIFI_SSID)
                    try {
                        info.pid = deviceObj.getString(AppConst.TAG_DPB_PID)
                    } catch (e: Exception) {}
                    try {
                        info.lastConnectedTime = deviceObj.getString(AppConst.TAG_LAST_CONNECT_TIME).toLong()
                    } catch (e: Exception) {}
                    if (AppPref.getLastLocation(context, info.name) != AppConst.INIT_LOCATION) {
                        history.add(info)
                    }
                }
            }
        } catch (e: Exception) {}
        history.sortWith(compareByDescending {it.lastConnectedTime})
        return history
    }

    inner class DeviceHistoryAdapter(val context: Context, private val history: List<DeviceInfo>):
        RecyclerView.Adapter<DeviceHistoryAdapter.DeviceViewHolder>() {

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): DeviceViewHolder {
            val inflater = LayoutInflater.from(parent.context)
            val view = inflater.inflate(R.layout.item_device_history, parent, false)
            return DeviceViewHolder(view)
        }

        override fun onBindViewHolder(holder: DeviceViewHolder, position: Int) {
            holder.bind(position)
        }

        override fun getItemCount(): Int {
            return history.size
        }

        inner class DeviceViewHolder(itemView: View): RecyclerView.ViewHolder(itemView) {
            fun bind(position: Int) {
                val device = history[position]
                var productName = device.config.productName
                itemView.findViewById<ImageView>(R.id.iv_device_model).setImageResource(getProductImage(productName))
                itemView.findViewById<TextView>(R.id.tv_ssid).text = device.name
                itemView.findViewById<TextView>(R.id.tv_connected).visibility = View.GONE
                itemView.findViewById<ImageView>(R.id.iv_tag).visibility = View.GONE
                itemView.findViewById<View>(R.id.view_info).setOnClickListener {
                    var bundle = Bundle()
                    bundle.putString("DEVICE_NAME", device.name)
                    bundle.putString("DEVICE_MODEL", device.model)
                    findNavController().navigate(R.id.nav_find_dpb, bundle)
                }
                itemView.findViewById<TextView>(R.id.tv_ssid).setTextColor(ContextCompat.getColor(context, R.color.black))
                if (isCurrentConnected(device.name)) {
                    itemView.findViewById<ImageView>(R.id.iv_device_model).setImageResource(getProductImage(productName))
                }
            }
        }

        private fun isCurrentConnected(deviceName: String): Boolean {
            return deviceName == DPBInfo.name && DPBInfo.isInit
        }

        private fun getProductImage(model: String): Int {
            return when (model) {
                Model.DPB20 -> R.drawable.img_default_dpb20
                Model.DPB52 -> R.drawable.img_default_dpb52
                Model.DPB60 -> R.drawable.img_default_dpb60
                Model.DPB70 -> R.drawable.img_list_dpb70
                Model.DPB40 -> R.drawable.img_default_dpb40
                else        -> R.drawable.img_default_dpb30
            }
        }
    }

    private fun readOldFileList(): String? {
        var result = AppConst.EMPTY
        try {
            val fis = FileInputStream(File(context?.filesDir, "WifiWhitelist.txt"))
            if (fis != null) {
                val isr = InputStreamReader(fis)
                val br = BufferedReader(isr)
                var tmp: String?
                val sb = StringBuilder()
                while (br.readLine().also { tmp = it } != null) {
                    sb.append(tmp)
                }
                fis.close()
                result = sb.toString()
            }
        } catch (ex: Exception) { }
        return result
    }

    private fun copyOldDeviceList(list: String) {
        try {
            var deviceList = JSONObject(list)
            context?.apply {
                AppPref.setConnectedHistory(this, list)
            }
        } catch (e: Exception) {}
    }

    private fun deleteOldDeviceList() {
        try {
            File(context?.filesDir, AppConst.CONNECTED_HISTORY_FILE_NAME).delete()
        } catch (e: Exception) {}
    }
}