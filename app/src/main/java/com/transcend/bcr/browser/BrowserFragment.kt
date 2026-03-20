package com.transcend.bcr.browser

import android.annotation.SuppressLint
import android.app.ProgressDialog
import android.content.Context
import android.content.DialogInterface
import android.content.pm.ActivityInfo
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.lifecycle.ViewModelProvider
import android.os.Bundle
import android.util.DisplayMetrics
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import com.transcend.bcr.R
import com.transcend.bcr.constant.AppConst
import android.view.*
import androidx.appcompat.app.AlertDialog
import androidx.core.content.res.ResourcesCompat
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Observer
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import com.google.android.material.tabs.TabLayout
import com.transcend.bcr.browser.view.NpaGridLayoutManager
import com.transcend.bcr.browser.view.RenameDialog
import com.transcend.bcr.constant.Model
import com.transcend.bcr.constant.State
import com.transcend.bcr.data.FileInfo
import com.transcend.bcr.home.BaseFragment
import com.transcend.bcr.home.DPBInfo
import com.transcend.bcr.home.MainActivity
import com.transcend.bcr.home.TAG.PAGE
import com.transcend.bcr.preference.AppPref
import com.transcend.bcr.settings.dialog.PasswordDialog
import com.transcend.bcr.utils.FileNameUtils
import com.transcend.bcr.utils.Utils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Dispatchers.Main
import kotlinx.coroutines.launch
import java.lang.Exception
import java.util.concurrent.CopyOnWriteArrayList

const val TYPE_GRID = 0
const val TYPE_LIST = 1

class BrowserFragment : BaseFragment() {
    private val KEY_TYPE = "TYPE"
    private var scope = CoroutineScope(Main)
    private var viewModel: BrowserViewModel? = null
    private var recyclerView: RecyclerView? = null
    private var tabLayout: TabLayout? = null
    private var menu: Menu? = null
    private var refreshLayout: SwipeRefreshLayout? = null
    private var adapter = FileAdapter(false)
    private var curFileType = AppConst.TYPE_VIDEO_NORMAL
    private var progressDialog: ProgressDialog? = null
    private var requestPermission = false
    private var deleteSize = 0.0
    private var selectSize = 0.0
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        curFileType = savedInstanceState?.getInt(KEY_TYPE)?: AppConst.TYPE_VIDEO_NORMAL
        bindToDpbWifi()
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        viewModel = ViewModelProvider(this).get(BrowserViewModel::class.java)
        viewModel?.addLog(PAGE, "Browser")
        val root = inflater.inflate(R.layout.fragment_browser, container, false)
        recyclerView = root.findViewById(R.id.recyclerView)
        recyclerView?.adapter = adapter
        tabLayout = root.findViewById(R.id.tab)
        refreshLayout = root.findViewById(R.id.refresh_layout)
        setUpUI()
        observeUIData()
        progressDialog?.show()
        progressDialog?.setCancelable(false)
        return root
    }

    override fun onResume() {
        super.onResume()
        if (!requestPermission) {
            onTypeSelected()
        }
        setUpSystemUI()

    }

    override fun onPause() {
        super.onPause()
        progressDialog?.dismiss()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(KEY_TYPE, curFileType)
    }

    override fun onCreateOptionsMenu(menu: Menu, inflater: MenuInflater) {
        menu.clear()
        inflater.inflate(R.menu.menu_browser, menu)
        var displayType = AppPref.getBrowserDisplayType(context)
        if (displayType == TYPE_LIST) {
            var item = menu.findItem(R.id.action_display_type)
            item.title = context?.getString(R.string.view_as_icons)
            item.icon = ResourcesCompat.getDrawable(resources, R.drawable.ic_tab_view_grey, null)
        }
        this.menu = menu
        super.onCreateOptionsMenu(menu, inflater)
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        when (item.itemId) {
            R.id.action_delete       -> {
                if(DPBInfo.cgaPassword!="0"){
                    showPasswordDialog(false,State.DELETE)
                }else{
                    showAskDeleteDialog()
                }
            }
            R.id.action_select       -> {
                selectAllFile(false)
                enableSelect(false)
            }
            R.id.action_select_all   -> selectAllFile(true)
            R.id.action_deselect_all -> selectAllFile(false)
            R.id.action_display_type -> changeDisplayType(item)
            R.id.action_download     -> {
                if (checkPermission(activity as MainActivity) == true) {
                    if(DPBInfo.cgaPassword!="0"){
                        showPasswordDialog(false,State.DOWNLOAD)
                    }else{
                        showAskDownloadDialog()
                    }
                } else {
                    requestPermission = true
                }
            }
        }
        return true
    }

    override fun onBackPressed() {
        if (adapter.actionMode) {
            cancelActionMode()
        } else {
            gotoHome()
        }
    }

    override fun onNowModeStatus(status: String) {
        if (status == State.NOW_MODE_MSDC) {
            showMSDCModeDialog()
        }
    }

    override fun onStopRec() {
        super.onStopRec()
        getAllFiles()
    }

    private fun setUpUI() {
        initTab()
        initDialog()
        setHasOptionsMenu(true)
        updateLayoutType(AppPref.getBrowserDisplayType(context))
        title = context?.resources?.getString(R.string.video)?: AppConst.EMPTY
        updateTitle(resources.getString(R.string.video))
        if(DPBInfo.isFullStorageOpenBrowser){
            getAllFiles()
            if(!DPBInfo.deleteFile){
                deleteFileDialog()
            }
        }
        refreshLayout?.setOnRefreshListener {
            getAllFiles()
            refreshLayout?.isRefreshing = false
        }
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
    }

    private fun updateTitle(title: String) {
        (activity as MainActivity).toolbarTitle?.text = title
    }

    private fun initTab() {
        /** Only DPB20/52 has emr videos*/
        if (!hasEmrFiles()) {
            tabLayout?.removeTabAt(1)
        }
        tabLayout?.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab?) {
                onTabSelected(tab?.position?: AppConst.TYPE_VIDEO_NORMAL)
            }
            override fun onTabUnselected(tab: TabLayout.Tab?) {}
            override fun onTabReselected(tab: TabLayout.Tab?) {
                onTabSelected(tab?.position?: AppConst.TYPE_VIDEO_NORMAL)
            }
        })
    }

    private fun onTypeSelected() {
        var position = when (curFileType) {
            AppConst.TYPE_VIDEO_EMR -> 1
            AppConst.TYPE_PHOTO     -> if (hasEmrFiles()) 2 else 1
            AppConst.TYPE_AUDIO     -> if (hasEmrFiles()) 3 else 2
            AppConst.TYPE_DOWNLOAD_TIME_LAPSE -> 1
            else                    -> 0
        }
        onTabSelected(position)
    }

    private fun onTabSelected(position: Int) {
        tabLayout?.setScrollPosition(position,0f,true)
        var displayType = AppPref.getBrowserDisplayType(context)
        curFileType = position
        if (position >= 1 && !hasEmrFiles()) {
            curFileType += 1
        }
        var fileList = getViewModel()?.getFileList(curFileType)
        if (fileList != null && fileList.size > 1) {
            adapter.updateDataSet(fileList.reversed() as ArrayList<FileInfo>, displayType)
        } else {
            adapter.updateDataSet(fileList?: ArrayList(), displayType)
        }
        if (fileList == null || fileList.size == 0) {
            updateMenu(0, 0)
        } else {
            updateMenu(fileList.size, 0)
        }
            updateToolbarTitle(getTitle(curFileType),false)
        cancelActionMode()
    }

    open fun deleteFileDialog() {
        val dialog = context?.let { AlertDialog.Builder(it, R.style.AppAlertDialog) }
        dialog?.setTitle(context?.getString(R.string.full_card))
        dialog?.setMessage(context?.getString(R.string.delete_file_dialog))
        dialog?.setPositiveButton(context?.getString(R.string.confirm)){ _, _ ->
        }
        dialog?.show()
    }
    private fun observeUIData() {
        adapter?.selectedFiles?.observe(viewLifecycleOwner, Observer { fileSet ->
            if (adapter.actionMode) {
                var fileSize = 0L
                val fileInfo= fileSet.toList()
                for(i in 0 until fileSet.size){
                    fileSize+= fileInfo[i].size
                }
                updateSelectedSize(fileSet.size,fileSize.toDouble())
                var fileList = getViewModel()?.getFileList(curFileType)
                updateMenu(fileList?.size?: 0, fileSet.size)
            } else if (fileSet.isNotEmpty()) {
                browseFile(fileSet.first().name, fileSet.first().size)
            }
        })
    }

    private fun browseFile(fileName: String, size: Long) {
        var bundle = Bundle()
        bundle.putParcelableArray(AppConst.KEY_FILE_INFO_LIST, adapter.fileInfoList.toTypedArray())
        bundle.putString(AppConst.KEY_FILE_NAME, fileName)
        bundle.putInt(AppConst.KEY_FILE_TYPE, curFileType)
        bundle.putLong(AppConst.KEY_FILE_SIZE, size)

        val fileViewModel: FileViewModel by activityViewModels()
        fileViewModel.fileList.value = adapter.fileInfoList

        if (adapter.fileInfoList.size > 0) {
            cancelActionMode()
            if (curFileType == AppConst.TYPE_VIDEO_NORMAL) {
                gotoPlayer(bundle)
            }
            else if (curFileType == AppConst.TYPE_PHOTO){
                gotoPhotoViewer(bundle)
            } else{
                gotoPlayer(bundle)
            }
        } else {
//            startGetFiles()
        }
    }

    private fun updateLayoutType(displayType: Int) {
        context?.let { context ->
            if (displayType == TYPE_LIST) {
                recyclerView?.layoutManager = NpaGridLayoutManager(context, 1)
            } else {
                val layout = NpaGridLayoutManager(context, 3)
                layout.spanSizeLookup = object : GridLayoutManager.SpanSizeLookup() {
                    override fun getSpanSize(position: Int): Int {
                        return if (adapter.groupIndex.containsKey(position)) 3 else 1
                    }
                }
                recyclerView?.layoutManager = layout
            }
        }
        adapter.updateDisplayType(displayType)
    }

    private fun getTitle(fileType: Int): String? {
        return when (fileType) {
            1 ->    context?.resources?.getString(R.string.title_emr_video)
            2 ->    context?.resources?.getString(R.string.title_photo)
            3 ->    context?.resources?.getString(R.string.title_audio)
            else -> context?.resources?.getString(R.string.video)
        }
    }

    private fun updateToolbarTitle(title: String?, isSelect: Boolean) {
        val mainActivity = activity as? MainActivity ?: return
        val toolbar = mainActivity.toolbarTitle ?: return

        if (DPBInfo.isFullStorageOpenBrowser&&!isSelect) {
                val fileSizeInGB = bytesToGB(deleteSize)
                if (fileSizeInGB >= 3) {
                    DPBInfo.deleteFile = true
                }

                toolbar.text = when {
                    deleteSize > 0 && fileSizeInGB > 3 -> resources.getString(R.string.continue_recording)
                    deleteSize > 0 -> resources.getString(R.string.already_delete) + title
                    else -> resources.getString(R.string.already_delete) + sizeString
                }
                return
        }
        toolbar.text = title
    }


    private fun getAllFiles() {
        val displayMetrics = DisplayMetrics()
        (activity?.getSystemService(Context.WINDOW_SERVICE) as WindowManager).defaultDisplay?.getMetrics(
            displayMetrics
        )
        DPBInfo.screen = displayMetrics.widthPixels

        getViewModel()?.getFileInfo {
            scope.launch {
                var fileList = getViewModel()?.getFileList(curFileType)
                val displayType = AppPref.getBrowserDisplayType(context)
                if (fileList != null && fileList.size > 1) {
                    adapter.updateDataSet(fileList.reversed() as ArrayList<FileInfo>, displayType)
                } else {
                    adapter.updateDataSet(fileList?: ArrayList(), displayType)
                }
                updateMenu(fileList?.size?: 0, 0)

                progressDialog?.dismiss()
            }
        }
    }

    private fun selectAllFile(value: Boolean) {
        adapter?.selectAllFile(value)
    }

    private fun cancelActionMode() {
        selectAllFile(false)
        adapter?.cancelActionMode()
        var fileList = getViewModel()?.getFileList(curFileType)
        updateMenu(fileList?.size?: 0, 0)
        if(!DPBInfo.isFullStorageOpenBrowser){
            updateToolbarTitle(getTitle(curFileType),false)
        }
    }

    private fun updateMenu(fileNum: Int, selectedFileNum: Int) {
        if (adapter.actionMode) {
            setHasOptionsMenu(true)
            if (selectedFileNum == 1) {
                enableDownload(true)
                enableDelete(true)
                enableSelect(false)
                enableSelectAll(true)
            } else {
                enableDownload(false)
                if (selectedFileNum > 0) {
                    enableDeselectAll(true)
                    enableDelete(true)
                } else {
                    enableDeselectAll(false)
                    enableDelete(false)
                }
            }
        } else {
            setHasOptionsMenu(fileNum != 0)
            enableDownload(false)
            enableDelete(false)
            enableDeselectAll(false)
            enableSelectAll(true)
            enableSelect(true)
        }
    }

    private fun enableDelete(value: Boolean) {
        menu?.findItem(R.id.action_delete)?.isVisible = value
    }

    private fun enableDownload(value: Boolean) {
        menu?.findItem(R.id.action_download)?.isVisible = value
    }

    private fun enableSelectAll(value: Boolean) {
        menu?.findItem(R.id.action_select_all)?.isVisible = value
    }

    private fun enableSelect(value: Boolean) {
        menu?.findItem(R.id.action_select)?.isVisible = value
    }

    private fun enableDeselectAll(value: Boolean) {
        menu?.findItem(R.id.action_deselect_all)?.isVisible = value
    }
    var sizeString = "0.0bytes"
    @SuppressLint("DefaultLocale")
    private fun updateSelectedSize(count: Int,size: Double) {
        val mb = size / (1024 * 1024)
        sizeString = byteToString(mb)
        val format = resources.getString(R.string.media_selected)
        updateToolbarTitle(String.format(format, count)+", "+sizeString,true)
        selectSize =size
    }
    fun bytesToGB(bytes: Double): Double {
        return bytes / (1024.0 * 1024 * 1024) // 1024^3
    }
    private fun getViewModel() : BrowserViewModel?  {
        return viewModel
    }
    var isGoTo = false
    private fun gotoPlayer(bundle: Bundle) {
        isGoTo = true
        findNavController().navigate(R.id.nav_player, bundle)
    }

    private fun gotoPhotoViewer(bundle: Bundle) {
        findNavController().navigate(R.id.nav_photo_viewer, bundle)
    }

    private fun checkPermission(activity: MainActivity) : Boolean? {
        return getViewModel()?.checkPermission(activity)
    }

    private fun initDialog() {
        initDownloadingDialog()
    }

    private fun initDownloadingDialog() {
        progressDialog = ProgressDialog(context, R.style.AppAlertDialog)
        progressDialog?.setMessage(context?.getString(R.string.please_wait))

        val downloadDialog = ProgressDialog(context, R.style.AppAlertDialog)
        downloadDialog.setProgressStyle(ProgressDialog.STYLE_HORIZONTAL)
        downloadDialog.max = 100
        downloadDialog.setMessage(context?.getString(R.string.downloading))
        downloadDialog.setCanceledOnTouchOutside(false)
        downloadDialog.setButton(DialogInterface.BUTTON_NEGATIVE, context?.getString(R.string.cancel)) { _, _ ->  run {
            toastStatus(R.string.download_canceled)
            cancelDownload()
            clearScreenOn()
        } }

        getViewModel()?.downloadBytes?.observe(viewLifecycleOwner, Observer { downloadBytes->
            if (getViewModel()?.totalByte != 0L && (curFileType != AppConst.TYPE_PHOTO)) {
                if (getViewModel() != null) {
                    val progress = (downloadBytes*100/getViewModel()!!.totalByte).toInt()
                    downloadDialog.progress = progress
                    if (downloadBytes != 0L && progress == 100) {
                        downloadDialog.dismiss()
                        if (adapter.actionMode) {
                            cancelActionMode()
                            toastStatus(R.string.download_done)
                        }
                    }
                    if (progress < 100 && isDownloadActive()) {
                        downloadDialog.show()
                        val progressStr = Utils.getByte(downloadBytes.toLong())+"/"+ Utils.getByte(getFileSize())
                        downloadDialog.setProgressNumberFormat(progressStr)
                    } else {
                        downloadDialog.dismiss()
                    }
                }
            }
        })

        getViewModel()?.isDownloading?.observe(viewLifecycleOwner, Observer { isDownloading->
            if (!isDownloading) {
                downloadDialog.dismiss()
                clearScreenOn()
            }
        })

        getViewModel()?.isDownloadFail?.observe(viewLifecycleOwner, Observer { isDownloadFail->
            if (isDownloadFail) {
                downloadDialog.dismiss()
                toastStatus(R.string.download_failed)
                clearScreenOn()
            }
        })

        getViewModel()?.isDeleting?.observe(viewLifecycleOwner, Observer { isDeleting ->
            if (isDeleting) {
                progressDialog?.show()
                progressDialog?.setCancelable(false)
            } else {
                progressDialog?.dismiss()
                cancelActionMode()
                getAllFiles()
                toastStatus(R.string.done)
            }
        })

//        getViewModel()?.isCommandError?.observe(viewLifecycleOwner, { isCommandError ->
//            if (isCommandError) {
//                (activity as? MainActivity)?.reconnect()
//            }
//        })
    }

    private fun changeDisplayType(item: MenuItem) {
        var displayType = AppPref.getBrowserDisplayType(context)
        context?.let { context ->
            if (displayType == TYPE_GRID) {
                AppPref.setBrowserDisplayType(context, TYPE_LIST)
                item.title = context.getString(R.string.view_as_icons)
                item.icon = ResourcesCompat.getDrawable(resources, R.drawable.ic_tab_view_grey, null)
                updateLayoutType(TYPE_LIST)
            } else {
                AppPref.setBrowserDisplayType(context, TYPE_GRID)
                item.title = context.getString(R.string.view_as_list)
                item.icon = ResourcesCompat.getDrawable(resources, R.drawable.ic_tab_listview_grey, null)
                updateLayoutType(TYPE_GRID)
            }
        }
    }

    private fun showPasswordDialog(state:Boolean,step:Int) {
        var dialog = object: PasswordDialog(requireContext(),state) {
            override fun onApply(result: String) {
                if(result == DPBInfo.cgaPassword){
                    if(step==State.DELETE){
                        showAskDeleteDialog()
                    }else if(step==State.DOWNLOAD){
                        showAskDownloadDialog()
                    }
                }else{
                    showPasswordDialog(true,step)
                }
            }
        }
        dialog.show()
    }

    private fun showAskDownloadDialog() {
        if (adapter.actionMode && adapter.selectedFiles.value?.isNotEmpty() == true) {
            val dialog = context?.let { AlertDialog.Builder(it, R.style.AppAlertDialog) }
            dialog?.setTitle(context?.getString(R.string.ask_download))
            var fileInfo = adapter.selectedFiles.value?.first()
            val fileName = fileInfo?.name?.let { FileNameUtils.getDisplayName(it) }
            dialog?.setMessage(fileName)
            dialog?.setPositiveButton(context?.getString(R.string.yes)) { _, _ ->
                var fileInfo = adapter.selectedFiles.value?.first()
                keepScreenOn()
                if (DPBInfo.config.isFileNameEditable) {
                    if (fileInfo != null) {
                        showEditNameDialog(fileInfo)
                    }
                } else {
                    download(curFileType, fileInfo)
                }
            }
            dialog?.setNegativeButton(context?.getString(R.string.no)) { _, _ -> }
            dialog?.show()
        }
    }

    private fun showEditNameDialog(fileInfo: FileInfo) {
        if (adapter.actionMode && adapter.selectedFiles.value?.isNotEmpty() == true) {
            try {
                val fileName = fileInfo.name.split(".")[0]
                val extension = fileInfo.name.split(".")[1]
                var dialog = object: RenameDialog(requireContext()) {
                    override fun onConfirm(newFileName: String) {
                        download(curFileType, fileInfo, "$newFileName.$extension")
                        AppPref.setHasEditedVideo(context, true)
                    }
                }
                dialog.show(fileName)
            } catch (e: Exception) {}
        }
    }

    private fun showAskDeleteDialog() {
        val dialog = context?.let { AlertDialog.Builder(it, R.style.AppAlertDialog) }
        dialog?.setTitle(context?.getString(R.string.ask_delete))
        dialog?.setPositiveButton(context?.getString(R.string.yes)) { _, _ ->
            deleteFile()
            if(DPBInfo.isFullStorageOpenBrowser){
                deleteSize += selectSize
                val mb = deleteSize / (1024 * 1024)
                val deleteAllSize = byteToString(mb)
                updateToolbarTitle(deleteAllSize,false)
            }
        }
        dialog?.setNegativeButton(context?.getString(R.string.no)) { _, _ -> }
        dialog?.show()
    }

    private fun byteToString(mb:Double):String{
        if (mb < 1024) {
           return  String.format("%.1f MB", mb)
        } else {
            val gb = mb / 1024
            return  String.format("%.2f GB", gb)
        }
    }

    private fun deleteFile() {
        val files = adapter.selectedFiles.value
        if (files != null) {
            val filesList = CopyOnWriteArrayList(files.toList())
            getViewModel()?.deleteFile(filesList, curFileType, false)
        }
    }

    private fun cancelDownload() {
        getViewModel()?.cancelDownload()
    }

    private fun download(type: Int, fileInfo: FileInfo?, newFileName: String = AppConst.EMPTY) {
        if (fileInfo != null) {
            getViewModel()?.downloadFile(type, fileInfo, newFileName)
            if (type == AppConst.TYPE_PHOTO) {
                cancelActionMode()
                toastStatus(R.string.download_done)
            }
        }
    }

    private fun isDownloadActive(): Boolean {
        return getViewModel()?.isDownloadActive()?: false
    }

    private fun getFileSize(): Long {
        return getViewModel()?.totalByte?: 0L
    }

    private fun hasEmrFiles(): Boolean {
        return DPBInfo.config.hasEmrVideos
    }

    override fun onWritePermissionGranted() {
        requestPermission = false
        showAskDownloadDialog()
    }

    private fun bindToDpbWifi() {
        val cm = context?.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        for (network in cm.allNetworks) {
            if (cm.getNetworkCapabilities(network)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true) {
                cm.bindProcessToNetwork(network)
            }
        }
    }

    private fun showMSDCModeDialog() {
        context?.apply {
            AlertDialog.Builder(this)
                .setTitle(R.string.connected_to_pc)
                .setPositiveButton(this.resources?.getString(R.string.confirm)) { _, _ ->
                    getViewModel()?.disconnect()
                }
                .setCancelable(false)
                .show()
        }
    }

    private fun keepScreenOn() {
        val mainActivity = activity as? MainActivity
        mainActivity?.keepScreenOn()
    }

    private fun clearScreenOn() {
        val mainActivity = activity as? MainActivity
        mainActivity?.clearScreenOn()
    }
}