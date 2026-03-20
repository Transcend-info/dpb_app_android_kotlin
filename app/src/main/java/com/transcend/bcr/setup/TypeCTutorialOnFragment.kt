package com.transcend.bcr.setup

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.DialogInterface
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.PorterDuff
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.storage.StorageManager
import android.provider.Settings
import android.view.*
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import androidx.documentfile.provider.DocumentFile
import androidx.navigation.fragment.findNavController
//import com.github.mjdev.libaums.UsbMassStorageDevice
import com.transcend.bcr.BuildConfig
import com.transcend.bcr.R
import com.transcend.bcr.constant.AppConst
import com.transcend.bcr.constant.Model
import com.transcend.bcr.home.BaseFragment
import com.transcend.bcr.home.DPBInfo
import com.transcend.bcr.home.MainActivity
import com.transcend.bcr.preference.AppPref
import com.transcend.bcr.usb.UsbMassStorageDevice
import com.transcend.bcr.utils.Constant
import com.transcend.bcr.utils.PermissionUtils
import com.transcend.bcr.utils.UsbUtils
import com.transcend.bcr.utils.UsbUtils.ACTION_USB_PERMISSION
import org.videolan.libvlc.MediaPlayer

class TypeCTutorialOnFragment : BaseFragment() {

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        val root = inflater.inflate(R.layout.fragment_typc_tutorial_on, container, false)
        var product = arguments?.getString(AppConst.KEY_SELECT_PRODUCT)
        root.findViewById<ImageView>(R.id.iv_product).setImageDrawable(ResourcesCompat.getDrawable(resources, R.drawable.img_plugin_dpb, null))
        root.findViewById<TextView>(R.id.tv_product).text = context?.resources?.getString(R.string.plug_in_dpb)
        root.findViewById<TextView>(R.id.bottom_btn).setOnClickListener {
            checkOtgDevice()
        }

        root.findViewById<ImageView>(R.id.iv_help).setOnClickListener {
            gotoHelp()
        }
        title = context?.resources?.getString(R.string.pairing_your_camera)?: AppConst.EMPTY
        return root
    }

    override fun onCreateOptionsMenu(menu: Menu, inflater: MenuInflater) {
        menu.clear()
        inflater.inflate(R.menu.menu_help, menu)
        menu.findItem(R.id.action_help).icon?.setColorFilter(Color.WHITE, PorterDuff.Mode.SRC_IN)
        super.onCreateOptionsMenu(menu, inflater)
    }

    private val REQUEST_SAF = 1337

    fun checkOtgDevice() {
        val isFindDevice = UsbUtils.isOtgDeviceExist((activity as MainActivity))
        if (isFindDevice) {
            if (UsbUtils.usbDevice != null) {
                if (UsbUtils.devices!!.isNotEmpty()&& UsbUtils.devices!![0].usbDevice.productName.toString().contains("10")) {
                    if (UsbUtils.hasUSBPermission()){
                        if (UsbUtils.checkOTGPermission((activity as MainActivity))){
                            val arguments: Bundle? = Bundle()
                            arguments?.putString("dest", "/")   //設定根路徑
                            if(UsbUtils.devices!![0].usbDevice.productName.toString().trim().contains("DPB10C")){
                                DPBInfo.model = Model.DPB10C
                                DPBInfo.name = "DPB10C"
                            }else{
                                DPBInfo.model = Model.DPB10D
                                DPBInfo.name = "DPB10D"
                            }
                            DPBInfo.pid =  Integer.toHexString(UsbUtils.devices!![0].usbDevice.productId)
                            addDevice(DPBInfo)
                            gotoHistory()
                        }else{
                            dialog()
                        }
                    }else{
                        UsbUtils.doUSBRequestPermission(requireContext())
                    }
                }else{
                    dialogNotSupport()
                }
            }
        }
    }


    fun dialog(){
        val builder = AlertDialog.Builder(requireContext(),R.style.MyAlertTheme)
        builder.setTitle(activity?.getString(R.string.fw_remind_title))
        builder.setView(R.layout.dialog_ask_exit)
        builder.setNegativeButton(activity?.getString(R.string.cancel), null)
        builder.setPositiveButton(activity?.getString(R.string.confirm), null)
        builder.setCancelable(false)
        val dialog = builder.show()
        val tv = dialog.findViewById<TextView>(R.id.message)
        tv?.setText(activity?.getString(R.string.q_otg_permission_remind))
        val posBtn = dialog.getButton(DialogInterface.BUTTON_POSITIVE)
        posBtn.setOnClickListener {
            try {
                val storageManager = activity?.getSystemService(
                    StorageManager::class.java)!!
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    startActivityForResult(
                        storageManager.primaryStorageVolume.createOpenDocumentTreeIntent(),
                        REQUEST_SAF
                    )
                }
            } catch (e: ActivityNotFoundException) {
//                        FirebaseAnalyticsFactory().getInstance().cLogNonFatalException(e)
            } catch (e: NullPointerException){
//                        FirebaseAnalyticsFactory().getInstance().cLogNonFatalException(e)
            } catch (e: java.lang.Exception){
//                        FirebaseAnalyticsFactory().getInstance().cLogNonFatalException(e)
            }
            dialog.dismiss()
        }
        posBtn.textSize = 18f
        val negBtn = dialog.getButton(DialogInterface.BUTTON_NEGATIVE)
        negBtn.setOnClickListener {
            dialog.dismiss()
        }
        negBtn.textSize = 18f
        posBtn.setTextColor(requireActivity().getColor(R.color.colorTsRedLightBlue))
        negBtn.setTextColor(requireActivity().getColor(R.color.colorDialogBtnDisable))

    }

    fun dialogNotSupport(){
        val builder = AlertDialog.Builder(requireContext(),R.style.MyAlertTheme)
        builder.setTitle(activity?.getString(R.string.fw_remind_title))
        builder.setView(R.layout.dialog_ask_exit)
        builder.setPositiveButton(activity?.getString(R.string.confirm), null)
        builder.setNegativeButton(activity?.getString(R.string.help), null)

        builder.setCancelable(false)
        val dialog = builder.show()
        val tv = dialog.findViewById<TextView>(R.id.message)
//        tv?.setText(activity?.getString(R.string.q_otg_permission_remind))
        tv?.text = activity?.getString(R.string.not_supported_content)
        val posBtn = dialog.getButton(DialogInterface.BUTTON_POSITIVE)
        posBtn.setOnClickListener {

            dialog.dismiss()
        }
        posBtn.textSize = 18f
        val negBtn = dialog.getButton(DialogInterface.BUTTON_NEGATIVE)
        negBtn.setOnClickListener {
            gotoHelp()
            dialog.dismiss()
        }
        negBtn.textSize = 18f
        posBtn.setTextColor(requireActivity().getColor(R.color.colorTsRedLightBlue))
        negBtn.setTextColor(requireActivity().getColor(R.color.colorButton))

    }
    @Deprecated("Deprecated in Java")
    override fun onActivityResult(
        requestCode: Int,
        resultCode: Int,
        data: Intent?
    ) {
        try{
            val uri = data?.data
            if(checkOTG(uri!!)){
                val explicitIntent = Intent(ACTION_USB_PERMISSION)
                explicitIntent.setPackage(requireContext().packageName)
                (activity as MainActivity).contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
                AppPref.setOTGKey((activity as MainActivity), UsbUtils.usbDevice?.serialNumber, uri.toString())
                UsbUtils.doUSBRequestPermission((activity as MainActivity))
                val devices = UsbMassStorageDevice.getMassStorageDevices(requireContext())
                if (devices.isNotEmpty()&& devices[0].usbDevice.productName.toString().contains("10C")){
                    DPBInfo.model = Model.DPB10C
                    DPBInfo.name = "DPB10C"
                    addDevice(DPBInfo)
                }else  if (devices.isNotEmpty()&& devices[0].usbDevice.productName.toString().contains("10D")){
                    DPBInfo.model = Model.DPB10D
                    DPBInfo.name = "DPB10D"
                    addDevice(DPBInfo)
                }
                (activity as MainActivity).updateDrawer()
//            openSomeActivityForResult()
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R ||
                    (Environment.isExternalStorageManager() && Build.VERSION.SDK_INT <= Build.VERSION_CODES.S_V2)) {
                    if (ContextCompat.checkSelfPermission((activity as MainActivity), android.Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
                        ActivityCompat.requestPermissions((activity as MainActivity), arrayOf(android.Manifest.permission.WRITE_EXTERNAL_STORAGE), Constant.onHOMEPERMISSIONS_REQUEST_WRITE_STORAGE)
                    }
                }
                gotoHistory()
            }else{
                gotoHelp()
            }
        }catch (e:NullPointerException){
            gotoHelp()
        }
    }
    private fun gotoHelp() {
        val bundle = Bundle()
        bundle.putString("url", "https://help.transcendcloud.com/DriveProBody/index.html?page=dpb10c&section=1_3")
        findNavController().navigate(R.id.nav_help,bundle)
    }
    private fun gotoHistory() {
        findNavController().navigate(R.id.nav_history)
    }
}