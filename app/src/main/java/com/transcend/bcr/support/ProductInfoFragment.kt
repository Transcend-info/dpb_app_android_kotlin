package com.transcend.bcr.support

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.fragment.app.DialogFragment
import com.transcend.bcr.R

class ProductInfoFragment : DialogFragment() {
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        val view = LayoutInflater.from(context).inflate(R.layout.fragment_product_info, container)
        view.findViewById<TextView>(R.id.button_confirm).setOnClickListener {
            dismiss()
        }
        return view
    }
}