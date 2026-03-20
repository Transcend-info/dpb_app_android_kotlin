package com.transcend.bcr.liveview

import android.app.ProgressDialog
import android.content.pm.ActivityInfo
import android.os.Bundle
import android.os.Looper
import android.view.*
import android.webkit.WebView
import android.widget.ImageView
import android.widget.LinearLayout
import androidx.navigation.fragment.findNavController
import com.transcend.bcr.R
import com.transcend.bcr.constant.*
import com.transcend.bcr.home.DPBInfo
import com.transcend.bcr.preference.AppPref

class LandLiveViewFragment : LiveViewFragment() {

    private var webView: WebView? = null
//    private var loadingDialog : ProgressDialog? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        isRotatable = false
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        var root = inflater.inflate(R.layout.fragment_landliveview, container, false)
        if (DPBInfo.config.streamProtocol == AppConst.HTTP) {
            val container = root.findViewById<LinearLayout>(R.id.container_webView)
            if (DPBInfo.hasBluetooth) {
                addWebView(container)
            } else {
                webView = root.findViewById(R.id.webView)
                webView?.visibility = View.VISIBLE
                webView?.setInitialScale(getScale())
            }
            initWebViewSetting()
        } else {
            vlcLayout = root.findViewById(R.id.view_vlc_layout)
            vlcLayout?.visibility = View.VISIBLE
            webView?.visibility = View.GONE
        }

        setupBtn(root)
        statusIcon = root.findViewById(R.id.record_status_icon)
        statusMemory = root.findViewById(R.id.memory_icon)
        statusBattery = root.findViewById(R.id.battery_icon)
        recordStatus = root.findViewById(R.id.record_status)
        progressBar = root.findViewById(R.id.buffering)

        setHasOptionsMenu(true)
//        context?.apply {
//            loadingDialog = ProgressDialog(context, R.style.AppAlertDialog)
//            loadingDialog?.setMessage(context?.getString(R.string.msg_please_wait))
//            loadingDialog?.setCancelable(false)
//        }
        activity?.window?.setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN, WindowManager.LayoutParams.FLAG_FULLSCREEN)

        return root
    }

    override fun onResume() {
        super.onResume()
        if (activity?.requestedOrientation != ActivityInfo.SCREEN_ORIENTATION_LOCKED) {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LOCKED
        } else if (DPBInfo.config.streamProtocol == AppConst.RTSP) {
            progressBar!!.visibility = View.VISIBLE

            android.os.Handler(Looper.getMainLooper()).postDelayed(kotlinx.coroutines.Runnable {
                if (activity?.isFinishing == false && isAdded) {
                    if (!isStartRTSP) {
                        reload()
                        android.os.Handler(Looper.getMainLooper()).postDelayed(kotlinx.coroutines.Runnable {
                            progressBar!!.visibility = View.INVISIBLE
                        }, 4000)
                    } else {
                        android.os.Handler(Looper.getMainLooper()).postDelayed(kotlinx.coroutines.Runnable {
                            progressBar!!.visibility = View.INVISIBLE
                        }, 2000)
                    }
                }
            }, 2000)
        }
    }

    override fun setupBtn(root: View) {
        super.setupBtn(root)
        root.findViewById<ImageView>(R.id.btn_unlock_rotation).setOnClickListener {
            context?.let { AppPref.setLiveviewAlwaysLandscape(it, false) }
            resize()
        }
        root.findViewById<ImageView>(R.id.btn_back).setOnClickListener {
            if (DPBInfo.hasBluetooth) {
                findNavController().navigate(R.id.action_global_to_home)
            } else {
                findNavController().navigate(R.id.nav_home_wifi)
            }
        }
    }

    override fun resize() {
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        findNavController().navigate(R.id.nav_liveview)
    }
}
