package com.transcend.bcr.setup

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.navigation.fragment.findNavController
import com.transcend.bcr.R
import com.transcend.bcr.constant.AppConst
import com.transcend.bcr.constant.Model
import com.transcend.bcr.home.DPBInfo
import com.transcend.bcr.home.MainActivity

class ProductListFragment : Fragment() {

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        val view = inflater.inflate(R.layout.fragment_product_list, container, false)
        view.findViewById<View>(R.id.view_dpb20).setOnClickListener { gotoWifiTutorial(Model.DPB20) }
        view.findViewById<View>(R.id.view_dpb52).setOnClickListener { gotoWifiTutorial(Model.DPB52) }
        view.findViewById<View>(R.id.view_dpb30).setOnClickListener { gotoBLETutorial(Model.DPB30) }
        view.findViewById<View>(R.id.view_dpb60).setOnClickListener { gotoBLETutorial(Model.DPB60) }
        view.findViewById<View>(R.id.view_dpb70).setOnClickListener { gotoBLETutorial(Model.DPB70) }
        view.findViewById<View>(R.id.view_dpb10).setOnClickListener { gotoTypeCTutorial(Model.DPB10C) }
        view.findViewById<View>(R.id.view_dpb40).setOnClickListener { gotoBLETutorial(Model.DPB40) }
        if (!isLocationPermissionGranted()||!isBluetoothPermissionGranted()) {
            gotoPermissionBottomSheet()
        }
        return view
    }

    override fun onResume() {
        super.onResume()
        (activity as MainActivity).toolbarTitle?.text = context?.resources?.getString(R.string.select_your_camera)
    }
    @Suppress("DEPRECATION")
    private fun gotoPermissionBottomSheet() {
        var bundle = Bundle()
        val fragment = PermissionBottomSheetFragment()
        fragment.arguments = bundle
        fragmentManager?.let { fm -> fragment.show(fm, "") }//NOSONAR
    }

    private fun isLocationPermissionGranted(): Boolean {
        val context = context ?: return false
        return ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun isBluetoothPermissionGranted(): Boolean {
        val context = context ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                context, Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    private fun setProductInfo(product: String) {
        DPBInfo.productName = product
    }

    private fun gotoWifiTutorial(product: String) {
        setProductInfo(product)
        var bundle = Bundle()
        bundle.putString(AppConst.KEY_SELECT_PRODUCT, product)
        findNavController().navigate(R.id.nav_tutorial_wifi_on, bundle)
    }

    private fun gotoBLETutorial(product: String) {
        setProductInfo(product)
        var bundle = Bundle()
        bundle.putString(AppConst.KEY_SELECT_PRODUCT, product)
        findNavController().navigate(R.id.nav_tutorial_ble_on, bundle)
    }

    private fun gotoTypeCTutorial(product: String) {
        setProductInfo(product)
        var bundle = Bundle()
        bundle.putString(AppConst.KEY_SELECT_PRODUCT, product)
        findNavController().navigate(R.id.nav_tutorial_type_c, bundle)
    }



}