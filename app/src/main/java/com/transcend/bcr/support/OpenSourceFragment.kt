package com.transcend.bcr.support

import android.os.Bundle
import android.view.LayoutInflater
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import androidx.navigation.fragment.findNavController
import com.transcend.bcr.R
import com.transcend.bcr.home.MainActivity

class OpenSourceFragment : BaseWebViewFragment() {
    private val url = "file:///android_asset/Statement.html"
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        (activity as MainActivity).toolbarTitle?.text = context?.resources?.getString(R.string.oss)
        setHasOptionsMenu(true)
        return super.onCreateView(inflater, container, savedInstanceState)
    }

    override fun getBaseUrl(): String {
        return url
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        findNavController().navigate(R.id.nav_about)
        return super.onOptionsItemSelected(item)
    }
}