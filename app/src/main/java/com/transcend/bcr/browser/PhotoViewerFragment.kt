package com.transcend.bcr.browser

import android.app.Activity
import android.app.StatusBarManager
import android.content.Context
import android.content.DialogInterface
import android.content.pm.ActivityInfo
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.widget.ImageView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.ViewModelProvider
import androidx.navigation.fragment.findNavController
import androidx.viewpager.widget.PagerAdapter
import androidx.viewpager.widget.ViewPager
import com.bumptech.glide.Glide
import com.bumptech.glide.load.DecodeFormat
import com.bumptech.glide.request.RequestOptions
import com.bumptech.glide.request.target.Target
import com.transcend.bcr.constant.AppConst
import com.transcend.bcr.data.FileInfo
import com.transcend.bcr.databinding.FragmentPhotoViewerBinding
import com.transcend.bcr.home.MainActivity
import com.transcend.bcr.view.PhotoViewPager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import androidx.lifecycle.Observer
import com.transcend.bcr.R
import com.transcend.bcr.browser.view.RenameDialog
import com.transcend.bcr.command.Firebase
import com.transcend.bcr.constant.Model
import com.transcend.bcr.constant.State
import com.transcend.bcr.home.DPBInfo
import com.transcend.bcr.home.MainViewModel
import com.transcend.bcr.preference.AppPref
import com.transcend.bcr.settings.dialog.PasswordDialog
import com.transcend.bcr.utils.FileNameUtils
import com.transcend.bcr.utils.NetworkUtils
import com.transcend.bcr.view.Toast

class PhotoViewerFragment : Fragment() {
    private var viewModel: PhotoViewerViewModel? = null
    private var binding: FragmentPhotoViewerBinding? = null
    private var scope = CoroutineScope(Dispatchers.Main)
    private var viewpager: PhotoViewPager? = null
    private var fileList = ArrayList<FileInfo>()
    private var isSharingFile = false
    private val fileViewModel: FileViewModel by activityViewModels()
    private var fileName: String? = null
    private val mainViewModel: MainViewModel by activityViewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        viewModel = ViewModelProvider(this).get(PhotoViewerViewModel::class.java)
        getViewModel()?.isDownload = arguments?.getBoolean(AppConst.KEY_IS_DOWNLOAD)?: false
        getViewModel()?.isTypeC = arguments?.getBoolean(AppConst.KEY_IS_TYPE_C)?: false
        fileName = arguments?.getString(AppConst.KEY_FILE_NAME)
//<<<<<<< Updated upstream
////        getPhotoList()
//        // 觀察 ViewModel 的 fileList
//        fileViewModel.fileList.observe(this) { list ->
//            if (list != null && list.isNotEmpty()) {
//                fileList.clear()
//                fileList.addAll(list)
//                setFileList(ArrayList(list))
//                viewpager?.adapter?.notifyDataSetChanged()
//=======
//>>>>>>> Stashed changes

        getPhotoList()
        // 觀察 ViewModel 的 fileList
//        fileViewModel = ViewModelProvider(requireActivity())
//            .get(FileViewModel::class.java)
        context?.let { Firebase.logScreenView(it, "Photo") }
        savedInstanceState?.remove(AppConst.KEY_BUNDLE_SAVE_STATE)
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
        binding = FragmentPhotoViewerBinding.inflate(inflater, container, false)
        binding?.lifecycleOwner = this
        binding?.viewModel = viewModel
        viewpager = binding?.viewpager as PhotoViewPager

        viewpager?.addOnPageChangeListener(object: ViewPager.OnPageChangeListener {
            override fun onPageScrolled(position: Int, positionOffset: Float, positionOffsetPixels: Int) {}
            override fun onPageSelected(position: Int) {
                getViewModel()?.load(position)
            }
            override fun onPageScrollStateChanged(state: Int) {}
        })
        viewpager?.adapter = context?.let { PhotoPagerAdapter(it, fileList) }

        setUpBtn()
        setUpObserver()
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED

        return binding?.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val fileName = arguments?.getString(AppConst.KEY_FILE_NAME)
        if (fileName != null) {
            var index = getFileIndex(fileName!!)
            viewpager?.currentItem = index
            load(index)
        }
        activity?.onBackPressedDispatcher?.addCallback(viewLifecycleOwner, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                goToBrowser()
            }
        })
//        fileViewModel.fileList.value?.let { list ->
//            if (list.isNotEmpty()) {
//                fileList.clear()
//                fileList.addAll(list)
//                setFileList(ArrayList(list))
//                viewpager?.adapter?.notifyDataSetChanged()
//
//                fileName?.let { name ->
//                    val index = getFileIndex(name)
//                    if (index >= 0) {
//                        viewpager?.currentItem = index
//                        load(index)
//                    }
//                    fileName = null
//                }
//            } else {
//                gotoHome()
//            }
//        }
        val getFileName = arguments?.getString(AppConst.KEY_FILE_NAME)
        if (getFileName != null) {
            var index = getFileIndex(getFileName!!)
            viewpager?.currentItem = index
            load(index)
        }
//        fileViewModel.fileList.observe(viewLifecycleOwner) { list ->
//            if (list != null && list.isNotEmpty()) {
//                fileList.clear()
//                fileList.addAll(list)
//                setFileList(ArrayList(list))
//                viewpager?.adapter?.notifyDataSetChanged()
//
//                fileName?.let { name ->
//                    val index = getFileIndex(name)
//                    if (index >= 0) {
//                        viewpager?.currentItem = index
//                        load(index)
//                    }
//                    fileName = null
//                }
//            } else {
//                gotoHome()
//            }
//        }
    }

    override fun onResume() {
        super.onResume()
        setUpSystemBar()
    }

    override fun onPause() {
        super.onPause()
        if (!isSharingFile) resetSystemBar()
    }

    override fun onDestroy() {
        super.onDestroy()
        /**Cancel get thumbnail task if exists*/
        scope.cancel()
    }

    private fun setUpBtn() {
        binding?.btnBack?.setOnClickListener { goToBrowser() }
        binding?.btnDownload?.setOnClickListener {
            if(DPBInfo.cgaPassword!="0"){
                showPasswordDialog(false,State.DOWNLOAD)
            }else{
                checkPermission(activity as MainActivity)
                showAskDownloadDialog()
            }
        }
        binding?.btnDelete?.setOnClickListener {
            if(DPBInfo.cgaPassword!="0"&&!isLocal()){
                showPasswordDialog(false,State.DELETE)
            }else{
                checkPermission(activity as MainActivity)
                showAskDeleteDialog()
            }
        }

        if (isLocal()) {
            hideDownloadBtn()
            showShareBtn()
            binding?.btnShare?.setOnClickListener {
                if (context != null && !isOuterNetworkConnected()) {
                    showNoInternetDialog()
                } else {
                    share()
                }
            }
        }
    }

    private fun setUpObserver() {
        getViewModel()?.photoCounts?.observe(viewLifecycleOwner) { photoCounts ->
            if (photoCounts.isEmpty()) {
                goToBrowser()
            } else {
                fileList.clear()
                fileList.addAll(photoCounts)
                viewpager?.adapter?.notifyDataSetChanged()
                getViewModel()?.load()
            }
        }

        getViewModel()?.fileName?.observe(viewLifecycleOwner, Observer {
            var index = getFileIndex(it)
            if (index >= 0  && viewpager?.currentItem != index) {
                viewpager?.adapter?.notifyDataSetChanged()
                viewpager?.currentItem = index
            }
        })

        getViewModel()?.isDeleting?.observe(viewLifecycleOwner, Observer { isDeleting ->
            if (!isDeleting) {
                toastStatus(R.string.done)
            }
        })
    }

    private fun getPhotoList() {
        try {
            var fileInfoArray = arguments?.getParcelableArray(AppConst.KEY_FILE_INFO_LIST) as Array<FileInfo>
            fileInfoArray.forEach {
                fileList.add(it)
            }
            setFileList(fileList)
        } catch (e: Exception) {
            if (isVisible) {
                gotoHome()
            }
        }
    }

    inner class PhotoPagerAdapter(context: Context, list: ArrayList<FileInfo>): PagerAdapter() {
        var fileList = list
        var context = context

        override fun getItemPosition(`object`: Any): Int {
            return POSITION_NONE
        }

        override fun instantiateItem(container: ViewGroup, position: Int): Any {
            var root = LayoutInflater.from(context).inflate(R.layout.item_photoview, null)
            loadImage(root.findViewById(R.id.photo_view), fileList[position])
            container.addView(root)
            return root
        }

        override fun getCount(): Int {
            return fileList.size
        }

        override fun destroyItem(container: ViewGroup, position: Int, `object`: Any) {
            container.removeView(`object` as View)
        }

        override fun isViewFromObject(view: View, `object`: Any): Boolean {
            return view == `object`
        }
    }

    private fun setUpSystemBar() {
        activity?.apply {
            (activity as AppCompatActivity)?.supportActionBar?.hide()
            mainViewModel.updateStatusBarColor(R.color.black)

        }
    }

    private fun resetSystemBar() {
        activity?.let {
            (it as AppCompatActivity).supportActionBar?.show()
            mainViewModel.updateStatusBarColor(R.color.colorAccent)
            showSystemBar(it)
        }
    }
    private fun showSystemBar(activity: Activity) {
        val decorView = activity.window.decorView
        val uiOptions = (View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN)
        decorView.systemUiVisibility = uiOptions
    }
    private fun loadImage(imageView: ImageView, fileInfo: FileInfo) {
       val isDownload = arguments?.getBoolean(AppConst.KEY_IS_DOWNLOAD)?: false
        scope.launch {
            context?.let {
                if((DPBInfo.model==Model.DPB10C||DPBInfo.model==Model.DPB10D) && getViewModel()?.isTypeC!!&&!isDownload){
                    Glide.with(it)
                        .load(getDownloadUrlTypeC(fileInfo))
                        .apply(getRequestOptions())
                        .into(imageView)
                }else{
                    Glide.with(it)
                        .load(getDownloadUrl(fileInfo))
                        .apply(getRequestOptions())
                        .into(imageView)
                }

            }
        }
    }

    private fun getRequestOptions(): RequestOptions {
        return RequestOptions()
            .fitCenter()
            .format(DecodeFormat.PREFER_ARGB_8888)
            .override(Target.SIZE_ORIGINAL)
    }

    private fun getDownloadUrl(fileInfo: FileInfo) : String {
        return getViewModel()?.getDownloadUrl(fileInfo)?: ""
    }
    private fun getDownloadUrlTypeC(fileInfo: FileInfo) : String {
        return getViewModel()?.getDownloadUrlTypeC(fileInfo)?: ""
    }
    private fun load(index: Int) {
        getViewModel()?.load(index)
    }

    private fun setFileList(list: ArrayList<FileInfo>) {
        getViewModel()?.fileList = list
    }

    private fun getFileIndex(fileName: String): Int {
        return getViewModel()?.getFileIndex(fileName)?: 0
    }

    private fun downloadFile(newFileName: String = AppConst.EMPTY) {
        getViewModel()?.downloadFile(newFileName)
        toastStatus(R.string.download_done)
    }

    private fun deleteFile() {
        getViewModel()?.deleteFile()
    }

    private fun getCurrentFilePath(): String? {
        return getViewModel()?.getCurFilePath()
    }

    private fun share() {
        isSharingFile = true
        getCurrentFilePath()?.let { (activity as MainActivity).share(it) }
    }

    private fun hideDownloadBtn() {
        binding?.btnDownload?.visibility = View.GONE
    }

    private fun showShareBtn() {
        binding?.btnShare?.visibility = View.VISIBLE
    }

    private fun isLocal(): Boolean {
        return getViewModel()?.isDownload?: true
    }

    private fun isOuterNetworkConnected(): Boolean {
        return NetworkUtils.isOuterNetworkConnected(requireContext())
    }
    private fun showPasswordDialog(state:Boolean,step:Int) {
        var dialog = object: PasswordDialog(requireContext(),state) {
            override fun onApply(result: String) {
                if(result == DPBInfo.cgaPassword){
                    checkPermission(activity as MainActivity)
                    if(step== State.DELETE){
                        showAskDeleteDialog()
                    }else if(step== State.DOWNLOAD){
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
        val askDownloadDialog = context?.let { AlertDialog.Builder(it, R.style.AppAlertDialog) }
        askDownloadDialog?.setTitle(context?.getString(R.string.ask_download))
        val fileName = getViewModel()?.getCurFileName()?.let { FileNameUtils.getDisplayName(it) }
        askDownloadDialog?.setMessage(fileName)
        askDownloadDialog?.setPositiveButton(context?.getString(R.string.yes)
        ) { _, _ ->
            if (DPBInfo.config.isFileNameEditable) {
                showEditNameDialog()
            } else {
                downloadFile()
            }
        }
        askDownloadDialog?.setNegativeButton(context?.getString(R.string.no)
        ) { _, _ -> }
        askDownloadDialog?.show()
    }

    private fun showEditNameDialog() {
        val fileName = getViewModel()?.getCurFileName()
        try {
            var dialog = object: RenameDialog(requireContext()) {
                override fun onConfirm(newFileName: String) {
                    downloadFile(newFileName + AppConst.EXTENSION_JPG)
                    AppPref.setHasEditedVideo(context, true)
                }
            }
            if (fileName != null) {
                dialog.show(fileName)
            }
        } catch (e: Exception) {}
    }

    private fun showAskDeleteDialog() {
        val askDeleteDialog = context?.let { AlertDialog.Builder(it, R.style.AppAlertDialog) }
        askDeleteDialog?.setTitle(context?.getString(R.string.ask_delete))
        askDeleteDialog?.setPositiveButton(context?.getString(R.string.yes)
        ) { _, _ -> deleteFile() }
        askDeleteDialog?.setNegativeButton(context?.getString(R.string.no)
        ) { _, _ -> }
        askDeleteDialog?.show()
    }

    private fun showNoInternetDialog() {
        val message = context?.resources?.getString(R.string.make_sure_internet)
        context?.apply {
            val builder = AlertDialog.Builder(requireContext())
            val dialog = builder.create()
            dialog?.setMessage(message)
            dialog?.setIcon(
                ResourcesCompat.getDrawable(resources, R.drawable.ic_tab_sharelink_lightgrey, null))
            dialog?.setButton(DialogInterface.BUTTON_POSITIVE, requireContext().resources.getString(R.string.yes)) { _, _ -> share() }
            dialog?.setButton(DialogInterface.BUTTON_NEGATIVE, requireContext().resources.getString(R.string.no)) { dialog, _ -> dialog.cancel() }
            dialog?.setCanceledOnTouchOutside(false)
            dialog?.setCancelable(true)
            dialog.show()
        }
    }

    private fun toastStatus(msgId: Int) {
        var toast = Toast()
        context?.apply { toast.show(this, this.resources.getString(msgId)) }
    }

    private fun checkPermission(activity: MainActivity) {
        getViewModel()?.checkPermission(activity)
    }

    private fun getViewModel(): PhotoViewerViewModel? {
        return viewModel
    }

    private fun goToBrowser() {
        val isDownload = arguments?.getBoolean(AppConst.KEY_IS_DOWNLOAD)?: false
        if (!isDownload) {
            binding?.btnBack?.isClickable = false
        }
        hideDropdownUI()
        findNavController().popBackStack()
    }

    private fun hideDropdownUI() {
        (activity as MainActivity).hideDropdownUI()
    }

    private fun gotoHome() {
//        findNavController().navigate(R.id.nav_home)
    }
}