package com.transcend.bcr.setup

import android.os.Bundle
import android.text.Html
import android.text.SpannableStringBuilder
import android.text.method.LinkMovementMethod
import android.text.style.ClickableSpan
import android.text.style.URLSpan
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.navigation.fragment.findNavController
import com.transcend.bcr.R
import com.transcend.bcr.home.MainActivity
import com.transcend.bcr.home.MainViewModel
import com.transcend.bcr.preference.AppPref

class WelcomeFragment : Fragment() {
    private val mainViewModel: MainViewModel by activityViewModels()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        val root = inflater.inflate(R.layout.fragment_welcome, container, false)
        val content = root.findViewById<TextView>(R.id.content)
        context?.apply {
            setHyperLink(
                content,
                requireContext().resources?.getString(R.string.framework_welcome_content)?: ""
            )
        }
        root.findViewById<View>(R.id.button_confirm).setOnClickListener {
            context?.apply { AppPref.setEULAAccepted(this, true) }
            gotoModelMenu()
        }

        return root
    }

    override fun onResume() {
        super.onResume()
        activity?.apply {
            mainViewModel.updateStatusBarColor(R.color.color_dark)
        }
        try {
            (activity as AppCompatActivity)?.supportActionBar?.hide()
            (activity as? MainActivity)?.lockDrawer()
        } catch (e: NullPointerException) { }
    }

    override fun onPause() {
        super.onPause()
        try {
            activity?.apply {
                mainViewModel.updateStatusBarColor(R.color.color_dark)
            }

            (activity as AppCompatActivity)?.supportActionBar?.show()
            (activity as? MainActivity)?.unlockDrawer()
        } catch (e: NullPointerException) {}
    }

    private fun setHyperLink(text: TextView, html: String) {
        val sequence = Html.fromHtml(html)
        val strBuilder = SpannableStringBuilder(sequence)
        val urls = strBuilder.getSpans(0, sequence.length, URLSpan::class.java)
        for (span in urls) {
            makeLinkClickable(strBuilder, span)
        }
        text.text = strBuilder
        text.movementMethod = LinkMovementMethod.getInstance()
    }

    private fun makeLinkClickable(strBuilder: SpannableStringBuilder, span: URLSpan) {
        val start = strBuilder.getSpanStart(span)
        val end = strBuilder.getSpanEnd(span)
        val flags = strBuilder.getSpanFlags(span)
        val clickable = object : ClickableSpan() {
            override fun onClick(view: View) {
                gotoEULA()
            }
        }
        strBuilder.setSpan(clickable, start, end, flags)
        strBuilder.removeSpan(span)
    }

    private fun gotoModelMenu() {
        findNavController().navigate(R.id.nav_product_list)
    }

    private fun gotoEULA() {
        findNavController().navigate(R.id.nav_eula)
    }
}