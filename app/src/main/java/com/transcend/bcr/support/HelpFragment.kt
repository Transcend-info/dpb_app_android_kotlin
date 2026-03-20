package com.transcend.bcr.support

import android.content.pm.ActivityInfo
import android.net.ConnectivityManager
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.OnBackPressedCallback
import androidx.navigation.fragment.findNavController
import com.transcend.bcr.R
import com.transcend.bcr.command.Firebase
import com.transcend.bcr.constant.AppConst
import com.transcend.bcr.home.MainActivity
import com.transcend.bcr.utils.NetworkUtils
import com.transcend.bcr.utils.Utils

class HelpFragment : BaseWebViewFragment() {
    private val HELP_MENU_UPPER_WEBSITE_LINK = "https://help.transcendcloud.com/DriveProBody"
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        context?.let { Firebase.logScreenView(it, "Help") }
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
    }
    var url = ""
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        (activity as MainActivity).toolbarTitle?.text = context?.resources?.getString(R.string.help)
        url = arguments?.getString("url", "https://help.transcendcloud.com/DriveProBody/index.html?os=Android")?: "https://help.transcendcloud.com/DriveProBody/index.html?os=Android"

        return super.onCreateView(inflater, container, savedInstanceState)
    }

    override fun handleBackEvent() {
        activity?.onBackPressedDispatcher?.addCallback(viewLifecycleOwner, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                findNavController().navigate(R.id.nav_history)
            }
        })
    }

    override fun getBaseUrl(): String {
        return if (NetworkUtils.isOuterNetworkConnected(requireContext())){
            url
        }else{
            "file:///android_asset/sites/offline.html"
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        context?.let { NetworkUtils.bindToNetwork(it, ConnectivityManager.TYPE_WIFI) }
    }
}