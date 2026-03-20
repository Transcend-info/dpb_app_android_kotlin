package com.transcend.bcr.support

import android.content.pm.ActivityInfo
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.transcend.bcr.BuildConfig
import com.transcend.bcr.R
import com.transcend.bcr.constant.AppConst
import com.transcend.bcr.home.MainActivity
import java.util.Calendar

class AboutFragment : Fragment() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        val root = inflater.inflate(R.layout.fragment_about, container, false)
        root.findViewById<TextView>(R.id.version).text = BuildConfig.VERSION_NAME
        val year = Calendar.getInstance().get(Calendar.YEAR)
        val copyRightText =requireContext().resources.getString(R.string.copyright_upper_line, year.toString())
        root.findViewById<TextView>(R.id.upperText).text = copyRightText
        root.findViewById<TextView>(R.id.tv_eula).setOnClickListener {
            gotoEULA()
        }
        root.findViewById<TextView>(R.id.tv_open_source).setOnClickListener {
            gotoOpenSource()
        }
        (activity as MainActivity).toolbarTitle?.text = context?.resources?.getString(R.string.about)
        return root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        activity?.onBackPressedDispatcher?.addCallback(viewLifecycleOwner, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                findNavController().navigate(R.id.nav_history)
            }
        })
    }

    private fun gotoOpenSource() {
        findNavController().navigate(R.id.nav_open_source)
    }

    private fun gotoEULA() {
        findNavController().navigate(R.id.nav_eula)
    }
}