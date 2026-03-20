package com.transcend.bcr.firmware

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import androidx.navigation.fragment.findNavController
import com.transcend.bcr.R
import com.transcend.bcr.constant.AppConst
import com.transcend.bcr.constant.Time
import com.transcend.bcr.databinding.FragmentFirmwareDownloadBinding
import com.transcend.bcr.home.MainActivity
import com.transcend.bcr.utils.DataUtils

class FirmwareDownloadFragment: Fragment() {

    private var binding: FragmentFirmwareDownloadBinding? = null
    private var viewModel: FirmwareDownloadViewModel? = null
    private var downloadList = ArrayList<String>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        downloadList = arguments?.getStringArrayList(AppConst.KEY_DOWNLOAD_FW_LIST) as ArrayList
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        viewModel = ViewModelProvider(this).get(FirmwareDownloadViewModel::class.java)
        binding = FragmentFirmwareDownloadBinding.inflate(inflater, container,false)
        binding?.viewModel = viewModel
        binding?.lifecycleOwner = this

        binding?.btnDownload?.setOnClickListener {
            deleteCacheFirmware(downloadList)
            keepScreenOn()
            downloadFirmware(downloadList)
        }
        binding?.btnNotNow?.setOnClickListener {
            setDelayUpdateFw()
            gotoHistory()
        }
        binding?.btnDownloadDone?.setOnClickListener {
            clearScreenOn()
            gotoHistory()
        }

        updateActionBar(context?.resources?.getString(R.string.update_database)?: "")

        return binding?.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        var size = DataUtils.getByte(getDownloadSize(downloadList))
        binding?.tvDownloadSize?.text = size
    }

    private fun getDownloadSize(list: ArrayList<String>): Long {
        return getViewModel()?.getDownloadSize(list)?: 0L
    }

    private fun deleteCacheFirmware(list: ArrayList<String>) {
        getViewModel()?.deleteCacheFirmware(list)
    }

    private fun downloadFirmware(list: ArrayList<String>) {
        getViewModel()?.downloadFirmware(list)
    }

    private fun setDelayUpdateFw() {
        getViewModel()?.setDelayUpdateFw(false, Time.DELAY_HOUR_FIRMWARE_DOWNLOAD)
    }

    private fun getViewModel(): FirmwareDownloadViewModel? {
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