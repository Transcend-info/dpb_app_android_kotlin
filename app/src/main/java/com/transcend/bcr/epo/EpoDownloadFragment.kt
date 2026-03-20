package com.transcend.bcr.epo

import android.content.DialogInterface
import android.net.wifi.WifiManager
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.res.ResourcesCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import androidx.navigation.fragment.findNavController
import com.transcend.bcr.R
import com.transcend.bcr.constant.AppConst
import com.transcend.bcr.constant.Time
import com.transcend.bcr.databinding.FragmentEpoDownloadBinding
import com.transcend.bcr.home.DPBInfo
import com.transcend.bcr.home.MainActivity
import com.transcend.bcr.utils.DataUtils
import com.transcend.bcr.utils.NetworkUtils

class EpoDownloadFragment : Fragment() {

    private var binding: FragmentEpoDownloadBinding? = null
    private var viewModel: EpoDownloadViewModel? = null
    private var downloadList = ArrayList<String>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        viewModel = ViewModelProvider(this).get(EpoDownloadViewModel::class.java)
        binding = FragmentEpoDownloadBinding.inflate(inflater, container,false)
        binding?.viewModel = viewModel
        binding?.lifecycleOwner = this

        binding?.btnDownload?.setOnClickListener {
            if(isOuterNetworkConnected()){
                for(i in 1 until 11){
                    downloadList.add("EPO_GPS_3_$i.DAT")
                }
                deleteCacheEpo(downloadList)
                keepScreenOn()
                downloadEpo()
            }else{
                showNoInternetDialog()
            }

        }
        binding?.btnNotNow?.setOnClickListener {
            setDelayEpo()
            gotoHistory()
        }
        binding?.btnDownloadDone?.setOnClickListener {
            clearScreenOn()
            gotoHistory()
        }

        updateActionBar(context?.resources?.getString(R.string.epo_download_title)?: "")

        return binding?.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        var size = DataUtils.getByte(getDownloadSize(downloadList))
        binding?.tvDownloadSize?.text = "270KB"
    }

    private fun showNoInternetDialog() {
        val message = context?.resources?.getString(R.string.make_sure_internet)
        context?.apply {
            val builder = AlertDialog.Builder(requireContext())
            val dialog = builder.create()
            dialog?.setMessage(message)
            dialog?.setIcon(
                ResourcesCompat.getDrawable(resources, R.drawable.ic_tab_sharelink_lightgrey, null))
            dialog?.setButton(DialogInterface.BUTTON_POSITIVE, requireContext().resources.getString(R.string.ok)) { _, _ ->  }
            dialog?.setCanceledOnTouchOutside(false)
            dialog?.setCancelable(true)
            dialog.show()
        }
    }

    private fun isOuterNetworkConnected(): Boolean {
        return NetworkUtils.isOuterNetworkConnected(requireContext())
    }

    private fun getDownloadSize(list: ArrayList<String>): Long {
        return getViewModel()?.getDownloadSize(list)?: 0L
    }

    private fun deleteCacheEpo(list: ArrayList<String>) {
        getViewModel()?.deleteCacheEpo(list)
    }

    private fun downloadEpo() {
        getViewModel()?.downloadEpo()
    }

    private fun setDelayEpo() {
        getViewModel()?.setDelayDownloadEpo(false, Time.DELAY_HOUR_EPO_DOWNLOAD)
    }

    private fun getViewModel(): EpoDownloadViewModel? {
        return viewModel
    }

    private fun gotoHistory() {
        findNavController().navigate(R.id.nav_history)
    }

    private fun updateActionBar(title: String) {
        (activity as MainActivity).toolbarTitle?.text = title
        (activity as AppCompatActivity)?.supportActionBar?.setDisplayHomeAsUpEnabled(false)
    }

    private fun keepScreenOn() {
        (activity as? MainActivity)?.keepScreenOn()
    }

    private fun clearScreenOn() {
        (activity as? MainActivity)?.clearScreenOn()
    }
}