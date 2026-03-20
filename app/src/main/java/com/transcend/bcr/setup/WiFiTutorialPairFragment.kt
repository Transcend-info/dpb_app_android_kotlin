package com.transcend.bcr.setup

import android.Manifest
import android.app.Activity
import android.app.ProgressDialog
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.PorterDuff
import android.location.LocationManager
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.Bundle
import android.provider.Settings
import android.view.*
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.res.ResourcesCompat
import androidx.navigation.fragment.findNavController
import com.transcend.bcr.R
import com.transcend.bcr.command.Firebase
import com.transcend.bcr.constant.AppConst
import com.transcend.bcr.constant.Model
import com.transcend.bcr.home.BaseFragment
import com.transcend.bcr.preference.AppPref
import com.transcend.bcr.utils.NetworkUtils
import com.transcend.bcr.utils.SDKUtils
import java.lang.Exception

class WiFiTutorialPairFragment : BaseFragment() {

    private var progressDialog: ProgressDialog? = null
    private var goToSettings = false

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        val root = inflater.inflate(R.layout.fragment_wifi_tutorial_pair, container, false)
        var product = arguments?.getString(AppConst.KEY_SELECT_PRODUCT)?: Model.DPB20
        if (product == Model.DPB52) {
            root.findViewById<ImageView>(R.id.iv_product).setImageDrawable(ResourcesCompat.getDrawable(resources, R.drawable.img_wifi_connect_dpb52, null))
        }
        root.findViewById<TextView>(R.id.bottom_btn).setOnClickListener {
            startPair()
        }
        title = context?.resources?.getString(R.string.connecting_your_camera)?: AppConst.EMPTY
        progressDialog = ProgressDialog(context, R.style.AppAlertDialog)
        progressDialog?.setMessage(context?.getString(R.string.connecting_device))
        if (NetworkUtils.hasVPN()) {
            popDisableVPNDialog()
        }

        return root
    }

    override fun onResume() {
        super.onResume()
        if (isDPBWifi() && goToSettings) {
            gotoHome()
        }
    }

    override fun onCreateOptionsMenu(menu: Menu, inflater: MenuInflater) {
        menu.clear()
        inflater.inflate(R.menu.menu_help, menu)
        menu.findItem(R.id.action_help).icon?.setColorFilter(Color.WHITE, PorterDuff.Mode.SRC_IN)
        super.onCreateOptionsMenu(menu, inflater)
    }

    override fun onBackPressed() {
        var product = arguments?.getString(AppConst.KEY_SELECT_PRODUCT)
        var bundle = Bundle()
        bundle.putString(AppConst.KEY_SELECT_PRODUCT, product)
        findNavController().navigate(R.id.nav_tutorial_wifi_on, bundle)
    }

    private fun startPair() {
        if (SDKUtils.isOverQ() && context != null && !AppPref.isAlwaysDirectToWiFiSettings(context)) {
            if(!isGPSEnabled()) {
                showAskGpsEnableDialog()
            }
            if (!isFineLocationPermissionGranted(requireActivity())) {
                grantPermissionManually()
            } else {
                findNavController().navigate(R.id.nav_wifi_list)
            }
        } else {
            goToSettings = true
            gotoSystemWifi()
        }
        Firebase.addInfo(Firebase.KEY_FIRST_CONNECT, "1")
    }

    private fun isFineLocationPermissionGranted(activity: Activity): Boolean {
        return if (SDKUtils.isOverM()) {
            ActivityCompat.checkSelfPermission(
                activity,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        } else true
    }

    private fun isGPSEnabled(): Boolean {
        val locationManager = context?.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        return locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)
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

    private fun grantPermissionManually() {
        if (activity != null) {
            val dialog = AlertDialog.Builder(requireActivity())
            dialog?.setTitle(R.string.for_search_around_device_request_location_permission)
            dialog?.setPositiveButton(requireActivity().getString(R.string.ok)) { _, _ ->
                try {
                    val intent = Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", requireActivity().packageName, null)
                    )
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    startActivity(intent)
                } catch (e: Exception) {}
            }
            dialog?.setCancelable(true)
            dialog?.show()
        }
    }

    private fun isDPBWifi(): Boolean {
        val manager = context?.getSystemService(AppCompatActivity.WIFI_SERVICE) as WifiManager
        val wifiInfo = manager.connectionInfo
        val ip = wifiInfo.ipAddress
        return NetworkUtils.isDPBWifi(ip)
    }

    private fun popDisableVPNDialog() {
        val dialog = context?.let { AlertDialog.Builder(it, R.style.AppAlertDialog) }
        dialog?.setTitle(this.getString(R.string.vpn_warning))
        dialog?.setPositiveButton(this.getString(R.string.confirm)) { _, _ ->}
        dialog?.show()
    }
}