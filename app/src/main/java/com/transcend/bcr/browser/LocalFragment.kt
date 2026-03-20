package com.transcend.bcr.browser

import android.app.ProgressDialog
import android.content.DialogInterface
import android.content.pm.ActivityInfo
import android.os.Bundle
import android.view.*
import androidx.appcompat.app.AlertDialog
import androidx.core.content.res.ResourcesCompat
import androidx.lifecycle.Observer
import androidx.lifecycle.ViewModelProvider
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.tabs.TabLayout
import com.transcend.bcr.R
import com.transcend.bcr.browser.view.NpaGridLayoutManager
import com.transcend.bcr.constant.AppConst
import com.transcend.bcr.data.FileInfo
import com.transcend.bcr.home.BaseFragment
import com.transcend.bcr.home.MainActivity
import com.transcend.bcr.preference.AppPref
import com.transcend.bcr.utils.FileUtils
import java.util.concurrent.CopyOnWriteArrayList

class LocalFragment : BaseFragment() {
    companion object {
        const val TYPE_GRID = 0
        const val TYPE_LIST = 1
    }
    private var localViewModel: LocalViewModel?= null
    private var recyclerView: RecyclerView?= null
    private var tab: TabLayout?= null
    private var menu: Menu?= null
    private var curFileType = AppConst.TYPE_VIDEO_NORMAL
    private var adapter = FileAdapter(true)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        localViewModel = ViewModelProvider(this).get(LocalViewModel::class.java)
        val root = inflater.inflate(R.layout.fragment_local, container, false)
        tab = root.findViewById(R.id.tab)
        recyclerView = root.findViewById(R.id.recyclerView)
        recyclerView?.adapter = adapter
        setupUI()
        return root
    }

    override fun onResume() {
        super.onResume()
        onTabSelected(curFileType)
        setUpObserver()
        getFileList()
        setUpSystemUI()
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
    }

    override fun onPause() {
        super.onPause()
        removeObserver()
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
        initLoadingDialog()
        initDeletingDialog()
        initTab()
        updateLayoutType(AppPref.getBrowserDisplayType(context))
        updateTitle(resources.getString(R.string.video))
        setHasOptionsMenu(true)
    }

    private fun setUpObserver() {
        adapter?.selectedFiles?.observe(viewLifecycleOwner, Observer { fileSet ->
            if (adapter.actionMode) {
                updateSelectedNum(fileSet.size)
                updateMenu(fileSet.size)
            } else if (fileSet.isNotEmpty()) {
                cancelActionMode()
                browseFile(fileSet.first().name)
            }
        })
    }

    private fun removeObserver() {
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
        var displayType = AppPref.getBrowserDisplayType(context)
        getFiles(curFileType)?.let { files->
            if (files.size > 1) {
                files.sort()
                adapter.updateDataSet(files, displayType)
            } else {
                adapter.updateDataSet(files, displayType)
            }
            if (files.size == 0) {
                setHasOptionsMenu(false)
            } else {
                setHasOptionsMenu(true)
            }
//            adapter.finish()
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

    private fun initLoadingDialog() {
        val dialog = ProgressDialog(context, R.style.AppAlertDialog)
        dialog.setMessage(context?.getString(R.string.getting_list))
        dialog.setButton(
            DialogInterface.BUTTON_NEGATIVE, context?.getString(R.string.cancel)
        ) { _, _ -> cancelCmd() }
        getViewModel()?.isLoading?.observe(viewLifecycleOwner, Observer { isLoading->
            if (isLoading) {
                dialog.show()
            } else {
                dialog.dismiss()
                onLoadedFiles()
            }
        })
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
        bundle.putInt(AppConst.KEY_FILE_TYPE, curFileType)
        bundle.putBoolean(AppConst.KEY_IS_DOWNLOAD, true)
        bundle.putBoolean(AppConst.KEY_IS_TYPE_C, false)
        if (adapter.fileInfoList.size > 0) {
            if (curFileType == AppConst.TYPE_DOWNLOAD_VIDEO || curFileType == AppConst.TYPE_DOWNLOAD_AUDIO||curFileType == AppConst.TYPE_DOWNLOAD_TIME_LAPSE) {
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

    private fun getViewModel(): LocalViewModel? {
        return localViewModel
    }

    private fun gotoPlayer(bundle: Bundle) {
        findNavController().navigate(R.id.nav_player, bundle)
    }

    private fun gotoPhotoViewer(bundle: Bundle) {
        findNavController().navigate(R.id.nav_photo_viewer, bundle)
    }

    override fun onBackPressed() {
        if (adapter.actionMode) {
            cancelActionMode()
        } else {
            gotoHome()
        }
    }
}