package com.transcend.bcr.setup

import android.Manifest
import android.graphics.Color
import android.graphics.PorterDuff
import android.os.Bundle
import android.view.*
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.core.app.ActivityCompat
import androidx.core.content.res.ResourcesCompat
import androidx.navigation.fragment.findNavController
import com.transcend.bcr.R
import com.transcend.bcr.constant.AppConst
import com.transcend.bcr.constant.Model
import com.transcend.bcr.home.BaseFragment
import com.transcend.bcr.utils.PermissionUtils
import java.lang.Exception

class WiFiTutorialOnFragment : BaseFragment() {

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        val root = inflater.inflate(R.layout.fragment_wifi_tutorial_on, container, false)
        var product = arguments?.getString(AppConst.KEY_SELECT_PRODUCT)
        if (checkLocationPermission() == false) {
            requestLocationPermission()
        }
        if (product == Model.DPB52) {
            root.findViewById<ImageView>(R.id.iv_product).setImageDrawable(ResourcesCompat.getDrawable(resources, R.drawable.img_wifi_power_on_dpb52, null))}
            root.findViewById<TextView>(R.id.bottom_btn).setOnClickListener {
            var bundle = Bundle()
            bundle.putString(AppConst.KEY_SELECT_PRODUCT, product)
            findNavController().navigate(R.id.nav_tutorial_wifi_pair, bundle)
        }
        title = context?.resources?.getString(R.string.connecting_your_camera)?: AppConst.EMPTY
        return root
    }

    override fun onCreateOptionsMenu(menu: Menu, inflater: MenuInflater) {
        menu.clear()
        inflater.inflate(R.menu.menu_help, menu)
        menu.findItem(R.id.action_help).icon?.setColorFilter(Color.WHITE, PorterDuff.Mode.SRC_IN)
        super.onCreateOptionsMenu(menu, inflater)
    }

    private val REQUEST_LOCATION_PERMISSION = 1

    private fun requestLocationPermission() {
        if (activity != null && ActivityCompat.shouldShowRequestPermissionRationale(activity!!, Manifest.permission.ACCESS_FINE_LOCATION)) {
            AlertDialog.Builder(activity!!)
                .setMessage(getString(R.string.for_search_around_device_request_location_permission))
                .setPositiveButton(R.string.confirm) { _, _ ->
                    requestPermissions(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION), REQUEST_LOCATION_PERMISSION)
                }
                .setNegativeButton(android.R.string.cancel, null)
                .show()
        }
        else {
            try {
                requestPermissions(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION), REQUEST_LOCATION_PERMISSION)
            } catch (e: Exception) {}
        }
    }

    private fun checkLocationPermission(): Boolean? {
        return activity?.let { PermissionUtils.isFineLocationPermissionGranted(it) }
    }
}