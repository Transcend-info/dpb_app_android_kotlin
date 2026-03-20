package com.transcend.bcr.support

import android.os.Bundle
import android.view.LayoutInflater
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import androidx.activity.OnBackPressedCallback
import androidx.navigation.fragment.findNavController
import com.transcend.bcr.R
import com.transcend.bcr.home.MainActivity
import com.transcend.bcr.preference.AppPref

class EULAFragment : BaseWebViewFragment() {
    private val EULA = "file:///android_asset/EULA.html"
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        (activity as MainActivity).toolbarTitle?.text = context?.resources?.getString(R.string.settings_entry_terms_of_use)
        setHasOptionsMenu(true)
        return super.onCreateView(inflater, container, savedInstanceState)
    }

    override fun getBaseUrl(): String {
        return EULA
    }
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        activity?.onBackPressedDispatcher?.addCallback(viewLifecycleOwner, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (AppPref.getEULAAccepted(requireContext())) {
                    findNavController().navigate(R.id.nav_about)
                } else {
                    findNavController().navigate(R.id.nav_welcome)
                }

            }
        })
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        context?.apply {
            if (AppPref.getEULAAccepted(this)) {
                findNavController().navigate(R.id.nav_about)
            } else {
                findNavController().navigate(R.id.nav_welcome)
            }
        }
        return super.onOptionsItemSelected(item)
    }
}