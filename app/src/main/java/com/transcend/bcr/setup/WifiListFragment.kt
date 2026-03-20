package com.transcend.bcr.setup

import android.app.*
import android.content.Context
import android.content.DialogInterface
import android.content.Intent
import android.net.wifi.ScanResult
import android.os.Bundle
import android.provider.Settings
import android.util.DisplayMetrics
import android.view.LayoutInflater
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.lifecycle.Observer
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.recyclerview.widget.RecyclerView.Recycler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.transcend.bcr.R
import com.transcend.bcr.constant.AppConst
import com.transcend.bcr.constant.Event
import com.transcend.bcr.constant.Time
import com.transcend.bcr.home.BaseFragment
import com.transcend.bcr.utils.NetworkUtils
import com.transcend.bcr.utils.SDKUtils
import com.transcend.bcr.view.WifiPasswordDialog
import java.lang.Exception

class WifiListFragment : BaseFragment() {
    private var viewModel: WifiListViewModel? = null
    private val coroutineScopeIO = CoroutineScope(Dispatchers.IO)
    private var connectSSID = "DriveProBody"
    private var goToSettings = false
    private var progressDialog  : ProgressDialog? = null
    private var hasConnectedWifi = false

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        viewModel = ViewModelProvider(this).get(WifiListViewModel::class.java)

        val root = inflater.inflate(R.layout.fragment_wifi_list, container, false)
        root.findViewById<TextView>(R.id.refresh_btn).setOnClickListener {
            gotoSystemWifi()
            goToSettings = true
        }
        var recyclerview = root.findViewById<RecyclerView>(R.id.recyclerview)
        recyclerview.layoutManager = CustomLinearLayoutManager(context)

        progressDialog = ProgressDialog(context, R.style.AppAlertDialog)
        getViewModel()?.isScanning?.observe(viewLifecycleOwner, Observer { isScanning ->
            if (isScanning) {
                progressDialog?.setMessage(context?.getString(R.string.msg_please_wait))
                progressDialog?.setButton(
                    DialogInterface.BUTTON_NEGATIVE, context?.getString(R.string.cancel)
                ) { _, _ ->  }
                progressDialog?.show()
            } else {
                progressDialog?.dismiss()
            }
        })

        getViewModel()?.wifiList?.observe(viewLifecycleOwner, Observer { list ->
            if (list?.size == 0 && !goToSettings) {
                gotoSystemWifi()
            } else {
                recyclerview.adapter = context?.let { WiFiApAdapter(it, list) }
            }
        })

        title = context?.resources?.getString(R.string.connecting_your_camera)?: AppConst.EMPTY
        setHasOptionsMenu(true)

        return root
    }

    override fun onBackPressed() {
        var product = arguments?.getString(AppConst.KEY_SELECT_PRODUCT)
        var bundle = Bundle()
        bundle.putString(AppConst.KEY_SELECT_PRODUCT, product)
        findNavController().navigate(R.id.nav_tutorial_wifi_pair, bundle)
    }

    override fun onStart() {
        super.onStart()
        registerWifiScanResultsAvailableFilter()
        registerWifiStateChangedFilter()
    }

    override fun onResume() {
        super.onResume()
        if(!isGPSEnabled()) {
            showAskGpsEnableDialog()
        }
        checkWifi()
        if (isDPBWifi()  && goToSettings) {
            gotoHome("", "")
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        unregisterWifiScanResultsAvailableFilter()
        unregisterWifiStateChangedFilter()
    }

    override fun onWifiConnected() {
        gotoHome()
        progressDialog?.dismiss()
    }

    override fun backHome() {}

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        findNavController().navigate(R.id.nav_tutorial_wifi_pair)
        return super.onOptionsItemSelected(item)
    }

    inner class WiFiApAdapter(val context: Context, var wifiList: List<ScanResult?>?): RecyclerView.Adapter<WiFiApAdapter.WifiApViewHolder>() {
        override fun onCreateViewHolder(
            parent: ViewGroup,
            viewType: Int
        ): WifiApViewHolder {
            val inflater = LayoutInflater.from(parent.context)
            val view = inflater.inflate(R.layout.item_wifi_ap, parent, false)
            val displaymetrics = DisplayMetrics()
            activity?.windowManager?.defaultDisplay?.getMetrics(displaymetrics)
            val lp = view.layoutParams
            lp.height = displaymetrics.heightPixels * 57 / 1000 // The ratio is same as 76 / 1334 (Apple dimension).
            view.layoutParams = lp
            return WifiApViewHolder(view)
        }

        override fun onBindViewHolder(
            holder: WifiApViewHolder,
            position: Int
        ) {
            holder.bind(position)
        }

        override fun getItemCount(): Int {
            return wifiList?.size?: 0
        }

        inner class WifiApViewHolder(itemView: View): RecyclerView.ViewHolder(itemView) {
            fun bind(position: Int) {
                itemView.findViewById<TextView>(R.id.ssid).text = wifiList?.get(position)?.SSID
                itemView.setOnClickListener {
                    wifiList?.get(position)?.SSID?.let { ssid ->
                        showWifiDialog(ssid)
                        connectSSID = ssid
                    }
                }
                wifiList?.get(position)?.let { 
                    if (!isPrivateWiFi(it)) {
                        itemView.findViewById<ImageView>(R.id.item_locked_icon).visibility = View.GONE
                    }
                }
            }
        }

        private fun isPrivateWiFi(item: ScanResult): Boolean {
            val capabilities = item.capabilities
            return capabilities.contains("WPA") || capabilities.contains("wpa") ||
                    capabilities.contains("WEP") || capabilities.contains("wep")
        }
    }

    inner class CustomLinearLayoutManager(context: Context?) :
        LinearLayoutManager(context) {
        override fun onLayoutChildren(recycler: Recycler, state: RecyclerView.State) {
            try {
                super.onLayoutChildren(recycler, state)
            } catch (e: IndexOutOfBoundsException) {
                e.printStackTrace()
            }
        }
    }

    private fun checkWifi() {
        if (activity?.let { NetworkUtils.isWifiEnable(it) } == false) {
            if (SDKUtils.isOverQ()) {
                try {
                    requireActivity().startActivity(Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY))
                } catch (e: Exception) {}
            } else {
                NetworkUtils.getWifiManager(requireActivity().applicationContext).setWifiEnabled(true)
            }
        }
    }

    private fun registerWifiScanResultsAvailableFilter() {
        getViewModel()?.registerWifiScanResultsAvailableFilter()
    }

    private fun registerWifiStateChangedFilter() {
        getViewModel()?.registerWifiStateChangedFilter()
    }

    private fun unregisterWifiScanResultsAvailableFilter() {
        getViewModel()?.unregisterWifiScanResultsAvailableFilter()
    }

    private fun unregisterWifiStateChangedFilter() {
        getViewModel()?.unregisterWifiStateChangedFilter()
    }

    private fun isDPBWifi(): Boolean {
        return getViewModel()?.isDPBWifi()?: false
    }

    private fun showWifiDialog(ssid: String) {
        if (context != null) {
            var dialog = object: WifiPasswordDialog(requireContext()) {
                override fun onApply(wifi: WifiSsidPass) {
                    progressDialog?.show()
                    coroutineScopeIO.launch {
                        if(getViewModel()?.connectDPWiFi(wifi.ssid, wifi.pass) == true) {
                            if (isDPBWifi()) {
                                delay(Time.DELAY_NAVIGATE_HOME)
                                lifecycleScope.launchWhenResumed {
                                    gotoHome(wifi.ssid, wifi.pass)
                                }
                            }
                        }
                    }
                }

                override fun onCancel() {
                }
            }
            dialog.show(WifiPasswordDialog.WifiSsidPass(ssid, ""))
        }
    }

    private fun isGPSEnabled(): Boolean {
        return getViewModel()?.isGPSEnabled()?: true
    }

    private fun showAskGpsEnableDialog() {
        val askDeleteDialog = context?.let {
            AlertDialog.Builder(it, R.style.AppAlertDialog) }
        askDeleteDialog?.setTitle(R.string.for_search_around_device_request_location_permission)
        askDeleteDialog?.setPositiveButton(this?.getString(R.string.ok)
        ) { _, _ ->
            try {
                var intent = Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
                startActivity(intent)
            } catch (e: Exception) {}
        }
        askDeleteDialog?.show()
    }

//    private fun isFineLocationPermissionGranted() : Boolean {
//        return if (SDKUtils.isOverM()) {
//            context?.let {
//                ActivityCompat.checkSelfPermission(
//                    it,
//                    Manifest.permission.ACCESS_FINE_LOCATION
//                )
//            } == PackageManager.PERMISSION_GRANTED
//        } else true
//    }

    fun getViewModel(): WifiListViewModel? {
        return viewModel
    }

    fun gotoHome(ssid: String, password: String) {
        progressDialog?.dismiss()
        getViewModel()?.isScanning?.postValue(false)
        if (!hasConnectedWifi) {
            broadcastEvent(AppConst.EVENT, Event.WIFI_CONNECT)
            hasConnectedWifi = true
        }
    }

    private fun broadcastEvent(key: String, value: String) {
        var broadcast = LocalBroadcastManager.getInstance(requireContext())
        val intent = Intent(AppConst.DPB_EVENT)
        intent.putExtra(key, value)
        broadcast.sendBroadcast(intent)
    }
}