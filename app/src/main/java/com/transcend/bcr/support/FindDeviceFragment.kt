package com.transcend.bcr.support

import android.app.Activity
import android.content.pm.ActivityInfo
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.MapView
import com.google.android.gms.maps.OnMapReadyCallback
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.MarkerOptions
import com.transcend.bcr.CommandManager
import com.transcend.bcr.DeviceInfo
import com.transcend.bcr.R
import com.transcend.bcr.command.Command
import com.transcend.bcr.constant.AppConst
import com.transcend.bcr.constant.Model
import com.transcend.bcr.constant.Parameter
import com.transcend.bcr.constant.State
import com.transcend.bcr.home.DPBInfo
import com.transcend.bcr.home.MainActivity
import com.transcend.bcr.home.MainViewModel
import com.transcend.bcr.preference.AppPref
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.text.SimpleDateFormat


class FindDeviceFragment : Fragment(), OnMapReadyCallback {
    var mapView: MapView? = null
    var deviceName = ""
    var model = ""
    var lat = 0.0
    var lon = 0.0
    private val mainViewModel: MainViewModel by activityViewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        deviceName = arguments?.getString("DEVICE_NAME")?: ""
        model = arguments?.getString("DEVICE_MODEL")?: ""
        context?.apply {
            AppPref.getLastLocation(this, deviceName)?.apply {
                lat = this.split(",")[0].toDouble()
                lon = this.split(",")[1].toDouble()
            }
        }
        (activity as MainActivity).toolbarTitle?.text = AppConst.EMPTY
        setHasOptionsMenu(true)
    }
    private var findDeviceJob: Job? = null
    private var isFinding = false
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        var root = inflater.inflate(R.layout.fragment_find_device, container, false)
        mapView = root.findViewById(R.id.map)
        var modelView = root.findViewById<ImageView>(R.id.iv_model)
        if (model.contains(Model.DPB20)) {
            modelView.setImageDrawable(ContextCompat.getDrawable(modelView.context, R.drawable.img_dpb_homepage_dpb20))
        } else if (model.contains(Model.DPB52)) {
            modelView.setImageDrawable(ContextCompat.getDrawable(modelView.context, R.drawable.img_dpb_homepage_dpb52))
        } else if (model.contains(Model.DPB60.replace("A", "")) || deviceName.contains(Model.DPB60.replace("A", ""))) {
            modelView.setImageDrawable(ContextCompat.getDrawable(modelView.context, R.drawable.img_dpb_homepage_dpb60))
        } else if (model.contains(Model.DPB70) || deviceName.contains(Model.DPB70)) {
            modelView.setImageDrawable(ContextCompat.getDrawable(modelView.context, R.drawable.img_homepage_dpb70))
        }else if (model.contains(Model.DPB10C)) {
            modelView.setImageDrawable(ContextCompat.getDrawable(modelView.context, R.drawable.img_homepage_dpb10c))
        } else if (model.contains(Model.DPB40)) {
            modelView.setImageDrawable(ContextCompat.getDrawable(modelView.context, R.drawable.img_homepage_dpb40))
        }  else {
            modelView.setImageDrawable(ContextCompat.getDrawable(modelView.context, R.drawable.img_dpb_homepage_dpb30))
        }
        root.findViewById<TextView>(R.id.tv_device_name).text = deviceName
        val time = getTimeString(AppPref.getLastConnectTime(context, deviceName))
        val date = getDateString(AppPref.getLastConnectTime(context, deviceName))
        root.findViewById<TextView>(R.id.tv_history).text = getString(R.string.location_history_datetime)+"\n$time $date"

        root.findViewById<ImageView>(R.id.iv_back).setOnClickListener {
            backDeviceList()
        }
        root.findViewById<Button>(R.id.btn_find).setOnClickListener { button ->
            if (!isFinding) {
                // 啟動循環任務
                isFinding = true
                button as Button
                button.text = "Stop"

                findDeviceJob = lifecycleScope.launch {
                    while (isActive) {
                        CommandManager.execute2(Command.FA99, "0003161") { _, status ->
                            if (status == State.SUCCESS) {
                                // 可在此處加一些成功提示或處理
                            }
                        }
//                        CommandManager.execute(Command.FIND_DEVICE, Parameter.TAKE_PHOTO) { _, status ->
//                            if (status == State.SUCCESS) {
//                                // 可在此處加一些成功提示或處理
//                            }
//                        }
                        delay(3000) // 每 3 秒執行一次
                    }
                }

            } else {
                // 停止循環任務
                isFinding = false
                button as Button
                button.text = "Find device"
                findDeviceJob?.cancel()
            }
        }

        return root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        mapView?.onCreate(savedInstanceState)
        mapView?.getMapAsync(this)
        mapView?.onResume()
        activity?.onBackPressedDispatcher?.addCallback(viewLifecycleOwner, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                backDeviceList()
            }
        })
    }

    override fun onResume() {
        super.onResume()
        setUpSystemUI()
    }

    override fun onPause() {
        super.onPause()
        resetSystemUI()
    }

    private fun setUpSystemBar() {
        activity?.apply {
            (activity as AppCompatActivity)?.supportActionBar?.hide()
        }
    }

    private fun setUpSystemUI() {
        activity?.window?.navigationBarColor = ContextCompat.getColor(requireActivity(), R.color.transparent)
        setUpSystemBar()
    }

    private fun resetSystemUI() {
        activity?.let {
            (it as AppCompatActivity).supportActionBar?.show()
            mainViewModel.updateStatusBarColor(R.color.colorAccent)
            showSystemBar(it)

        }
        activity?.window?.navigationBarColor = ContextCompat.getColor(requireActivity(), R.color.black)
    }

    private fun showSystemBar(activity: Activity) {
        val decorView = activity.window.decorView
        val uiOptions = (View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN)
        decorView.systemUiVisibility = uiOptions
    }

    override fun onMapReady(googleMap: GoogleMap) {
        val location = LatLng(lat, lon)
        googleMap?.moveCamera(CameraUpdateFactory.newLatLngZoom(location, 16f))
        googleMap.addMarker(
            MarkerOptions()
                .position(location)
                .title(deviceName)
        )
    }

    private fun getDateString(time: Long): String {
        val dateFormat = SimpleDateFormat("MMM dd, YYYY")
        return dateFormat.format(time)
    }

    private fun getTimeString(time: Long): String {
        val dateFormat = SimpleDateFormat("hh:mm a")
        return dateFormat.format(time)
    }

    private fun backDeviceList() {
        var bundle = Bundle()
        bundle.putBoolean("FROM_MAP", true)
        findNavController().navigate(R.id.nav_dpb_list, bundle)
    }
}