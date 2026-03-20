package com.transcend.bcr.support

import android.graphics.Bitmap
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.ProgressBar
import androidx.activity.OnBackPressedCallback
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import java.util.ArrayDeque
import com.transcend.bcr.R

open class BaseWebViewFragment : Fragment() {

    private var progress: ProgressBar? = null
    private var history = ArrayDeque<String>()
    private var webView: WebView? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        val root = inflater.inflate(R.layout.fragment_webview, container, false)
        webView = root.findViewById(R.id.webView)
        webView?.webViewClient = MyWebViewClient()
        webView?.clearCache(true)
        webView?.clearHistory()
        webView?.settings?.javaScriptEnabled = true
        webView?.loadUrl(getBaseUrl())
        progress =  root.findViewById(R.id.progress)
        return root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        handleBackEvent()
    }

    open fun handleBackEvent() {
        activity?.onBackPressedDispatcher?.addCallback(viewLifecycleOwner, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                findNavController().navigate(R.id.nav_about)
            }
        })
    }

    inner class MyWebViewClient: WebViewClient() {
        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
            super.onPageStarted(view, url, favicon)
            progress?.visibility = View.VISIBLE
        }

        override fun onPageFinished(view: WebView?, url: String?) {
            super.onPageFinished(view, url)
            history.add(url)
            progress?.visibility = View.GONE
        }
    }

    open fun getBaseUrl(): String {
        return ""
    }
}