package com.transcend.bcr.liveview

import android.annotation.TargetApi
import android.app.Activity
import android.app.ProgressDialog
import android.content.res.Configuration
import android.net.http.SslError
import android.os.Build
import android.os.Bundle
import android.view.Menu
import android.view.MenuInflater
import android.view.MenuItem
import android.view.View
import android.webkit.*
import androidx.annotation.RequiresApi
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.ViewModelProvider
import com.transcend.bcr.home.BaseFragment
import com.transcend.bcr.home.TAG.PAGE
import com.transcend.bcr.utils.SDKUtils
import kotlin.math.abs
import androidx.lifecycle.Observer
import androidx.navigation.fragment.findNavController
import com.transcend.bcr.R
import com.transcend.bcr.command.Firebase
import com.transcend.bcr.constant.AppConst
import com.transcend.bcr.constant.Time
import com.transcend.bcr.home.DPBInfo
import com.transcend.bcr.home.MainActivity
import com.transcend.bcr.home.TAG.STATUS

open class BaseLiveViewFragment : BaseFragment() {
    var liveViewViewModel: LiveViewViewModel? = null
    var progressDialog: ProgressDialog? = null
    var reloadCount = 0
    var lastReloadTime = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        liveViewViewModel = ViewModelProvider(this).get(LiveViewViewModel::class.java)
        liveViewViewModel?.addLog(PAGE,"LiveView")
        logScreenView("LiveView")
        if (!SDKUtils.isBelowO()) {
            checkWebView()
        }
        //savedInstanceState?.remove(AppConst.KEY_BUNDLE_SAVE_STATE)
    }

    override fun onResume() {
        super.onResume()
        progressDialog = ProgressDialog(context, R.style.AppAlertDialog)
        progressDialog?.setMessage(context?.getString(R.string.msg_please_wait))
        progressDialog?.setCancelable(false)
        getViewModel()?.isLoading?.observe(viewLifecycleOwner, Observer {
            if (it) {
                progressDialog?.show()
            } else {
                progressDialog?.dismiss()
            }
        })

        context?.resources?.getString(R.string.live_streaming)?.let { updateTitle(it) }

        val orientation = resources.configuration.orientation
        if (orientation == Configuration.ORIENTATION_LANDSCAPE) {
            (activity as AppCompatActivity)?.supportActionBar?.hide()
            activity?.apply { hideSystemBar(this) }
        } else {
            (activity as AppCompatActivity)?.supportActionBar?.show()
        }
    }

    override fun onCreateOptionsMenu(menu: Menu, inflater: MenuInflater) {
        menu.clear()
        inflater.inflate(R.menu.menu_liveview, menu)
        super.onCreateOptionsMenu(menu, inflater)
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        when (item.itemId) {
            R.id.btn_reload -> reload()
        }
        return super.onOptionsItemSelected(item)
    }

    open fun setupBtn(root: View) {}

    open fun reload() {}

    open fun onWebViewError() {
        reload()
    }

    private fun hideSystemBar(activity: Activity) {
        val decorView = activity.window.decorView
        val uiOptions = (View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                or View.SYSTEM_UI_FLAG_FULLSCREEN // hide status bar
                or View.SYSTEM_UI_FLAG_IMMERSIVE)
        decorView.systemUiVisibility = uiOptions
    }

    inner class DPBWebViewClient : WebViewClient() {
        override fun onReceivedError(
            view: WebView,
            errorCode: Int,
            description: String,
            failingUrl: String
        ) {
            onWebViewReceivedError(errorCode, description)
        }

        override fun onReceivedHttpError(view: WebView,
                                         errorCode: WebResourceRequest,
                                         description: WebResourceResponse){
            context?.apply {
                Firebase.analyzeLiveViewError(this, "received_http_err", description.statusCode.toString() + " / " +description.reasonPhrase)
            }
            getViewModel()?.addLog(STATUS,"onWebViewReceivedError: ${errorCode.requestHeaders} ${description.responseHeaders}")
            if (reloadCount++ < AppConst.MAX_AUTO_RELOAD_LIVEVIEW_TIME) onWebViewError()
        }

        @TargetApi(Build.VERSION_CODES.M)
        override fun onReceivedError(
            view: WebView,
            request: WebResourceRequest,
            error: WebResourceError
        ) {
            onWebViewReceivedError(error.errorCode, error.description.toString())
        }

        override fun onReceivedSslError(
            view: WebView?,
            handler: SslErrorHandler?,
            error: SslError?
        ) {
            super.onReceivedSslError(view, handler, error)
            getViewModel()?.addLog(STATUS,"onReceivedSslError")
            handler?.proceed()
        }
    }

    private fun onWebViewReceivedError(errCode: Int, errDescription: String) {
        getViewModel()?.addLog(STATUS,"onWebViewReceivedError: $errCode $errDescription")
        if (reloadCount++ < AppConst.MAX_AUTO_RELOAD_LIVEVIEW_TIME) onWebViewError()
        val bundle = Bundle()
        bundle.putString("Code_" + abs(errCode), errDescription)
        context?.apply {
            Firebase.analyzeLiveViewError(this, "received_err", "$errCode / $errDescription")
        }
    }

    fun getViewModel(): LiveViewViewModel? {
        return liveViewViewModel
    }

    private fun updateTitle(title: String) {
        (activity as MainActivity).toolbarTitle?.text = title
    }

    private fun isViaWebView() : Boolean {
        return !isSpecialPhoneModel()
    }

    /** Some phones can not streaming by using webview*/
    private fun isSpecialPhoneModel() : Boolean {
        return "samsung".equals(Build.MANUFACTURER, ignoreCase = true) && "SM-A920F".equals(Build.MODEL, ignoreCase = true)
    }

    @RequiresApi(Build.VERSION_CODES.O)
    open fun checkWebView(): Boolean {
        val info = WebView.getCurrentWebViewPackage()
        if (info != null) {
            getViewModel()?.addLog(STATUS, "WebView version "+info.versionName)
            Firebase.logInfo("WebView", info.versionName!!)
            return true
        }
        return false
    }

    override fun onBackPressed() {
        super.onBackPressed()
        if (DPBInfo.model != AppConst.EMPTY && DPBInfo.hasBluetooth) {
            gotoDeviceHistory()
        } else if(DPBInfo.isTypeC){
            gotoDeviceHistory()
        } else {
            gotoDeviceHistory()
        }
    }
    override fun onModeChange(status: String) {
        super.onModeChange(status)
        getViewModel()?.onModeChange()
    }
    override fun onSnapShot() {
        super.onSnapShot()
        getViewModel()?.onSnapShot()
    }

    fun isReadyToReload(): Boolean {
        val now = System.currentTimeMillis()
        return (now - lastReloadTime) > Time.INTERVAL_MIN_RELOAD_LIVEVIEW
    }
}