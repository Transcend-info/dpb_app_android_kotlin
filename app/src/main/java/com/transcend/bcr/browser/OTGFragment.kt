package com.transcend.bcr.browser

import android.app.ProgressDialog
import android.content.Context
import android.content.DialogInterface
import android.content.Intent
import android.content.pm.ActivityInfo
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDeviceConnection
import android.hardware.usb.UsbEndpoint
import android.hardware.usb.UsbInterface
import android.net.Uri
import android.os.*
import android.provider.Settings
import android.util.DisplayMetrics
import android.view.*
import androidx.appcompat.app.AlertDialog
import androidx.core.content.res.ResourcesCompat
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Observer
import androidx.lifecycle.ViewModelProvider
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView


import com.google.android.material.tabs.TabLayout
import com.transcend.bcr.BuildConfig
import com.transcend.bcr.R
import com.transcend.bcr.browser.view.NpaGridLayoutManager
import com.transcend.bcr.constant.AppConst
import com.transcend.bcr.constant.Model
import com.transcend.bcr.constant.Time
import com.transcend.bcr.data.FileInfo
import com.transcend.bcr.home.BaseFragment
import com.transcend.bcr.home.DPBInfo
import com.transcend.bcr.home.MainActivity
import com.transcend.bcr.preference.AppPref
import com.transcend.bcr.settings.ScsiCommand
import com.transcend.bcr.utils.Constant
import com.transcend.bcr.utils.FileUtils
import com.transcend.bcr.utils.UsbUtils
import com.transcend.bcr.view.Toast
import kotlinx.coroutines.*
import java.lang.IllegalStateException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.CopyOnWriteArrayList

class OTGFragment : BaseFragment() {
    companion object {
        const val TYPE_GRID = 0
        const val TYPE_LIST = 1
    }
    private var localViewModel: OTGViewModel?= null
    private var recyclerView: RecyclerView?= null

    private var tab: TabLayout?= null
    private var menu: Menu?= null
    private var curFileType = AppConst.TYPE_VIDEO_NORMAL
    private var adapter = FileAdapter(true)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
    }
    var doMsdc = false
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        localViewModel = ViewModelProvider(this).get(OTGViewModel::class.java)
        val root = inflater.inflate(R.layout.fragment_local, container, false)
        tab = root.findViewById(R.id.tab)

        val timeLapseTab = tab!!.getTabAt(3)
        if(DPBInfo.model!= Model.DPB10D){
            timeLapseTab?.view?.visibility = View.GONE
        }
        recyclerView = root.findViewById(R.id.recyclerView)
        recyclerView?.adapter = adapter
        initLoadingDialog()
        UsbUtils.storage=""
        getViewModel()?.isLoading?.postValue(true)

        Handler(Looper.getMainLooper()).postDelayed(Runnable {
            getViewModel()?.allFiles?.clear()
            if (UsbUtils.needMSDC) {
                DPBInfo.isMSDC = true
                doMsdc = true
                loadingDialog!!.show()
                reOpenMSDC()
                    Handler(Looper.getMainLooper()).postDelayed({
                        DPBInfo.isMSDC = false
                        doMsdc = false
                        UsbUtils.needMSDC = false
                        setupUI()
                        setUpObserver()
                        if (UsbUtils.checkOTGPermission(requireContext())){
                              getFileList()
                             }
                        DPBInfo.isConnect = true
                    }, 10000)
            }else{
                setupUI()
                setUpObserver()
                getFileList()
                DPBInfo.isConnect = true
//                getViewModel()?.isLoading?.postValue(false)
            }

        },10)
        return root
    }

    override fun onResume() {
        super.onResume()
        setUpSystemUI()
        onTabSelected(curFileType)

    }
    fun reOpenMSDC(){
        init()
        if(DPBInfo.model==Model.DPB10D){
            ScsiCommand.scsiDPBCommandFirst(0xcc.toByte(),4)
        }else{
            ScsiCommand.scsiDPBCommandFirst(0xc8.toByte(),4)
        }
        val byteReceive = ByteBuffer.allocate(4)
        ReceiveCommand(byteReceive)
    }
    private lateinit var usbInterface: UsbInterface
    private var usbEndpointOut: UsbEndpoint? = null
    private var usbEndpointIn: UsbEndpoint? = null
    private var usbDeviceConnection: UsbDeviceConnection? = null

    fun init() {
        var endIn: UsbEndpoint? = null
        var endOut: UsbEndpoint? = null
        if (UsbUtils.usbDevice != null && UsbUtils.usbDevice!!.interfaceCount > 0) {
            usbInterface = UsbUtils.usbDevice!!.getInterface(0)
            for (i in 0 until usbInterface.endpointCount) {
                if (usbInterface.getEndpoint(i).type == UsbConstants.USB_ENDPOINT_XFER_BULK) {
                    if (usbInterface.getEndpoint(i).direction == UsbConstants.USB_DIR_IN) {
                        endIn = usbInterface.getEndpoint(i)
                    } else {
                        endOut = usbInterface.getEndpoint(i)
                    }
                }
            }
        }
        if (endIn != null && endOut != null) {
            usbEndpointIn = endIn
            usbEndpointOut = endOut
        }
    }
    fun ReceiveCommand(byteReceive: ByteBuffer): Boolean {
        byteReceive.order(ByteOrder.LITTLE_ENDIAN)
        var tryGetInfo = true
        var count = 0
        while (tryGetInfo) {
            try {
                if (usbDeviceConnection == null)
                    usbDeviceConnection = UsbUtils.usbManager?.openDevice(UsbUtils.usbDevice)
                if (usbDeviceConnection != null &&
                    usbDeviceConnection!!.bulkTransfer(usbEndpointIn, byteReceive.array(), byteReceive.capacity(), 8000) > 0){
                    return true
                } else {
                    if(DPBInfo.isMSDC){
                        return true
                    }else{
                        count++
                        if (count > 10){
                            tryGetInfo = false
                        }
                    }
                }
                Thread.sleep(2000)
            } catch (e: java.lang.Exception) {
                e.printStackTrace()
            }
        }
        return false
    }

    override fun onLocationDisabled() {
        val dialog = context?.let { AlertDialog.Builder(it, R.style.AppAlertDialog) }
        dialog?.setTitle(context?.getString(R.string.for_search_around_device_request_location_permission))
        dialog?.setPositiveButton(context?.getString(R.string.confirm)){ _, _ ->

            try {
                val uri = Uri.parse("package:${BuildConfig.APPLICATION_ID}")
                var intent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,uri)
                startActivity(intent)
            } catch (e: java.lang.Exception) {}
        }
        dialog?.show()
    }
    override fun onCreateOptionsMenu(menu: Menu, inflater: MenuInflater) {
        menu.clear()
        inflater.inflate(R.menu.menu_local, menu)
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
            R.id.action_delete -> showAskDeleteDialog()
            R.id.action_select_all -> selectAllFile(true)
            R.id.action_deselect_all -> selectAllFile(false)
            R.id.action_display_type -> changeDisplayType(item)
            R.id.action_share -> if (adapter.actionMode) {
                var selectedFiles = adapter.selectedFiles.value
                if (selectedFiles != null && selectedFiles.size == 1) {
                    selectedFiles.first()?.apply { share(this) }
                }
            }
        }
        return super.onOptionsItemSelected(item)
    }

    override fun onDisconnected() {}

    private fun setupUI() {

        initDeletingDialog()
        initTab()
        updateLayoutType(AppPref.getBrowserDisplayType(context))
        if(curFileType==0){
            updateTitle(resources.getString(R.string.video))
        }else if(curFileType==1){
            updateTitle(resources.getString(R.string.title_photo))
        }else if(curFileType==3){
            updateTitle(resources.getString(R.string.time_lapse))
        }else{
            updateTitle(resources.getString(R.string.title_audio))

        }

        setHasOptionsMenu(true)
        UsbUtils.isOtgDeviceExist(requireContext())
    }

    private fun setUpObserver() {
        try{
            adapter.selectedFiles.observe(viewLifecycleOwner) { fileSet ->
                if (adapter.actionMode) {
                    updateSelectedNum(fileSet.size)
                    updateMenu(fileSet.size)
                } else if (fileSet.isNotEmpty()) {
                    cancelActionMode()
                    browseFile(fileSet.first().name)
                }
            }
        }catch (e:Exception){
            getViewModel()?.isLoading?.postValue(false)
        }

    }
    private fun removeObserver() {
        getViewModel()?.isLoading?.postValue(false)
        adapter?.selectedFiles?.removeObservers(this)
    }

    private fun onTabSelected(position: Int) {
        tab?.setScrollPosition(position, 0f, true)
        curFileType = position
        updateTitle(position)
        cancelActionMode()
        refreshFileList()
    }

    private fun refreshFileList() {
        val windowManager =
            requireActivity().getSystemService(Context.WINDOW_SERVICE) as WindowManager

        val screenWidth = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val metrics = windowManager.currentWindowMetrics
            metrics.bounds.width()
        } else {
            val displayMetrics = DisplayMetrics()
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay.getMetrics(displayMetrics)
            displayMetrics.widthPixels
        }

        DPBInfo.screen = screenWidth

        var displayType = AppPref.getBrowserDisplayType(context)
        getFiles(curFileType)?.let { files->
            if (files.size > 1) {
                files.sort()
                adapter.updateDataSetOTG(files, displayType)
            } else {
                adapter.updateDataSetOTG(files, displayType)
            }
            if (files.size == 0) {
                setHasOptionsMenu(false)
            } else {
                setHasOptionsMenu(true)
            }
        }
        adapter.finish()
        if(!DPBInfo.isMSDC&&!doMsdc){
            loadingDialog!!.dismiss()
        }
    }

    private fun onLoadedFiles() {
        refreshFileList()
    }

    private fun initTab() {
        tab?.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab?) {
                onTabSelected(tab?.position?: 0)
            }
            override fun onTabUnselected(tab: TabLayout.Tab?) {}
            override fun onTabReselected(tab: TabLayout.Tab?) {
                onTabSelected(tab?.position?: 0)
            }
        })
    }
    var loadingDialog: ProgressDialog? = null
    private fun initLoadingDialog() {
        loadingDialog = ProgressDialog(context, R.style.AppAlertDialog)
        loadingDialog!!.setMessage(context?.getString(R.string.getting_list))
        loadingDialog!!.setButton(
            DialogInterface.BUTTON_NEGATIVE, context?.getString(R.string.cancel)
        ) { _, _ -> cancelCmd() }

        getViewModel()?.isLoading?.observe(viewLifecycleOwner) { isLoading ->
            if (isLoading) {
                loadingDialog!!.show()
            } else {
                onLoadedFiles()
            }
        }
    }

    private fun initDeletingDialog() {
        val dialog = ProgressDialog(context, R.style.AppAlertDialog)
        getViewModel()?.isDeleting?.observe(viewLifecycleOwner, Observer { isDeleting->
            if (isDeleting) {
                dialog.setMessage(context?.getString(R.string.msg_please_wait))
                dialog.setButton(DialogInterface.BUTTON_NEGATIVE, context?.getString(R.string.cancel)) { _, _ -> cancelCmd() }
                dialog.show()
            } else {
                dialog.dismiss()
                getFileList(curFileType)
                adapter?.cancelActionMode()
                updateTitle(curFileType)
                toastStatus(R.string.done)
            }
        })
    }

    private fun showAskDeleteDialog() {
        val dialog = context?.let { AlertDialog.Builder(it, R.style.AppAlertDialog) }
        dialog?.setTitle(context?.getString(R.string.ask_delete))
        dialog?.setPositiveButton(context?.getString(R.string.yes)) { _, _ ->
            val files = adapter.selectedFiles.value
            if (files != null) {
                val filesList = CopyOnWriteArrayList(files.toList())
                deleteFile(filesList, curFileType)
                UsbUtils.needRefreshStorage = true
                loadingDialog!!.dismiss()
            }
            cancelActionMode()
        }
        dialog?.setNegativeButton(context?.getString(R.string.no)) { _, _ -> }
        dialog?.show()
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

    private fun updateSelectedNum(count: Int) {
        val format = resources.getString(R.string.media_selected)
        updateTitle(String.format(format, count))
    }

    private fun updateTitle(type: Int) {
        when (type) {
            0 -> updateTitle(resources.getString(R.string.video))
            1 -> updateTitle(resources.getString(R.string.title_photo))
            2 -> updateTitle(resources.getString(R.string.title_audio))
            3 -> updateTitle(resources.getString(R.string.time_lapse))
        }
    }

    private fun updateTitle(title: String) {
        (activity as MainActivity).toolbarTitle?.text = title
    }

    private fun updateMenu(selectedFiles: Int) {
        if (selectedFiles == 0) {
            enableShare(false)
            enableDelete(false)
        } else if (selectedFiles == 1) {
            enableShare(true)
            enableDelete(true)
        } else {
            enableShare(false)
            enableDelete(true)
        }
    }

    private fun cancelActionMode() {
        adapter?.cancelActionMode()
        updateTitle(curFileType)
        enableShare(false)
        enableDelete(false)
    }

    private fun getFileList() {
        getViewModel()?.getFileList()
    }

    private fun getFileList(type: Int) {
        getViewModel()?.getFileList(type)
    }

    private fun getFiles(type: Int): ArrayList<FileInfo>? {
        return if (getViewModel() != null) {
            getViewModel()?.allFiles?.get(type)
        } else {
            ArrayList()
        }
    }

    private fun browseFile(fileName: String) {
        var bundle = Bundle()
        bundle.putParcelableArray(AppConst.KEY_FILE_INFO_LIST, adapter.fileInfoList.toTypedArray())
        bundle.putString(AppConst.KEY_FILE_NAME, fileName)
        var position = curFileType
        if (curFileType >= 1 ) {
            position+=1
        }
        bundle.putInt(AppConst.KEY_FILE_TYPE, position)
        bundle.putBoolean(AppConst.KEY_IS_DOWNLOAD, false)
        bundle.putBoolean(AppConst.KEY_IS_TYPE_C, true)
        val fileViewModel: FileViewModel by activityViewModels()
        fileViewModel.fileList.value = adapter.fileInfoList

        if (adapter.fileInfoList.size > 0) {
            if (curFileType == AppConst.TYPE_DOWNLOAD_VIDEO || curFileType == AppConst.TYPE_DOWNLOAD_AUDIO||curFileType==AppConst.TYPE_DOWNLOAD_TIME_LAPSE) {
                gotoPlayer(bundle)
            } else {
                gotoPhotoViewer(bundle)
            }
        } else {
            getFileList()
        }
    }

    private fun deleteFile(files: List<FileInfo>, fileType: Int) {
        getViewModel()?.deleteFile(files, fileType)
    }

    private fun selectAllFile(value: Boolean) {
        adapter?.selectAllFile(value)
    }

    private fun cancelCmd() {
        getViewModel()?.cancelCmd()
    }

    private fun enableShare(value: Boolean) {
        menu?.findItem(R.id.action_share)?.isVisible = value
    }

    private fun enableDelete(value: Boolean) {
        menu?.findItem(R.id.action_delete)?.isVisible = value
    }

    private fun share(fileInfo: FileInfo) {
        context?.apply {
            if (FileUtils.useMediaStoreAPI(this)) {
                (activity as MainActivity).share(fileInfo.uri.toString())
            } else {
                fileInfo.path?.let { (activity as MainActivity).share(it) }
            }
        }
    }

    private fun getViewModel(): OTGViewModel? {
        return localViewModel
    }

    private fun gotoPlayer(bundle: Bundle) {
        findNavController().navigate(R.id.nav_player, bundle)
    }

    private fun gotoPhotoViewer(bundle: Bundle) {
        findNavController().navigate(R.id.nav_photo_viewer, bundle)
    }

    override fun onBackPressed() {
        gotoHome()
    }
}