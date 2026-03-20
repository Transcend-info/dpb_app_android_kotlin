package com.transcend.bcr

import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.PorterDuff
import android.net.Uri
import android.os.Environment
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.appcompat.widget.SwitchCompat
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.DrawableCompat
import androidx.databinding.BindingAdapter
import com.bumptech.glide.Glide
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.bumptech.glide.request.RequestOptions
import com.transcend.bcr.command.BleModelCommand
import com.transcend.bcr.command.Command
import com.transcend.bcr.command.UsbModelCommand
import com.transcend.bcr.command.WifiModelCommand
import com.transcend.bcr.constant.AppConst
import com.transcend.bcr.constant.ProductName
import com.transcend.bcr.data.FileInfo
import com.transcend.bcr.home.DPBInfo
import com.transcend.bcr.utils.FileNameUtils
import java.io.File
import androidx.core.graphics.toColorInt

object BindingAdapter {
    @BindingAdapter("visible")
    @JvmStatic
    fun setVisible(view: View, visible: Boolean) {
        view.visibility = if (visible) View.VISIBLE else View.GONE
    }

    @BindingAdapter("batteryColor")
    @JvmStatic
    fun setBatterLevel(bar: ProgressBar, level: Int) {
        DrawableCompat.setTint(bar.progressDrawable, getLevelColor(level))
    }

    private fun getLevelColor(level: Int): Int {
        val batteryHigh = 67
        val batteryLow = 31
        return if (level >= batteryHigh) {
            -0xcc669a
        } else if (level in batteryLow until batteryHigh) {
            -0x9a00
        } else if (level ==0) {
            -0
        }else {
            -0x69ffec
        }
    }

    @BindingAdapter("productSrc")
    @JvmStatic
    fun setProductSrc(view: ImageView, productName: String) {
        var product = if (productName != AppConst.EMPTY) productName else DPBInfo.config.productName
        if (product == ProductName.DPB20) {
            view.setImageDrawable(ContextCompat.getDrawable(view.context, R.drawable.img_dpb_homepage_dpb20))
        } else if (product == ProductName.DPB52) {
            view.setImageDrawable(ContextCompat.getDrawable(view.context, R.drawable.img_dpb_homepage_dpb52))
        } else if (product == ProductName.DPB60) {
            view.setImageDrawable(ContextCompat.getDrawable(view.context, R.drawable.img_dpb_homepage_dpb60))
        } else if (product == ProductName.DPB70) {
            view.setImageDrawable(ContextCompat.getDrawable(view.context, R.drawable.img_homepage_dpb70))
        } else if (product == ProductName.DPB10C||product == ProductName.DPB10D) {
            view.setImageDrawable(ContextCompat.getDrawable(view.context, R.drawable.img_homepage_dpb10c))
        } else if (product == ProductName.DPB40) {
            view.setImageDrawable(ContextCompat.getDrawable(view.context, R.drawable.img_homepage_dpb40))
        } else {
            view.setImageDrawable(ContextCompat.getDrawable(view.context, R.drawable.img_dpb_homepage_dpb30))
        }
    }

    @BindingAdapter("stealthMode")
    @JvmStatic
    fun setStealthMode(view: ImageView, isEnabled: Boolean) {
        if (isEnabled) {
            view.setImageDrawable(ContextCompat.getDrawable(view.context, R.drawable.ic_dpb_homepage_stealthmode_on_grey))
        } else {
            view.setImageDrawable(ContextCompat.getDrawable(view.context, R.drawable.ic_dpb_homepage_stealthmode_off_grey))
        }
    }

    @BindingAdapter("microphone")
    @JvmStatic
    fun setMicrophone(view: ImageView, status: String) {
        if (status == view.context.getString(R.string.on)) {
            view.setImageDrawable(ContextCompat.getDrawable(view.context, R.drawable.ic_dpb_homepage_microphone_grey))
        } else {
            view.setImageDrawable(ContextCompat.getDrawable(view.context, R.drawable.ic_dpb_homepage_microphoneoff_grey))
        }
    }

    @BindingAdapter("gps")
    @JvmStatic
    fun setLocation(view: ImageView, status: Boolean) {
        if (status) {
            view.setImageDrawable(ContextCompat.getDrawable(view.context, R.drawable.ic_dpb_homepage_location_grey))
        } else {
            view.setImageDrawable(ContextCompat.getDrawable(view.context, R.drawable.ic_dpb_homepage_locationoff_grey))
        }
    }

    @BindingAdapter("recordStatus")
    @JvmStatic
    fun setRecordStatus(view: ImageView, isRecording: Boolean) {
        if (isRecording) {
            view.setColorFilter(Color.RED, PorterDuff.Mode.SRC_IN)
        } else {
            view.setColorFilter(-0xdf6926, PorterDuff.Mode.SRC_IN)
        }
    }

    @BindingAdapter("liveViewStatus")
    @JvmStatic
    fun setLiveViewStatus(view: ImageView, isWifiConnected: Boolean) {
        if (isWifiConnected) {
            view.setImageDrawable(ContextCompat.getDrawable(view.context, R.drawable.ic_dpb_homepage_liveview_grey))
        } else {
            view.setImageDrawable(ContextCompat.getDrawable(view.context, R.drawable.ic_dpb_homepage_liveview_lightgrey))
        }
    }
    @BindingAdapter("settingViewStatus")
    @JvmStatic
    fun setSettingViewStatus(view: ImageView, isWifiConnected: Boolean) {
        if (isWifiConnected) {
            view.setImageDrawable(ContextCompat.getDrawable(view.context, R.drawable.ic_dpb_homepage_settings_grey))
            val tintColor = "#4D4D4D".toColorInt()
            view.imageTintList = ColorStateList.valueOf(tintColor)
        } else {
            val tintColor = "#CECED2".toColorInt()
            view.setImageDrawable(ContextCompat.getDrawable(view.context, R.drawable.ic_dpb_homepage_settings_grey))
            view.imageTintList = ColorStateList.valueOf(tintColor)
        }
    }

    @BindingAdapter("browserStatus")
    @JvmStatic
    fun setBrowserStatus(view: ImageView, isWifiConnected: Boolean) {
        if (isWifiConnected) {
            view.setImageDrawable(ContextCompat.getDrawable(view.context, R.drawable.ic_dpb_homepage_browser_grey))
        } else {
            view.setImageDrawable(ContextCompat.getDrawable(view.context, R.drawable.ic_dpb_homepage_browser_lightgrey))
        }
    }

    @BindingAdapter("connectStatus")
    @JvmStatic
    fun setConnectStatus(view: TextView, isWifiConnected: Boolean) {
        if (isWifiConnected) {
            view.setTextColor(Color.parseColor("#4d4d4d"))
        } else {
            view.setTextColor(Color.parseColor("#ceced2"))
        }
    }

    @BindingAdapter("android:checked")
    @JvmStatic
    fun setEnable(switch: SwitchCompat, value: String) {
        switch.isChecked = (value == "true")
    }

    @BindingAdapter("iconSrc")
    @JvmStatic
    fun setIconSrc(view: ImageView, resID: Int) {
        view.setImageDrawable(ContextCompat.getDrawable(view.context, resID))
    }

    @BindingAdapter("selectStatus")
    @JvmStatic
    fun setSelectStatus(imageView: ImageView, isSelected: Boolean) {
        if (isSelected) {
            imageView.setImageDrawable(ContextCompat.getDrawable(imageView.context, R.drawable.ic_backup_allselection_red))
        } else {
            imageView.setImageDrawable(ContextCompat.getDrawable(imageView.context,R.drawable.ic_backup_unselection_gray))
        }
    }

    @BindingAdapter("itemBackground")
    @JvmStatic
    fun itemBackground(view: LinearLayout, isSelected: Boolean) {
        if (isSelected) {
            view.setBackgroundColor(view.resources.getColor(R.color.color_select))
        } else {
            view.setBackgroundColor(view.resources.getColor(R.color.transparent))
        }
    }

    @BindingAdapter(value = ["typeIcon", "isDownload"])
    @JvmStatic
    fun setFileTypeIcon(imageView: ImageView?, fileInfo: FileInfo?, isDownload: Boolean?) {
        try{
            if (isDownload!!) {
                when (fileInfo!!.type) {
                    AppConst.TYPE_DOWNLOAD_VIDEO  -> {
                        imageView!!.setImageDrawable(ContextCompat.getDrawable(imageView.context, R.drawable.ic_label_cameraroll_video))
                        imageView.visibility = View.VISIBLE
                    }
                    AppConst.TYPE_DOWNLOAD_PHOTO  -> {
                        imageView!!.visibility = View.GONE
                    }
                    else -> {
                        imageView!!.setImageDrawable(ContextCompat.getDrawable(imageView.context, R.drawable.ic_label_music))
                        imageView.visibility = View.VISIBLE
                    }
                }
            } else {
                when (fileInfo!!.type) {
                    AppConst.TYPE_VIDEO_NORMAL    -> {
                        imageView!!.setImageDrawable(ContextCompat.getDrawable(imageView.context, R.drawable.ic_label_cameraroll_video))
                        imageView.visibility = View.VISIBLE
                    }
                    AppConst.TYPE_VIDEO_EMR       -> {
                        imageView!!.setImageDrawable(ContextCompat.getDrawable(imageView.context, R.drawable.ic_label_cameraroll_emergency))
                        imageView.visibility = View.VISIBLE
                    }
                    AppConst.TYPE_PHOTO           -> {
                        imageView!!.visibility = View.GONE
                    }
                    else -> {
                        imageView!!.setImageDrawable(ContextCompat.getDrawable(imageView.context, R.drawable.ic_label_music))
                        imageView.visibility = View.VISIBLE
                    }
                }
            }
        }catch (e:Exception){

        }

    }

    @BindingAdapter(value = ["imgSrc", "isDownload"])
    @JvmStatic
    fun setImageResource(imageView: ImageView?, fileInfo: FileInfo?, isDownload: Boolean?) {
        try{
            val defaultDrawable =
                if (isDownload!!) {
                    when (fileInfo!!.type) {
                        AppConst.TYPE_DOWNLOAD_PHOTO    -> ContextCompat.getDrawable(imageView!!.context, R.drawable.ic_filelist_pic_grey)
                        AppConst.TYPE_DOWNLOAD_AUDIO    -> ContextCompat.getDrawable(imageView!!.context, R.drawable.ic_filelist_mp3_grey)
                        else                            -> ContextCompat.getDrawable(imageView!!.context, R.drawable.ic_filelist_video_grey)
                    }
                } else {
                    when (fileInfo!!.type) {
                        AppConst.TYPE_PHOTO             -> ContextCompat.getDrawable(imageView!!.context, R.drawable.ic_filelist_pic_grey)
                        AppConst.TYPE_AUDIO             -> ContextCompat.getDrawable(imageView!!.context, R.drawable.ic_filelist_mp3_grey)
                        else                            -> ContextCompat.getDrawable(imageView!!.context, R.drawable.ic_filelist_video_grey)
                    }
                }
            val path = fileInfo.path
            if (path.endsWith(".avi", ignoreCase = true)) {

                val context = imageView!!.context
                val originalName = File(path).name
                val baseName = originalName.substringBeforeLast(".")
                val convertedFile = File(context.cacheDir, "${baseName}_converted.mp4")

                if (convertedFile.exists()) {
                    Glide.with(context)
                        .setDefaultRequestOptions(
                            RequestOptions()
                                .diskCacheStrategy(DiskCacheStrategy.ALL)
                                .placeholder(defaultDrawable)
                                .centerCrop()
                        )
                        .load(convertedFile.absolutePath)
                        .into(imageView)
                } else {
                    // 尚未轉檔 → 顯示預設圖
                    imageView.setImageDrawable(defaultDrawable)
                }

                return
            }

            if ((isDownload && fileInfo.type == AppConst.TYPE_DOWNLOAD_AUDIO) || fileInfo.type == AppConst.TYPE_AUDIO) {
                imageView!!.setImageDrawable(defaultDrawable)
            } else {
                val url = if (fileInfo.path.contains(getDownloadPath()) || fileInfo.path.contains(AppConst.DIR_DRIVEPROBODY) ||fileInfo.path.contains("DPB10")) {
                    /**Local downloaded files**/
                    fileInfo.uri!!

                }  else {
                    if (fileInfo.type == AppConst.TYPE_PHOTO) {
                        "${fileInfo.path}"
                    } else if (DPBInfo.hasBluetooth) {
                        val command = BleModelCommand.getCommand(Command.GET_FILE_THUMB)
                        "${fileInfo.path}?custom=1&cmd=${command.getCmd}"
                    } else if (DPBInfo.isTypeC) {
                        val command = UsbModelCommand.getCommand(Command.GET_FILE_THUMB)
                        "${fileInfo.path}?custom=1&cmd=${command.getCmd}"
                    }else {
                        val command = WifiModelCommand.getCommand(Command.GET_FILE_THUMB)
                        "${fileInfo.path}?custom=1&cmd=${command.getCmd}"
                    }
                }


                Glide.with(imageView.context)
                    .setDefaultRequestOptions(
                        RequestOptions()
                            .diskCacheStrategy(DiskCacheStrategy.ALL)
                            .placeholder(defaultDrawable)
                            .centerCrop()
                    )
                    .load(url)
                    .into(imageView)
            }
        }catch (e:Exception){
        }
    }

    @BindingAdapter("fileTitle")
    @JvmStatic
    fun setFileTitle(textView: TextView, fileInfo: FileInfo) {
        textView.text = fileInfo.getDisplayName()
    }

    @BindingAdapter("fileTitle")
    @JvmStatic
    fun setFileTitle(textView: TextView, fileName: String) {
        textView.text = FileNameUtils.getDisplayName(fileName)
    }

    @BindingAdapter("dateTime")
    @JvmStatic
    fun setDateTime(textView: TextView, fileInfo: FileInfo) {
        textView.text = fileInfo.getModifiedDateTime()
    }

    private fun getDownloadPath(): String {
        return Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM).path+ AppConst.DIR_DRIVEPROBODY
    }

    @BindingAdapter("dateTime")
    @JvmStatic
    fun setDateTime(textView: TextView, fileName: String) {
        textView.text = FileNameUtils.getModifiedDateTime(fileName)
    }

    @BindingAdapter("playIcon")
    @JvmStatic
    fun setPlayIcon(imageView: ImageView, isPlaying: Boolean) {
        if (isPlaying) {
            imageView.setImageDrawable(ContextCompat.getDrawable(imageView.context, R.drawable.ic_pause))
        } else {
            imageView.setImageDrawable(ContextCompat.getDrawable(imageView.context, R.drawable.ic_play))
        }
    }
}