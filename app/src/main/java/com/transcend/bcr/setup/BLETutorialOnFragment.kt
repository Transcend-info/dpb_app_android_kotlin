package com.transcend.bcr.setup

import android.Manifest
import android.graphics.Color
import android.graphics.PorterDuff
import android.os.Bundle
import android.view.*
import android.widget.ImageView
import android.widget.TextView
import androidx.core.content.res.ResourcesCompat
import androidx.navigation.fragment.findNavController
import com.transcend.bcr.R
import com.transcend.bcr.constant.AppConst
import com.transcend.bcr.constant.Model
import com.transcend.bcr.home.BaseFragment
import com.transcend.bcr.home.MainActivity
import com.transcend.bcr.utils.PermissionUtils
import com.transcend.bcr.utils.SDKUtils
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

class BLETutorialOnFragment : BaseFragment() {

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        val root = inflater.inflate(R.layout.fragment_ble_tutorial_on, container, false)
        var product = arguments?.getString(AppConst.KEY_SELECT_PRODUCT)
        if (product == Model.DPB60 || product == Model.DPB70) {
            root.findViewById<ImageView>(R.id.iv_product).setImageDrawable(ResourcesCompat.getDrawable(resources, R.drawable.img_bluetooth_power_on_dpb60, null))
        }
        if(product == Model.DPB40){
            root.findViewById<ImageView>(R.id.iv_product).setImageDrawable(ResourcesCompat.getDrawable(resources, R.drawable.img_bluetooth_power_on_dpb40, null))

        }
        root.findViewById<TextView>(R.id.bottom_btn).setOnClickListener {
            if (checkPermission()) {
//                setupBluetooth()
                var bundle = Bundle()
                bundle.putString(AppConst.KEY_SELECT_PRODUCT, product)
                findNavController().navigate(R.id.nav_tutorial_ble_pair, bundle)
            }
        }
        title = context?.resources?.getString(R.string.pairing_your_camera)?: AppConst.EMPTY
        checkPermission()
        return root
    }


    override fun onCreateOptionsMenu(menu: Menu, inflater: MenuInflater) {
        menu.clear()
        inflater.inflate(R.menu.menu_help, menu)
        menu.findItem(R.id.action_help).icon?.setColorFilter(Color.WHITE, PorterDuff.Mode.SRC_IN)
        super.onCreateOptionsMenu(menu, inflater)
    }

    private fun checkPermission(): Boolean {
        activity?.apply {
            if (!PermissionUtils.isFineLocationPermissionGranted(requireActivity())) {
                (activity as MainActivity).requestLocationPermission.launch(Manifest.permission.ACCESS_FINE_LOCATION)
            } else if (SDKUtils.isOverS() && !PermissionUtils.isBLEPermissionGranted(requireActivity())) {
                (activity as MainActivity).requestBluetoothPermission.launch(
                    arrayOf(
                        Manifest.permission.BLUETOOTH_SCAN,
                        Manifest.permission.BLUETOOTH_CONNECT,
                        Manifest.permission.BLUETOOTH_ADVERTISE
                    )
                )
            } else {
                return true
            }
        }
        return false
    }
}