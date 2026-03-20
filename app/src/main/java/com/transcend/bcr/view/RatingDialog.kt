package com.transcend.bcr.view

import android.os.Bundle
import android.view.*
import android.widget.ImageView
import androidx.fragment.app.DialogFragment
import androidx.navigation.fragment.findNavController
import com.transcend.bcr.R
import com.transcend.bcr.command.Firebase
import com.transcend.bcr.constant.Time
import com.transcend.bcr.home.MainActivity
import com.transcend.bcr.preference.AppPref

class RatingDialog : DialogFragment() {
    val EVENT_RATE_GOOD = "Good"
    val EVENT_RATE_SOSO = "Soso"
    val EVENT_RATE_BAD = "Bad"
    val EVENT_RATE_STORE = "PlayStore"
    val EVENT_RATE_LATER = "Later"

    private var rootView: View? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        rootView = LayoutInflater.from(context).inflate(R.layout.fragment_rating, container)
        dialog?.requestWindowFeature(Window.FEATURE_NO_TITLE)
        rootView?.findViewById<ImageView>(R.id.iv_bad)?.setOnClickListener {
            analyzeRatingResult(EVENT_RATE_BAD)
            dialog?.dismiss()
            context?.apply { AppPref.setAppRated(this, true) }
            goToFeedback()
        }
        rootView?.findViewById<ImageView>(R.id.iv_soso)?.setOnClickListener {
            analyzeRatingResult(EVENT_RATE_SOSO)
            dialog?.dismiss()
            (activity as MainActivity).popRatingView()
        }
        rootView?.findViewById<ImageView>(R.id.iv_good)?.setOnClickListener {
            analyzeRatingResult(EVENT_RATE_GOOD)
            dialog?.dismiss()
            (activity as MainActivity).popRatingView()
        }
        if (dialog != null) dialog?.setCanceledOnTouchOutside(false)
        return rootView
    }

    override fun onResume() {
        super.onResume()
        val params = dialog?.window?.attributes
        params?.width = 900
        params?.height = 1000
        dialog?.window?.attributes = params as WindowManager.LayoutParams
    }

    private fun askRating() {
        rootView?.findViewById<View>(R.id.view_thought)?.visibility = View.GONE
        rootView?.findViewById<View>(R.id.view_rating)?.visibility = View.VISIBLE
        rootView?.findViewById<View>(R.id.tv_rate)?.setOnClickListener {
            analyzeRatingResult(EVENT_RATE_STORE)
            dialog?.dismiss()
            (activity as MainActivity).popRatingView()
        }
        rootView?.findViewById<View>(R.id.tv_later)?.setOnClickListener {
            analyzeRatingResult(EVENT_RATE_LATER)
            dialog?.dismiss()
            context?.apply {
                AppPref.setRatingPostpone(this,System.currentTimeMillis() + Time.DELAY_POP_RATING_VIEW)
            }
        }
    }

    private fun goToFeedback() {
        findNavController().navigate(R.id.nav_feedback)
    }
    
    private fun analyzeRatingResult(value: String) {
        context?.apply {
            Firebase.analyzeRatingResult(this, value)
        }
    }
}