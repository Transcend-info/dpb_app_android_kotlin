package com.transcend.bcr.setup

import android.os.Bundle
import android.view.*
import android.widget.ImageView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.fragment.app.activityViewModels
import androidx.navigation.fragment.findNavController
import com.transcend.bcr.R
import com.transcend.bcr.home.BaseFragment
import com.transcend.bcr.home.MainActivity
import com.transcend.bcr.home.MainViewModel

class BLETutorialResetFragment : BaseFragment() {
    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        val root = inflater.inflate(R.layout.fragment_ble_tutorial_reset, container, false)
        root.findViewById<View>(R.id.open_bluetooth_settings_menu_btn).setOnClickListener {
            gotoBluetoothSettings()
        }
        root.findViewById<ImageView>(R.id.exit_btn).setOnClickListener {
            gotoProductList()
        }
        return root
    }
    private val mainViewModel: MainViewModel by activityViewModels()

    override fun onResume() {
        super.onResume()
        activity?.let {
            mainViewModel.updateStatusBarColor(R.color.lightBlue)
            (it as AppCompatActivity).supportActionBar?.hide()
        }
        try {
            (activity as AppCompatActivity)?.supportActionBar?.hide()
        } catch (e: NullPointerException) { }
    }

    override fun onPause() {
        super.onPause()
        activity?.apply {
            mainViewModel.updateStatusBarColor(R.color.colorAccent)
        }
        try {
            (activity as AppCompatActivity)?.supportActionBar?.show()
        } catch (e: NullPointerException) { }
    }

    private fun gotoBluetoothSettings() {
        (activity as? MainActivity)?.gotoSystemBleSetting()
    }

    override fun onBackPressed() {
        super.onBackPressed()
        findNavController().navigate(R.id.nav_product_list)
    }
}