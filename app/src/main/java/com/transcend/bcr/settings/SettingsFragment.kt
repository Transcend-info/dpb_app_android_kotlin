package com.transcend.bcr.settings

import android.annotation.SuppressLint
import android.app.Dialog
import android.app.ProgressDialog
import android.content.Context
import android.content.pm.ActivityInfo
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.PorterDuff
import android.graphics.RenderEffect
import android.graphics.Shader
import android.graphics.drawable.ColorDrawable
import android.os.Build
import androidx.lifecycle.ViewModelProvider
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.widget.Button
import android.widget.CheckBox
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.NumberPicker
import android.widget.ProgressBar
import android.widget.RelativeLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.widget.SwitchCompat
import androidx.core.content.ContextCompat
import androidx.databinding.ObservableField
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton
import com.transcend.bcr.R
import com.transcend.bcr.command.Command
import com.transcend.bcr.constant.AppConst
import com.transcend.bcr.constant.Model
import com.transcend.bcr.constant.Time
import com.transcend.bcr.data.DateTime
import com.transcend.bcr.home.BaseFragment
import com.transcend.bcr.home.DPBInfo
import com.transcend.bcr.home.MainActivity
import com.transcend.bcr.preference.AppPref
import com.transcend.bcr.settings.dialog.*
import com.transcend.bcr.utils.*
import com.transcend.bcr.view.WifiPasswordDialog
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.text.SimpleDateFormat
import java.util.*
import kotlin.collections.ArrayList
import kotlin.collections.HashMap
import kotlin.collections.mutableSetOf

class SettingsFragment : BaseFragment() {
    private var viewModel: SettingsViewModel? = null
    private var recyclerView: RecyclerView?= null
    private var recyclerViewTimeLapse: RecyclerView?= null
    private var needUpgrade = false
    private val index1440P = 0
    private val index1440P30FPS = 1
    private val index480P = 4
    private val index1080P30FPS = 2
    private var fabMode: ExtendedFloatingActionButton?= null
    private var fabGeneral: ExtendedFloatingActionButton?= null
    private var fabTimelapse: ExtendedFloatingActionButton?= null
    private var overlay: View?= null
    private var layoutTimelapse: LinearLayout?= null
    private var dateValue: TextView?= null
    private var lightValue: TextView?= null



    interface ItemClickListener {
        fun onClick(cmd: String) { }
        fun onSwitch(cmd: String, par: Int) { }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        logScreenView("Settings")
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        viewModel = ViewModelProvider(this).get(SettingsViewModel::class.java)
        val root = inflater.inflate(R.layout.fragment_settings, container, false)
        recyclerView = root.findViewById(R.id.recyclerViewGeneral)
        recyclerViewTimeLapse = root.findViewById(R.id.recyclerViewTimelapse)
        title = context?.resources?.getString(R.string.settings)?: AppConst.EMPTY
        fabMode= root.findViewById(R.id.fabMode)
        fabGeneral= root.findViewById(R.id.fabGeneral)
        fabTimelapse= root.findViewById(R.id.fabTimelapse)
        overlay= root.findViewById(R.id.overlay)
        layoutTimelapse = root.findViewById(R.id.layout_timelapse)
        if(DPBInfo.model== Model.DPB10D){
            fabMode!!.visibility = View.VISIBLE
            setupFab()
        }

        return root
    }
    private var menuExpanded = false
    private var nowMode=0
    private var generalMode=1
    private var timeLapseMode=2


    private fun setupFab() {

        fabMode!!.setOnClickListener {
            overlay!!.visibility = View.VISIBLE
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                overlay?.setRenderEffect(
                    RenderEffect.createBlurEffect(20f, 20f, Shader.TileMode.CLAMP)
                )
            }

            menuExpanded = !menuExpanded
            updateFabModeIcon(nowMode)
            if (menuExpanded) showSubFabs() else hideSubFabs()
        }

        overlay!!.setOnClickListener {
            overlay!!.visibility = View.GONE
            updateFabModeIcon(nowMode)
            hideSubFabs()
        }

        fabGeneral!!.setOnClickListener {
            applyMode(generalMode)
        }

        fabTimelapse!!.setOnClickListener {
            if (AppPref.shouldSkip(requireContext())) {
                applyMode(timeLapseMode)
            } else {
                showModeChangeDialog(requireContext())
            }
        }
    }
    private fun updateFabModeIcon(mode: Int) {
        val icon = if (mode == generalMode)
            R.drawable.ic_browse_video
        else
            R.drawable.ic_tab_timelapse

        fabMode!!.setIconResource(icon)
        fabMode!!.iconTint =
            ColorStateList.valueOf(ContextCompat.getColor(requireContext(), R.color.white))
    }


    private fun updateModeUI(mode: Int) {
        val lightGray = ContextCompat.getColor(requireContext(), R.color.light_gray)
        val primeColor = ContextCompat.getColor(requireContext(), R.color.colorPrimary)

        if (mode == generalMode) {
            recyclerView!!.visibility = View.VISIBLE
            layoutTimelapse!!.visibility = View.GONE
        } else {
            recyclerView!!.visibility = View.GONE
            layoutTimelapse!!.visibility = View.VISIBLE
        }

        fabGeneral!!.apply {
            val selected = (mode == generalMode)
            iconTint = ColorStateList.valueOf(if (selected) primeColor else lightGray)
            setTextColor(if (selected) primeColor else lightGray)
        }

        fabTimelapse!!.apply {
            val selected = (mode == timeLapseMode)
            iconTint = ColorStateList.valueOf(if (selected) primeColor else lightGray)
            setTextColor(if (selected) primeColor else lightGray)
        }

        updateFabModeIcon(mode)
    }

    private fun applyMode(mode: Int) {
        nowMode = mode
        updateModeUI(mode)
        hideSubFabs()
        overlay!!.visibility = View.GONE

        if (mode == generalMode) {
            setTimeLapse(startHour, endHour, selectedChips, 0)
            refreshSettings()
        } else {
            initTimeLapse()
            setUSBSetting(Command.SHAKE_START, 0)
            setUpTimeLapse()
        }
    }

    fun showModeChangeDialog(context: Context) {
        val dialogView = LayoutInflater.from(context).inflate(R.layout.dialog_mode_change, null)
        val checkBox = dialogView.findViewById<CheckBox>(R.id.checkbox_skip)

       MaterialAlertDialogBuilder(context)
            .setTitle(context.getString(R.string.time_lapse_mode))
            .setMessage(context.getString(R.string.time_lapse_hint))
            .setView(dialogView)
            .setPositiveButton(context.getString(R.string.confirm)) { dialog, _ ->
                if (checkBox.isChecked) {
                    AppPref.setSkip(context, true)
                }
                if(nowMode==timeLapseMode){
                    applyMode(generalMode)
                }else{
                    applyMode(timeLapseMode)
                }
                dialog.dismiss()
            }
            .setNegativeButton(context.getString(R.string.cancel)) { dialog, _ ->
                if(nowMode==generalMode){
                    fabMode!!.setIconResource(R.drawable.ic_browse_video)
                }else{
                    fabMode!!.setIconResource(R.drawable.ic_tab_timelapse)
                }
                hideSubFabs()
                dialog.dismiss()
            }
            .show()
    }

    private fun showSubFabs() {
        fabGeneral!!.visibility = View.VISIBLE
        fabTimelapse!!.visibility = View.VISIBLE
        fabTimelapse!!.animate().translationY(-80f).alpha(1f).setDuration(150).start()
        fabGeneral!!.animate().translationY(-140f).alpha(1f).setDuration(150).start()
        fabMode!!.setIconResource(R.drawable.ic_close_page_white)

        val rotationAngle = 90f
        fabMode!!.animate()
            .rotation(rotationAngle)
            .setDuration(200)
            .start()

    }

    private fun hideSubFabs() {
        fabTimelapse!!.animate().translationY(0f).alpha(0f).setDuration(150).withEndAction { fabGeneral!!.visibility = View.GONE }.start()
        fabGeneral!!.animate().translationY(0f).alpha(0f).setDuration(150).withEndAction { fabTimelapse!!.visibility = View.GONE }.start()
        menuExpanded = false
        overlay!!.visibility = View.GONE
        val rotationAngle = 0f
        fabMode!!.animate()
            .rotation(rotationAngle)
            .setDuration(200)
            .start()
    }

    fun initTimeLapse(){
        val schedule = viewModel?.schedule
        val oldStartHour = schedule!!.startHour
        val oldEndHour = schedule!!.endHour
        val weekdays = schedule!!.weekdays
        val index = schedule!!.index
        if(index==0){
            selectedIndex=2
        }
        val selectedChips = mutableSetOf<Int>()
        for (i in 0 until 7) {
            if (weekdays.getOrNull(i) == true) {
                when (i) {
                    0 -> {
                        selectedChips.add(R.id.chip_sun)
                    }
                    1 -> {
                        selectedChips.add(R.id.chip_mon)
                    }
                    2 -> {
                        selectedChips.add(R.id.chip_tue)
                    }
                    3 -> {
                        selectedChips.add(R.id.chip_wed)
                    }
                    4 -> {
                        selectedChips.add(R.id.chip_thu)
                    }
                    5 -> {
                        selectedChips.add(R.id.chip_fri)
                    }
                    6 -> {
                        selectedChips.add(R.id.chip_sat)
                    }
                }
            }
        }
        setTimeLapse(oldStartHour, oldEndHour, selectedChips, selectedIndex)
        recyclerView!!.visibility = View.GONE
        layoutTimelapse!!.visibility = View.VISIBLE
    }
    val TIME_FORMAT_HOUR = "%02d:00"

    var startHour = 0
    var endHour = 0
    var selectedIndex= 0
    val selectedChips = mutableSetOf<Int>()
    @SuppressLint("DefaultLocale", "UseRequireInsteadOfGet")
    fun setUpTimeLapse() {
        val btnStart = requireView().findViewById<Button>(R.id.btn_start_time)
        val btnEnd = requireView().findViewById<Button>(R.id.btn_end_time)
        val chipGroup = requireView().findViewById<ChipGroup>(R.id.chip_group_days)

        val btnLapse = requireView().findViewById<Button>(R.id.btn_time_lapse)
        val allDay = requireView().findViewById<TextView>(R.id.tv_end_time_hint)

        val intervalOptions = listOf(requireContext().resources.getString(R.string.second5), requireContext().resources.getString(R.string.min1),requireContext().resources.getString(R.string.min5), requireContext().resources.getString(R.string.min10), requireContext().resources.getString(R.string.min60))
        val schedule = viewModel?.schedule
        val oldStartHour = schedule!!.startHour
        val oldEndHour = schedule!!.endHour
        val weekdays = schedule!!.weekdays
        val index = schedule!!.index
        val lightLl = requireView().findViewById<LinearLayout>(R.id.light_settings_ll)
        val dateLl = requireView().findViewById<LinearLayout>(R.id.date_settings_ll)
        lightValue = requireView().findViewById<TextView>(R.id.light_settings_value)
        val stampValue = requireView().findViewById<SwitchCompat>(R.id.video_stamp_switch)
        dateValue = requireView().findViewById<TextView>(R.id.date_value)
        val dateFormatOptions = arrayListOf(context?.getString(R.string.y_m_d)+" "+context?.getString(R.string.str24hr), context?.getString(R.string.y_m_d)+" "+context?.getString(R.string.string_am_pm), context?.getString(R.string.m_d_y)+" "+context?.getString(R.string.str24hr), context?.getString(R.string.m_d_y)+" "+context?.getString(R.string.string_am_pm), context?.getString(R.string.d_m_y)+" "+context?.getString(R.string.str24hr), context?.getString(R.string.d_m_y)+" "+context?.getString(R.string.string_am_pm))

        dateValue!!.text = dateFormatOptions[getSettingsValue()[Command.DATE_FORMAT]?.get()!!.toInt()]

        stampValue.isChecked = getSettingsValue()[Command.VIDEO_STAMP]?.get()?.toInt()==1

        stampValue.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked) {
                setUSBSetting(Command.VIDEO_STAMP, 1)
            } else {
                setUSBSetting(Command.VIDEO_STAMP, 0)
            }
        }

        if(getSettingsValue()[Command.LIGHT_FREQUENCY]?.get()?.toInt()==0){
            lightValue!!.text = context?.getString(R.string.str50hz)
        }else{
            lightValue!!.text = context?.getString(R.string.str60hz)
        }
        lightLl.setOnClickListener {
            showLightFrequencyDialog()
        }
        dateLl.setOnClickListener {
            showDateTimeFormatDialog()
        }

        btnStart.text = String.format(TIME_FORMAT_HOUR, oldStartHour)
        startHour = oldStartHour
        btnEnd.text = String.format(TIME_FORMAT_HOUR, oldEndHour)
        endHour = oldEndHour
        selectedIndex = schedule.index
        //  5s       1m 5m 10 60
        //0 5s 15 30 1m 5m 10 60
        var timeText = 0
        when (index) {
            0 -> {
                timeText = 0
            }
            1 -> {
                timeText = 0
            }
            4 -> {
                timeText = 1
            }
            5 -> {
                timeText = 2
            }
            6 -> {
                timeText = 3
            }
            7 -> {
                timeText = 4
            }
        }

        btnLapse.text = intervalOptions[timeText]

        if(startHour >= endHour){
            allDay.visibility = View.VISIBLE
        }else{
            allDay.visibility = View.INVISIBLE
        }
        val allSelectedByDefault = weekdays.isEmpty() || weekdays.all { it == false }

        for (i in 0 until chipGroup.childCount) {
            val chip = chipGroup.getChildAt(i) as Chip

            // 初始化狀態
            if (allSelectedByDefault || weekdays.getOrNull(i) == true) {
                chip.setChipBackgroundColorResource(R.color.teal_200)
                chip.setTextColor(Color.WHITE)
                selectedChips.add(chip.id)
            } else {
                chip.setChipBackgroundColorResource(R.color.clip_gray)
                chip.setTextColor(requireContext().getColor(R.color.clip_text_gray))
            }

            chip.isCheckable = false

            chip.setOnClickListener {
                val selected = selectedChips.contains(chip.id)
                if (selected) {
                    if (selectedChips.size == 1) {
                        Toast.makeText(context, context!!.getString(R.string.week_select), Toast.LENGTH_SHORT).show()
                        return@setOnClickListener
                    }
                    selectedChips.remove(chip.id)
                    chip.setChipBackgroundColorResource(R.color.clip_gray)
                    chip.setTextColor(requireContext().getColor(R.color.clip_text_gray))
                    setTimeLapse(startHour, endHour, selectedChips, selectedIndex)
                } else {
                    selectedChips.add(chip.id)
                    chip.setChipBackgroundColorResource(R.color.teal_200)
                    chip.setTextColor(Color.WHITE)
                    setTimeLapse(startHour, endHour, selectedChips, selectedIndex)
                }
            }
        }

        val showHourPicker: (Button, Boolean) -> Unit = { button, isStart ->
            val picker = NumberPicker(context).apply {
                minValue = 0
                maxValue = 23
                displayedValues = (0..23).map {  String.format(TIME_FORMAT_HOUR, it) }.toTypedArray()
                value = if (isStart) startHour else endHour
            }
            val container = FrameLayout(requireContext()).apply {
                setPadding(48, 24, 48, 24) // 左右各 48px，上下 24px，可依需求調整
                addView(picker)
            }

            AlertDialog.Builder(requireContext())
//                .setTitle(if (isStart)"選擇開始時間" else "選擇結束時間")
                .setView(container)
                .setPositiveButton(context!!.getString(R.string.confirm)) { dialog, _ ->
                    val hour = picker.value
                    if(isStart){
                        startHour = hour
                    }else{
                        endHour = hour
                    }
                    button.text = String.format(TIME_FORMAT_HOUR, hour)
                    if(startHour >= endHour){
                        allDay.visibility = View.VISIBLE
                    }else{
                        allDay.visibility = View.INVISIBLE
                    }
                    setTimeLapse(startHour, endHour, selectedChips, selectedIndex)

                    dialog.dismiss()
                }
                .setNegativeButton(context!!.getString(R.string.cancel), null)
                .show()
        }

        val showTimeLapsePicker: (Button, Boolean) -> Unit = { button, _ ->
            val picker = NumberPicker(context).apply {
                minValue = 0
                maxValue = 4
                displayedValues = intervalOptions.toTypedArray()
                wrapSelectorWheel = false
                value = timeText
            }
            val container = FrameLayout(requireContext()).apply {
                setPadding(48, 24, 48, 24) // 左右各 48px，上下 24px，可依需求調整
                addView(picker)
            }
            AlertDialog.Builder(requireContext())
                .setView(container)
                .setPositiveButton(context!!.getString(R.string.confirm)) { dialog, _ ->
                    selectedIndex = picker.value
                    val selectedText = intervalOptions[selectedIndex]
                    button.text = selectedText
                    //5s 1m 5m 10 60
                    //0 5s 15 30 1m 5m 10 60
                    when (picker.value) {
                        0 -> {
                            selectedIndex = 1
                        }
                        1 -> {
                            selectedIndex = 4
                        }
                        2 -> {
                            selectedIndex = 5
                        }
                        3 -> {
                            selectedIndex = 6
                        }
                        4 -> {
                            selectedIndex = 7
                        }
                    }

                    setTimeLapse(startHour, endHour, selectedChips, selectedIndex)
                    dialog.dismiss()
                }
                .setNegativeButton(context!!.getString(R.string.cancel), null)
                .show()
        }
        btnStart.setOnClickListener { showHourPicker(btnStart, true) }
        btnEnd.setOnClickListener { showHourPicker(btnEnd, false) }
        btnLapse.setOnClickListener { showTimeLapsePicker(btnLapse, false) }

    }

    fun setTimeLapse(startHour: Int,
                       endHour: Int,
                       selectedChips: MutableSet<Int>,
                       index: Int){

        val selectedDays = selectedChips.map {
            when (it) {
                R.id.chip_mon -> 2
                R.id.chip_tue -> 3
                R.id.chip_wed -> 4
                R.id.chip_thu -> 5
                R.id.chip_fri -> 6
                R.id.chip_sat -> 7
                R.id.chip_sun -> 1
                else -> 0
            }
        }.filter { it != 0 }

        val weekdays = List(7) { idx ->
            val dayCode = idx + 1
            selectedDays.contains(dayCode)
        }

        val tl = TimeLapse(
            startHour = startHour,
            endHour = endHour,
            weekdays = weekdays, // 日一二三四五六
            index = index
        )
        val timeLapseInt = timeLapseToInt(tl)
        viewModel?.schedule = tl
        val statusBytes = ByteBuffer.allocate(4)
            .order(ByteOrder.LITTLE_ENDIAN)
            .putInt(timeLapseInt)
            .array()
        setUSBSetting(Command.TIME_LAPSE, statusBytes,index)
        Log.d("ScsiCommandsss","etindex="+index)

    }
    override fun onStopRec() {
        super.onStopRec()
        initSettingItems()
        getSettings()
    }

    override fun onResume() {
        super.onResume()
        observeUIData()
    }

    override fun onPause() {
        super.onPause()
        loadingDialog?.dismiss()
    }

    override fun onStealthModeStatus(status: String) {
        getViewModel()?.onStealthModeStatus(status)
    }

    override fun onMicrophoneStatus(status: String) {
        getViewModel()?.onMicrophoneStatus(status)
    }

    override fun onWifiConnected() {
        super.onWifiConnected()
        if (needUpgrade) {
            gotoFwUpgrade(DPBInfo.model)
            needUpgrade = false
        }
    }

    private fun observeUIData() {
        initDialogs()
        observeLoadingState()
        observeGettingSettingState()
        observeSettingProgress()
        observeInfoDone()
        observeSyncTime()
        observeRefreshUI()
    }
    private var loadingDialog: AlertDialog? = null

    private fun initDialogs() {
        val progressBar = ProgressBar(requireContext()).apply {
            isIndeterminate = true
        }

        loadingDialog = AlertDialog.Builder(requireContext(), R.style.AppAlertDialog)
            .setView(progressBar)
            .setCancelable(false)
            .create()
    }
    private fun observeLoadingState() {
        getViewModel()?.isLoading?.observe(viewLifecycleOwner) { isLoading ->
            if (isLoading) loadingDialog?.show() else loadingDialog?.dismiss()
        }
    }
    private fun observeGettingSettingState() {
        getViewModel()?.isGettingSetting?.observe(viewLifecycleOwner) { isGetting ->
            if (isGetting) loadingDialog?.show() else loadingDialog?.dismiss()
        }
    }
    private fun observeSettingProgress() {
        val settingsCount = DPBInfo.settings.size

        getViewModel()?.settingIndex?.observe(viewLifecycleOwner) { index ->
            val progress = (index.toFloat() / settingsCount * 100).toInt()
            val message = if (progress > 0) {
                "${context?.getString(R.string.msg_please_wait)} $progress%"
            } else {
                context?.getString(R.string.msg_please_wait)
            }
            loadingDialog?.setMessage(message)
        }
    }
    private fun observeInfoDone() {
        getViewModel()?.isGetInfoDone?.observe(viewLifecycleOwner) { done ->
            if (!done) return@observe
            if (handleBufferLimitCase()) return@observe
            if (handleTimeLapseCase()) return@observe

            refreshSettings()
        }
    }
    private fun handleBufferLimitCase(): Boolean {
        val resolutionIndex = getInt(getSettingsValue()[Command.RESOLUTION]?.get())
        val bufferIndex = getInt(getSettingsValue()[Command.BUFFER_LENGTH]?.get())

        val isDPB507X = DPBInfo.model == Model.DPB5071 || DPBInfo.model == Model.DPB5070

        if (!isDPB507X ||
            !DPBInfo.config.hasBufferLengthLimitation ||
            !(resolutionIndex == index1080P30FPS && bufferIndex == 3)
        ) return false

        if (VersionUtils.numberOf(DPBInfo.fwVersion) <= VersionUtils.numberOf("1.2.1")) {
            setNewBleSetting(Command.BUFFER_LENGTH, "0003042")
        }

        refreshSettings()
        return true
    }
    private fun handleTimeLapseCase(): Boolean {
        if (DPBInfo.model != Model.DPB10D) return false
        if (viewModel?.schedule?.index == 0) return false

        applyTimeLapseUI()
        return true
    }
    private fun applyTimeLapseUI() {
        val lightGray = ContextCompat.getColor(requireContext(), R.color.light_gray)
        val primary = ContextCompat.getColor(requireContext(), R.color.colorPrimary)

        recyclerView?.visibility = View.GONE
        layoutTimelapse?.visibility = View.VISIBLE
        setUpTimeLapse()

        fabMode?.apply {
            setIconResource(R.drawable.ic_tab_timelapse)
            iconTint = ColorStateList.valueOf(ContextCompat.getColor(requireContext(), R.color.white))
        }

        hideSubFabs()
        overlay?.visibility = View.GONE

        fabGeneral?.apply {
            iconTint = ColorStateList.valueOf(lightGray)
            setTextColor(lightGray)
        }

        fabTimelapse?.apply {
            iconTint = ColorStateList.valueOf(primary)
            setTextColor(primary)
        }

        nowMode = timeLapseMode
    }
    private fun observeSyncTime() {
        getViewModel()?.isSyncTimeDone?.observe(viewLifecycleOwner) { done ->
            if (done) showSyncTime()
        }
    }
    private fun observeRefreshUI() {
        getViewModel()?.refreshUI?.observe(viewLifecycleOwner) { refresh ->
            if (refresh) refreshSettings()
        }
    }


    private fun initSettingItems() {
        getViewModel()?.initSettingItems()
    }

    private fun getSettings() {
        getViewModel()?.getSettings()
    }

    private fun getSettingList(): ArrayList<SettingItem> {
        return ArrayList(getViewModel()?.settingItems!!)
    }

    private fun getSettingsValue(): HashMap<String, ObservableField<String>> {
        return getViewModel()?.getSettingsValue()?: HashMap()
    }

    private fun adjustSetting(list: ArrayList<SettingItem>) {
        var settingsWifiSSID: SettingItem? = null
        var settingsWifiPass: SettingItem? = null
        var settingsTimeFormat: SettingItem? = null
        var settingsBufferLen: SettingItem? = null
        var settingsVideoLength: SettingItem? = null
        var settingsLoopRec: SettingItem? = null
        list.forEach {
            if (it.id == Command.WIFI_SSID) {
                settingsWifiSSID = it
            } else if (it.id == Command.WIFI_PASSWORD) {
                settingsWifiPass = it
            } else if (it.id == Command.TIME_FORMAT) {
                settingsTimeFormat = it
            } else if (it.id == Command.BUFFER_LENGTH) {
                settingsBufferLen = it
            } else if (it.id == Command.VIDEO_LENGTH) {
                if(DPBInfo.is20Min){
                    settingsVideoLength = it
                }
                if (!DPBInfo.config.supportSetting(DPBInfo.fwVersion, it.id)&&!DPBInfo.name.contains("DPB10")) {
                    settingsVideoLength = it
                }
            } else if (it.id == Command.LOOP_RECORD) {
                if (!DPBInfo.config.supportSetting(DPBInfo.fwVersion, it.id)&&!DPBInfo.name.contains("DPB10")) {
                    settingsLoopRec = it
                }
            }
        }
        if (settingsWifiSSID != null && DPBInfo.hasBluetooth && isWifiConnected() == false) {
            list.remove(settingsWifiSSID)
        }
        if (settingsWifiPass != null) {
            list.remove(settingsWifiPass)
        }
        if (settingsTimeFormat != null) {
            list.remove(settingsTimeFormat)
        }
        if (settingsVideoLength != null) {
            list.remove(settingsVideoLength)
        }
        if (settingsLoopRec != null) {
            list.remove(settingsLoopRec)
        }
        val autoRecord = getSettingValue(Command.AUTO_RECORD)
        if (settingsBufferLen != null && autoRecord == AppConst.AUTO_RECORD_ON) {
            /** Buffer length is hidden when auto record is enabled */
            list.remove(settingsBufferLen)
        }
    }

    private fun refreshSettings() {
        val list = getSettingList().apply { adjustSetting(this) }

        setupRecyclerView()
        setupSettingsAdapter(list)

        if (DPBInfo.model == Model.DPB10D) {
            setupScrollFABBehavior()
        }
    }
    private fun setupRecyclerView() {
        recyclerView?.apply {
            layoutManager = GridLayoutManager(context, 1)
        }
    }
    private fun setupSettingsAdapter(list: List<SettingItem>) {
        recyclerView?.adapter = context?.let { ctx ->
            SettingsAdapter(ctx, list, getSettingsValue(), createItemClickListener())
        }
    }
    private fun createItemClickListener(): ItemClickListener {
        return object : ItemClickListener {

            override fun onClick(id: String) = handleItemClick(id)

            override fun onSwitch(id: String, par: Int) = handleSwitch(id, par)
        }
    }
    private fun handleItemClick(id: String) {
        when (id) {
            Command.RESOLUTION       -> handleResolutionClick()
            Command.VIDEO_LENGTH     -> showVideoLengthDialog()
            Command.LIGHT_FREQUENCY  -> showLightFrequencyDialog()
            Command.AUTO_RECORD      -> showRecordModeDialog()
            Command.AUTO_TRIGGER     -> showAutoTriggerDialog()
            Command.BUFFER_LENGTH    -> showBufferLengthDialog()
            Command.VIDEO_LABEL      -> showVideoLabelDialog()
            Command.DATE_FORMAT      -> showDateTimeFormatDialog()
            Command.WIFI_BAND        -> showWifiBandDialog()
            Command.WIFI_SSID        -> showWifiDialog()
            Command.AUTO_IR          -> showAutoIRDialog()
            Command.TIME_SYNC        -> syncTime()
            Command.RESET            -> reset()
            Command.FIRMWARE_VERSION -> checkFwUpgrade()
        }
    }
    private fun handleResolutionClick() {
        if (isBle507x()) showDialog()
        else showResolutionDialog()
    }
    private fun handleSwitch(id: String, par: Int) {
        when (id) {
            Command.MICROPHONE       -> applySwitchSetting(id, par, "000305$par")
            Command.LOOP_RECORD      -> applySwitchSetting(id, par, "000302$par")
            Command.VIDEO_STAMP      -> applySwitchSetting(id, par, "000308$par")
            Command.WATERMARK        -> applySwitchSetting(id, par, "00030C$par")
            Command.BUZZER           -> setUSBIfDPB10(id, par)
            Command.EIS              -> handleEisSwitch(par)
            Command.STEALTH_MODE     -> applySwitchSetting(id, par, "000306$par")
            Command.LED_INDICATOR    -> setUSBIfDPB10(id, par)
            Command.SHAKE_START      -> handleShakeStartSwitch(par)
        }
    }
    private fun setUSBIfDPB10(cmd: String, par: Int) {
        if (isDPB10()) {
            setUSBSetting(cmd, par)
        }
    }
    private fun applySwitchSetting(cmd: String, par: Int, bleValue: String) {
        when {
            isDPB10() -> setUSBSetting(cmd, par)
            isBle507x() -> setNewBleSetting(cmd, bleValue)
            else -> setSetting(cmd, par.toString())
        }
    }
    private fun handleEisSwitch(par: Int) {
        when {
            isBle507x() -> setNewBleSetting(Command.EIS, "000313$par")
            isDPB10() -> {
                if (DPBInfo.model == Model.DPB10D) {
                    setUSBSetting(Command.SHAKE_START, 0)
                }
                setUSBSetting(Command.EIS, par)
            }
            else -> setSetting(Command.EIS, par.toString())
        }
    }
    private fun handleShakeStartSwitch(par: Int) {
        setUSBSetting(Command.SHAKE_START, par)
        setUSBSetting(Command.EIS, 0)
    }
    private fun isDPB10() = DPBInfo.name.contains("DPB10")
    private fun isBle507x() = DPBInfo.model == Model.DPB5071 || DPBInfo.model == Model.DPB5070
    private fun setupScrollFABBehavior() {
        recyclerView?.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrollStateChanged(rv: RecyclerView, newState: Int) {
                super.onScrollStateChanged(rv, newState)

                when (newState) {
                    RecyclerView.SCROLL_STATE_DRAGGING,
                    RecyclerView.SCROLL_STATE_SETTLING -> hideFAB()
                    RecyclerView.SCROLL_STATE_IDLE -> showFAB()
                }
            }
        })
    }

    private fun hideFAB() {
        fabMode?.animate()
            ?.scaleX(0f)
            ?.scaleY(0f)
            ?.alpha(0f)
            ?.setDuration(150)
            ?.withEndAction { fabMode?.visibility = View.INVISIBLE }
            ?.start()
    }

    private fun showFAB() {
        fabMode?.visibility = View.VISIBLE
        fabMode?.animate()
            ?.scaleX(1f)
            ?.scaleY(1f)
            ?.alpha(1f)
            ?.setDuration(150)
            ?.start()
    }


    private fun showDialog() {
        val support = viewModel?.isSupportModeChange()

        val optionsResolution = getInt(getSettingValue(Command.RESOLUTION))
        val optionsEis = getInt(getSettingValue(Command.EIS))
        val optionAuto = getInt(getSettingValue(Command.AUTO_MODE))
        val optionPower = getInt(getSettingValue(Command.POWER_SAVING_MODE))

        val dialog = Dialog(activity as MainActivity,R.style.AppAlertDialog)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.setCancelable(false)
        dialog.setContentView(R.layout.new_dialog)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))

        val resolution1: RelativeLayout = dialog.findViewById(R.id.resolution1)
        val resolution2: RelativeLayout = dialog.findViewById(R.id.resolution2)
        val resolution3: RelativeLayout = dialog.findViewById(R.id.resolution3)
        val resolution4: RelativeLayout = dialog.findViewById(R.id.resolution4)
        val resolution3_1: RelativeLayout = dialog.findViewById(R.id.resolution3_1)
        val resolution4_1: RelativeLayout = dialog.findViewById(R.id.resolution4_1)
        val resolution1Tv: TextView = dialog.findViewById(R.id.resolution1_tv)
        val resolution2Tv: TextView = dialog.findViewById(R.id.resolution2_tv)
        val resolution3Tv: TextView = dialog.findViewById(R.id.resolution3_tv)
        val resolution4Tv: TextView = dialog.findViewById(R.id.resolution4_tv)
        val resolution3_1Tv: TextView = dialog.findViewById(R.id.resolution3_1_tv)
        val resolution4_1Tv: TextView = dialog.findViewById(R.id.resolution4_1_tv)
        val eis: SwitchCompat = dialog.findViewById(R.id.settingsSwitch)
        val eisTv: TextView = dialog.findViewById(R.id.settings_name)
        val eisIv: ImageView = dialog.findViewById(R.id.eis_iv)
        val auto: SwitchCompat = dialog.findViewById(R.id.auto_Switch)
        val autoTv: TextView = dialog.findViewById(R.id.auto_name)
        val autoIv: ImageView = dialog.findViewById(R.id.auto_iv)
        val autoLl: LinearLayout = dialog.findViewById(R.id.autoLl)
        val autoNote: TextView = dialog.findViewById(R.id.auto_note)
        val autoNote2: TextView = dialog.findViewById(R.id.auto_note2)
        var selectState = optionsResolution
        val nightModeFlags = requireContext().resources.configuration.uiMode and
                Configuration.UI_MODE_NIGHT_MASK

        eisIv.setColorFilter(ContextCompat.getColor(requireContext(), R.color.dialogPrimaryColor), PorterDuff.Mode.SRC_ATOP)
        autoIv.setColorFilter(ContextCompat.getColor(requireContext(), R.color.dialogPrimaryColor), PorterDuff.Mode.SRC_ATOP)

        if(!support!!){
            resolution3_1.visibility = View.GONE
            resolution4_1.visibility = View.GONE
            autoLl.visibility = View.GONE
            autoNote.visibility = View.GONE
            autoNote2.visibility = View.GONE
        }

        when (optionsResolution) {
            0->{
                if(nightModeFlags == Configuration.UI_MODE_NIGHT_YES){
                    resolution1.setBackgroundColor(Color.parseColor("#FFFFFF"))
                    resolution1Tv.setTextColor(Color.parseColor("#000000"))
                }else{
                    resolution1.setBackgroundColor(Color.parseColor("#DDDDDD"))
                }
                eisTv.setTextColor(Color.parseColor("#4db8b8b8"))
                eisIv.setAlpha(60)
                eis.isChecked = false
                eis.isClickable = false
                auto.isChecked = false
                auto.isClickable = false
                autoTv.setTextColor(Color.parseColor("#4db8b8b8"))
                autoIv.setAlpha(60)
            }
            1->{
                if(nightModeFlags == Configuration.UI_MODE_NIGHT_YES){
                    resolution2.setBackgroundColor(Color.parseColor("#FFFFFF"))
                    resolution2Tv.setTextColor(Color.parseColor("#000000"))
                }else{
                    resolution2.setBackgroundColor(Color.parseColor("#DDDDDD"))
                }
                if(optionAuto==1){
                    auto.isChecked = true
                    resolution1Tv.setTextColor(Color.parseColor("#4db8b8b8"))
                    resolution3Tv.setTextColor(Color.parseColor("#4db8b8b8"))
                    resolution4Tv.setTextColor(Color.parseColor("#4db8b8b8"))
                    resolution3_1Tv.setTextColor(Color.parseColor("#4db8b8b8"))
                    resolution4_1Tv.setTextColor(Color.parseColor("#4db8b8b8"))
                    if(nightModeFlags == Configuration.UI_MODE_NIGHT_YES){
                        autoTv.setTextColor(Color.parseColor("#FFFFFF"))
                    }else{
                        autoTv.setTextColor(Color.parseColor("#000000"))
                    }
                    eisIv.setAlpha(60)
                    eis.isChecked = false
                    eis.isClickable = false
                }
                auto.isClickable = true
//                autoIv.setAlpha(225)
            }
            2->{
                if(optionPower==1){
                    if(nightModeFlags == Configuration.UI_MODE_NIGHT_YES){
                        resolution3_1.setBackgroundColor(Color.parseColor("#FFFFFF"))
                        resolution3_1Tv.setTextColor(Color.parseColor("#000000"))
                    }else{
                        resolution3_1.setBackgroundColor(Color.parseColor("#DDDDDD"))
                    }
                    eisTv.setTextColor(Color.parseColor("#4db8b8b8"))
                    eisIv.setAlpha(60)
                    eis.isChecked = false
                    eis.isClickable = false
                    auto.isChecked = false
                    auto.isClickable = false
                    autoTv.setTextColor(Color.parseColor("#4db8b8b8"))
                    autoIv.setAlpha(60)
                    selectState = 4
                }else{
                    if(nightModeFlags == Configuration.UI_MODE_NIGHT_YES){
                        resolution3.setBackgroundColor(Color.parseColor("#FFFFFF"))
                        resolution3Tv.setTextColor(Color.parseColor("#000000"))
                    }else{
                        resolution3.setBackgroundColor(Color.parseColor("#DDDDDD"))
                        auto.isChecked = false
                        auto.isClickable = false
                        autoTv.setTextColor(Color.parseColor("#4db8b8b8"))
                        autoIv.setAlpha(60)
                    }
                }

            }
            3->{
                if(optionPower==1){
                    if(nightModeFlags == Configuration.UI_MODE_NIGHT_YES){
                        resolution4_1.setBackgroundColor(Color.parseColor("#FFFFFF"))
                        resolution4_1Tv.setTextColor(Color.parseColor("#000000"))
                    }else{
                        resolution4_1.setBackgroundColor(Color.parseColor("#DDDDDD"))
                    }
                    auto.isChecked = false
                    auto.isClickable = false
                    autoTv.setTextColor(Color.parseColor("#4db8b8b8"))
                    autoIv.setAlpha(60)
                    eisTv.setTextColor(Color.parseColor("#4db8b8b8"))
                    eisIv.setAlpha(60)
                    eis.isChecked = false
                    eis.isClickable = false
                    selectState = 5
                }else{
                    if(nightModeFlags == Configuration.UI_MODE_NIGHT_YES){
                        resolution4.setBackgroundColor(Color.parseColor("#FFFFFF"))
                        resolution4Tv.setTextColor(Color.parseColor("#000000"))
                    }else{
                        resolution4.setBackgroundColor(Color.parseColor("#DDDDDD"))
                    }
                    eisTv.setTextColor(Color.parseColor("#4db8b8b8"))
                    eisIv.setAlpha(60)
                    eis.isChecked = false
                    eis.isClickable = false
                    auto.isChecked = false
                    auto.isClickable = false
                    autoTv.setTextColor(Color.parseColor("#4db8b8b8"))
                    autoIv.setAlpha(60)
                }
            }
        }

        when (optionsEis) {
            0->{
                eis.isChecked = false
            }
            1->{
                resolution1Tv.setTextColor(Color.parseColor("#4db8b8b8"))
                resolution4Tv.setTextColor(Color.parseColor("#4db8b8b8"))
                resolution3_1Tv.setTextColor(Color.parseColor("#4db8b8b8"))
                resolution4_1Tv.setTextColor(Color.parseColor("#4db8b8b8"))
                auto.isChecked = false
                auto.isClickable = false
                autoTv.setTextColor(Color.parseColor("#4db8b8b8"))
                autoIv.setAlpha(60)
                eis.isChecked = true
            }
        }

        //1440P 60FPS
        resolution1.setOnClickListener {
            selectState = 0
            eisTv.setTextColor(Color.parseColor("#4db8b8b8"))
            eisIv.setAlpha(60)
            eis.isChecked = false
            eis.isClickable = false
            auto.isChecked = false
            auto.isClickable = false
            autoTv.setTextColor(Color.parseColor("#4db8b8b8"))
            autoIv.setAlpha(60)
            if(nightModeFlags == Configuration.UI_MODE_NIGHT_YES){
                resolution1.setBackgroundColor(Color.parseColor("#FFFFFF"))
                resolution2.setBackgroundColor(Color.parseColor("#424242"))
                resolution3.setBackgroundColor(Color.parseColor("#424242"))
                resolution4.setBackgroundColor(Color.parseColor("#424242"))
                resolution1Tv.setTextColor(Color.parseColor("#000000"))
                resolution2Tv.setTextColor(Color.parseColor("#FFFFFFFF"))
                resolution3Tv.setTextColor(Color.parseColor("#FFFFFFFF"))
                resolution4Tv.setTextColor(Color.parseColor("#FFFFFFFF"))
            }else{
                resolution1.setBackgroundColor(Color.parseColor("#DDDDDD"))
                resolution2.setBackgroundColor(Color.parseColor("#FFFFFF"))
                resolution3.setBackgroundColor(Color.parseColor("#FFFFFF"))
                resolution4.setBackgroundColor(Color.parseColor("#FFFFFF"))
                resolution3_1.setBackgroundColor(Color.parseColor("#FFFFFF"))
                resolution4_1.setBackgroundColor(Color.parseColor("#FFFFFF"))
            }


        }
        //1440P 30FPS auto can
        resolution2.setOnClickListener {
            selectState = 1
            eisIv.setAlpha(225)
            eis.isClickable = true
            if(eis.isChecked){
                auto.isChecked = false
                auto.isClickable = false
                autoTv.setTextColor(Color.parseColor("#4db8b8b8"))
                autoIv.setAlpha(60)
            }else{
                auto.isChecked = false
                auto.isClickable = true
                autoIv.setAlpha(225)
                if(nightModeFlags == Configuration.UI_MODE_NIGHT_YES){
                    autoTv.setTextColor(Color.parseColor("#FFFFFFFF"))
                }else{
                    autoTv.setTextColor(Color.parseColor("#000000"))
                }
            }


            if(nightModeFlags == Configuration.UI_MODE_NIGHT_YES){
                resolution2.setBackgroundColor(Color.parseColor("#FFFFFF"))
                resolution3.setBackgroundColor(Color.parseColor("#424242"))
                resolution2Tv.setTextColor(Color.parseColor("#000000"))
                resolution3Tv.setTextColor(Color.parseColor("#FFFFFFFF"))
                eisTv.setTextColor(Color.parseColor("#FFFFFFFF"))
                autoTv.setTextColor(Color.parseColor("#FFFFFFFF"))
                if(!eis.isChecked){
                    resolution1.setBackgroundColor(Color.parseColor("#424242"))
                    resolution4.setBackgroundColor(Color.parseColor("#424242"))
                    resolution1Tv.setTextColor(Color.parseColor("#FFFFFFFF"))
                    resolution4Tv.setTextColor(Color.parseColor("#FFFFFFFF"))
                    resolution3_1.setBackgroundColor(Color.parseColor("#424242"))
                    resolution4_1.setBackgroundColor(Color.parseColor("#424242"))
                    resolution3_1Tv.setTextColor(Color.parseColor("#FFFFFFFF"))
                    resolution4_1Tv.setTextColor(Color.parseColor("#FFFFFFFF"))
                }
            }else{
                resolution1.setBackgroundColor(Color.parseColor("#FFFFFF"))
                resolution2.setBackgroundColor(Color.parseColor("#DDDDDD"))
                resolution3.setBackgroundColor(Color.parseColor("#FFFFFF"))
                resolution4.setBackgroundColor(Color.parseColor("#FFFFFF"))
                resolution3_1.setBackgroundColor(Color.parseColor("#FFFFFF"))
                resolution4_1.setBackgroundColor(Color.parseColor("#FFFFFF"))
                eisTv.setTextColor(Color.parseColor("#000000"))
            }

        }
        //1080P 30FPS
        resolution3.setOnClickListener {
            eisIv.setAlpha(225)
            eis.isClickable = true
            selectState = 2
            auto.isChecked = false
            auto.isClickable = false
            autoTv.setTextColor(Color.parseColor("#4db8b8b8"))
            autoIv.setAlpha(60)
            if(nightModeFlags == Configuration.UI_MODE_NIGHT_YES){
                resolution2.setBackgroundColor(Color.parseColor("#424242"))
                resolution3.setBackgroundColor(Color.parseColor("#FFFFFF"))
                resolution2Tv.setTextColor(Color.parseColor("#FFFFFFFF"))
                resolution3Tv.setTextColor(Color.parseColor("#000000"))
                eisTv.setTextColor(Color.parseColor("#FFFFFFFF"))
                if(!eis.isChecked){
                    resolution1.setBackgroundColor(Color.parseColor("#424242"))
                    resolution4.setBackgroundColor(Color.parseColor("#424242"))
                    resolution3_1.setBackgroundColor(Color.parseColor("#424242"))
                    resolution4_1.setBackgroundColor(Color.parseColor("#424242"))
                    resolution1Tv.setTextColor(Color.parseColor("#FFFFFFFF"))
                    resolution4Tv.setTextColor(Color.parseColor("#FFFFFFFF"))
                    resolution3_1Tv.setTextColor(Color.parseColor("#FFFFFFFF"))
                    resolution4_1Tv.setTextColor(Color.parseColor("#FFFFFFFF"))
                }
            }else{
                resolution1.setBackgroundColor(Color.parseColor("#FFFFFF"))
                resolution2.setBackgroundColor(Color.parseColor("#FFFFFF"))
                resolution3.setBackgroundColor(Color.parseColor("#DDDDDD"))
                resolution4.setBackgroundColor(Color.parseColor("#FFFFFF"))
                resolution3_1.setBackgroundColor(Color.parseColor("#FFFFFF"))
                resolution4_1.setBackgroundColor(Color.parseColor("#FFFFFF"))
                eisTv.setTextColor(Color.parseColor("#000000"))
            }

        }

        //1080P 30FPS pow
        resolution3_1.setOnClickListener {
            selectState = 4
            eisTv.setTextColor(Color.parseColor("#4db8b8b8"))
            eisIv.setAlpha(60)
            eis.isChecked = false
            eis.isClickable = false
            autoTv.setTextColor(Color.parseColor("#4db8b8b8"))
            autoIv.setAlpha(60)
            auto.isClickable = false
            auto.isChecked = false
            if(nightModeFlags == Configuration.UI_MODE_NIGHT_YES){
                resolution1.setBackgroundColor(Color.parseColor("#424242"))
                resolution2.setBackgroundColor(Color.parseColor("#424242"))
                resolution3.setBackgroundColor(Color.parseColor("#424242"))
                resolution4.setBackgroundColor(Color.parseColor("#424242"))
                resolution4_1.setBackgroundColor(Color.parseColor("#424242"))

                resolution3_1.setBackgroundColor(Color.parseColor("#FFFFFF"))
                resolution3_1Tv.setTextColor(Color.parseColor("#000000"))

                resolution1Tv.setTextColor(Color.parseColor("#FFFFFFFF"))
                resolution2Tv.setTextColor(Color.parseColor("#FFFFFFFF"))
                resolution3Tv.setTextColor(Color.parseColor("#FFFFFFFF"))
                resolution4Tv.setTextColor(Color.parseColor("#FFFFFFFF"))
                resolution4_1Tv.setTextColor(Color.parseColor("#FFFFFFFF"))
//                eisTv.setTextColor(Color.parseColor("#FFFFFFFF"))
                if(!eis.isChecked){
                    resolution1.setBackgroundColor(Color.parseColor("#424242"))
                    resolution4.setBackgroundColor(Color.parseColor("#424242"))
                    resolution4_1.setBackgroundColor(Color.parseColor("#424242"))
                    resolution1Tv.setTextColor(Color.parseColor("#FFFFFFFF"))
                    resolution4Tv.setTextColor(Color.parseColor("#FFFFFFFF"))
                    resolution4_1Tv.setTextColor(Color.parseColor("#FFFFFFFF"))
                }
            }else{
                resolution1.setBackgroundColor(Color.parseColor("#FFFFFF"))
                resolution2.setBackgroundColor(Color.parseColor("#FFFFFF"))
                resolution3.setBackgroundColor(Color.parseColor("#FFFFFF"))
                resolution3_1.setBackgroundColor(Color.parseColor("#DDDDDD"))
                resolution4.setBackgroundColor(Color.parseColor("#FFFFFF"))
                resolution4_1.setBackgroundColor(Color.parseColor("#FFFFFF"))
            }
        }

        //720P 30FPS
        resolution4.setOnClickListener {
            selectState = 3
            eisTv.setTextColor(Color.parseColor("#4db8b8b8"))
            eisIv.setAlpha(60)
            eis.isChecked = false
            eis.isClickable = false
            auto.isClickable = false
            auto.isChecked = false
            autoTv.setTextColor(Color.parseColor("#4db8b8b8"))
            autoIv.setAlpha(60)
            if(nightModeFlags == Configuration.UI_MODE_NIGHT_YES){
                resolution1.setBackgroundColor(Color.parseColor("#424242"))
                resolution2.setBackgroundColor(Color.parseColor("#424242"))
                resolution3.setBackgroundColor(Color.parseColor("#424242"))
                resolution4.setBackgroundColor(Color.parseColor("#FFFFFF"))
                resolution1Tv.setTextColor(Color.parseColor("#FFFFFFFF"))
                resolution2Tv.setTextColor(Color.parseColor("#FFFFFFFF"))
                resolution3Tv.setTextColor(Color.parseColor("#FFFFFFFF"))
                resolution4Tv.setTextColor(Color.parseColor("#000000"))

                resolution3_1.setBackgroundColor(Color.parseColor("#424242"))
                resolution4_1.setBackgroundColor(Color.parseColor("#424242"))
                resolution3_1Tv.setTextColor(Color.parseColor("#FFFFFFFF"))
                resolution4_1Tv.setTextColor(Color.parseColor("#FFFFFFFF"))
            }else{
                resolution1.setBackgroundColor(Color.parseColor("#FFFFFF"))
                resolution2.setBackgroundColor(Color.parseColor("#FFFFFF"))
                resolution3.setBackgroundColor(Color.parseColor("#FFFFFF"))
                resolution4.setBackgroundColor(Color.parseColor("#DDDDDD"))
                resolution3_1.setBackgroundColor(Color.parseColor("#FFFFFF"))
                resolution4_1.setBackgroundColor(Color.parseColor("#FFFFFF"))
            }

        }

        //720P 30FPS pow
        resolution4_1.setOnClickListener {
            selectState = 5
            eisTv.setTextColor(Color.parseColor("#4db8b8b8"))
            eisIv.setAlpha(60)
            eis.isChecked = false
            eis.isClickable = false
            autoTv.setTextColor(Color.parseColor("#4db8b8b8"))
            autoIv.setAlpha(60)
            auto.isClickable = false
            auto.isChecked = false
            if(nightModeFlags == Configuration.UI_MODE_NIGHT_YES){
                resolution1.setBackgroundColor(Color.parseColor("#424242"))
                resolution2.setBackgroundColor(Color.parseColor("#424242"))
                resolution3.setBackgroundColor(Color.parseColor("#424242"))
                resolution3_1.setBackgroundColor(Color.parseColor("#424242"))
                resolution4.setBackgroundColor(Color.parseColor("#424242"))
                resolution4_1.setBackgroundColor(Color.parseColor("#FFFFFF"))
                resolution1Tv.setTextColor(Color.parseColor("#FFFFFFFF"))
                resolution2Tv.setTextColor(Color.parseColor("#FFFFFFFF"))
                resolution3Tv.setTextColor(Color.parseColor("#FFFFFFFF"))
                resolution3_1Tv.setTextColor(Color.parseColor("#FFFFFFFF"))
                resolution4Tv.setTextColor(Color.parseColor("#FFFFFFFF"))
                resolution4_1Tv.setTextColor(Color.parseColor("#000000"))
            }else{
                resolution1.setBackgroundColor(Color.parseColor("#FFFFFF"))
                resolution2.setBackgroundColor(Color.parseColor("#FFFFFF"))
                resolution3.setBackgroundColor(Color.parseColor("#FFFFFF"))
                resolution3_1.setBackgroundColor(Color.parseColor("#FFFFFF"))
                resolution4.setBackgroundColor(Color.parseColor("#FFFFFF"))
                resolution4_1.setBackgroundColor(Color.parseColor("#DDDDDD"))

            }


        }

        auto.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked){
                if(nightModeFlags == Configuration.UI_MODE_NIGHT_YES){
                    resolution1Tv.setTextColor(Color.parseColor("#4db8b8b8"))
                    resolution4Tv.setTextColor(Color.parseColor("#4db8b8b8"))
                    resolution3Tv.setTextColor(Color.parseColor("#4db8b8b8"))
                    resolution3_1Tv.setTextColor(Color.parseColor("#4db8b8b8"))
                    resolution4_1Tv.setTextColor(Color.parseColor("#4db8b8b8"))
                }else{
                    resolution1Tv.setTextColor(Color.parseColor("#4db8b8b8"))
                    resolution2Tv.setTextColor(Color.parseColor("#000000"))
                    resolution3Tv.setTextColor(Color.parseColor("#4db8b8b8"))
                    resolution4Tv.setTextColor(Color.parseColor("#4db8b8b8"))
                    resolution3_1Tv.setTextColor(Color.parseColor("#4db8b8b8"))
                    resolution4_1Tv.setTextColor(Color.parseColor("#4db8b8b8"))
                }
                eisTv.setTextColor(Color.parseColor("#4db8b8b8"))
                eisIv.setAlpha(60)
                eis.isChecked = false
                eis.isClickable = false
                autoIv.setAlpha(225)
            }else{
                if(nightModeFlags == Configuration.UI_MODE_NIGHT_YES){
                    resolution1Tv.setTextColor(Color.parseColor("#FFFFFFFF"))
                    resolution4Tv.setTextColor(Color.parseColor("#FFFFFFFF"))
                    resolution3Tv.setTextColor(Color.parseColor("#FFFFFFFF"))
                    resolution3_1Tv.setTextColor(Color.parseColor("#FFFFFFFF"))
                    resolution4_1Tv.setTextColor(Color.parseColor("#FFFFFFFF"))
                  if(selectState==1||selectState==2){
                      eisTv.setTextColor(Color.parseColor("#FFFFFFFF"))
                      eisIv.setAlpha(225)
                      eis.isClickable = true
                  }
                }else{
                    resolution1Tv.setTextColor(Color.parseColor("#000000"))
                    resolution2Tv.setTextColor(Color.parseColor("#000000"))
                    resolution3Tv.setTextColor(Color.parseColor("#000000"))
                    resolution4Tv.setTextColor(Color.parseColor("#000000"))
                    resolution3_1Tv.setTextColor(Color.parseColor("#000000"))
                    resolution4_1Tv.setTextColor(Color.parseColor("#000000"))
                    if(selectState==1||selectState==2){
                        eisTv.setTextColor(Color.parseColor("#000000"))
                        eisIv.setAlpha(225)
                        eis.isClickable = true
                    }
                }
            }
        }

        eis.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked){
                if(nightModeFlags == Configuration.UI_MODE_NIGHT_YES){
                    resolution1Tv.setTextColor(Color.parseColor("#4db8b8b8"))
                    resolution4Tv.setTextColor(Color.parseColor("#4db8b8b8"))
                    resolution3_1Tv.setTextColor(Color.parseColor("#4db8b8b8"))
                    resolution4_1Tv.setTextColor(Color.parseColor("#4db8b8b8"))
                }else{
                    resolution1Tv.setTextColor(Color.parseColor("#4db8b8b8"))
                    resolution2Tv.setTextColor(Color.parseColor("#000000"))
                    resolution3Tv.setTextColor(Color.parseColor("#000000"))
                    resolution4Tv.setTextColor(Color.parseColor("#4db8b8b8"))
                    resolution3_1Tv.setTextColor(Color.parseColor("#4db8b8b8"))
                    resolution4_1Tv.setTextColor(Color.parseColor("#4db8b8b8"))
                }
                autoTv.setTextColor(Color.parseColor("#4db8b8b8"))
                autoIv.setAlpha(60)
                auto.isClickable = false
                auto.isChecked = false
            }else{
                if(selectState==1){
                    auto.isChecked = false
                    auto.isClickable = true
                    if(nightModeFlags == Configuration.UI_MODE_NIGHT_YES){
                        autoTv.setTextColor(Color.parseColor("#FFFFFFFF"))
                    }else{
                        autoTv.setTextColor(Color.parseColor("#000000"))
                        autoIv.setAlpha(225)
                    }
                }
                if(nightModeFlags == Configuration.UI_MODE_NIGHT_YES){
                    resolution1Tv.setTextColor(Color.parseColor("#FFFFFFFF"))
                    resolution4Tv.setTextColor(Color.parseColor("#FFFFFFFF"))
                    resolution3_1Tv.setTextColor(Color.parseColor("#FFFFFFFF"))
                    resolution4_1Tv.setTextColor(Color.parseColor("#FFFFFFFF"))
                }else{
                    resolution1Tv.setTextColor(Color.parseColor("#000000"))
                    resolution4Tv.setTextColor(Color.parseColor("#000000"))
                    resolution3_1Tv.setTextColor(Color.parseColor("#000000"))
                    resolution4_1Tv.setTextColor(Color.parseColor("#000000"))
                }
            }
        }

        val yesBtn: TextView = dialog.findViewById(R.id.ok)
        yesBtn.setOnClickListener {
            val eisState = if(eis.isChecked) 1 else 0
            val autoState = if(auto.isChecked) 1 else 0
            if(selectState==4||selectState==5){
                if(optionAuto==1){
                    setResolutionBleSetting(Command.AUTO_MODE, "0003140","0003140",true)
                }
                    Handler(Looper.getMainLooper()).postDelayed({
                        setResolutionBleSetting(Command.EIS, "0003130", "0003130",true)
                        Handler(Looper.getMainLooper()).postDelayed({
                            if(selectState==4){
                                setResolutionBleSetting(Command.RESOLUTION, "0003012", "0003012",true)
                            }else{
                                setResolutionBleSetting(Command.RESOLUTION, "0003013", "0003013",true)
                            }
                            Handler(Looper.getMainLooper()).postDelayed({
                                setResolutionBleSetting(Command.POWER_SAVING_MODE, "0003151", "0003151",false)
                            }, Time.DELAY_WAIT_NEXT_FRAGMENT_SHOW)
                        }, Time.DELAY_WAIT_NEXT_FRAGMENT_SHOW)

                    }, Time.DELAY_WAIT_NEXT_FRAGMENT_SHOW)
            }else if(autoState==1){
                if(optionPower==1){
                    setResolutionBleSetting(Command.POWER_SAVING_MODE, "0003150", "0003150",true)
                }
                Handler(Looper.getMainLooper()).postDelayed({
                    setResolutionBleSetting(Command.RESOLUTION, "0003011", "0003011",true)
                    Handler(Looper.getMainLooper()).postDelayed({
                        setResolutionBleSetting(Command.EIS, "0003130", "0003130",true)
                        Handler(Looper.getMainLooper()).postDelayed({
                            setResolutionBleSetting(Command.AUTO_MODE, "0003141", "0003141",false)
                        }, Time.DELAY_WAIT_NEXT_FRAGMENT_SHOW)

                    }, Time.DELAY_WAIT_NEXT_FRAGMENT_SHOW)

                }, Time.DELAY_WAIT_NEXT_FRAGMENT_SHOW)
            }else{
                if(optionAuto==1){
                    setResolutionBleSetting(Command.AUTO_MODE, "0003140", "0003140",true)
                }
                if(optionPower==1){
                    setResolutionBleSetting(Command.POWER_SAVING_MODE, "0003150", "0003150",true)
                }
                Handler(Looper.getMainLooper()).postDelayed({
                    setResolutionBleSetting(Command.RESOLUTION, "000301$selectState", "000301$selectState",true)
                    Handler(Looper.getMainLooper()).postDelayed({
                        setResolutionBleSetting(Command.EIS, "000313$eisState", "000313$eisState",false)
                    }, Time.DELAY_WAIT_NEXT_FRAGMENT_SHOW)
                }, Time.DELAY_WAIT_NEXT_FRAGMENT_SHOW)
            }

            //writeFa99("000205",true) writeFa99("000204",true)
            dialog.dismiss()
        }

        val noBtn: TextView = dialog.findViewById(R.id.cancel)
        noBtn.setOnClickListener {
            dialog.dismiss()
        }

        dialog.show()
    }

    fun showResolutionDialog() {
        val options = ArrayList(getOptions(Command.RESOLUTION))
        if (DPBInfo.config.is720P60FPSHidden) {
            options?.remove("720P/60FPS")
        }
        if (context != null && options != null) {
            var dialog = object : ResolutionDialog(requireContext(), options) {
                override fun onApply(position: Int) {
                    var par = if (DPBInfo.config.is720P60FPSHidden && position >= AppConst.PARAMETER_RESOLUTION_720P60FPS_INDEX) {
                        /** Some models do not provide 720P60FPS option to user
                         * But command parameter is remained, app needs to convert UI index to command index*/
                        position + 1
                    } else {
                        position
                    }
                    if(DPBInfo.name.contains("DPB10")) {
                        setUSBSetting(Command.RESOLUTION, par)
                        UsbUtils.needRefreshStorage = true
                    }else if(DPBInfo.model.contains("40")) {
                        setNewBleSetting(Command.RESOLUTION, "000301$position")
                    }else{
                        setSetting(Command.RESOLUTION, par.toString())
                    }
                }
            }
            var resolutionIndex = getInt(getSettingValue(Command.RESOLUTION))
            var par = if (DPBInfo.config.is720P60FPSHidden && resolutionIndex >= AppConst.PARAMETER_RESOLUTION_720P60FPS_INDEX) {
                resolutionIndex - 1
            } else {
                resolutionIndex
            }
            dialog.show(par)
        }
    }

    fun showVideoLengthDialog() {
        if((DPBInfo.model==Model.DPB5071|| DPBInfo.model==Model.DPB5070 )&& viewModel?.isSupportModeChange()!!){
            val autoOptions = getInt(getSettingsValue()[Command.AUTO_MODE]?.get())
            if(autoOptions==1){
                val dialog = context?.let { AlertDialog.Builder(it, R.style.AppAlertDialog) }
                dialog?.setTitle(R.string.auto_mode_setting)
                dialog?.setPositiveButton("Ok") { _, _ ->
                }
                dialog?.show()
            }else{
                val options = getOptions(Command.VIDEO_LENGTH)
                if (context != null && options != null) {
                    var dialog = object: VideoLengthDialog(requireContext(), options) {
                        override fun onApply(position: Int) {
                            if(DPBInfo.name.contains("DPB10")) {
                                setUSBSetting(Command.VIDEO_LENGTH, position)
                            }else if(DPBInfo.model.contains("40")) {
                                setNewBleSetting(Command.VIDEO_LENGTH, "000303$position")
                            }else{
                                setSetting(Command.VIDEO_LENGTH, position.toString())
                            }
                        }
                    }
                    var index = getInt(getSettingsValue()[Command.VIDEO_LENGTH]?.get())
                    if (index != null) {
                        dialog.show(index)
                    }
                }
            }
        }else{
            val options = getOptions(Command.VIDEO_LENGTH)
            if (context != null && options != null) {
                var dialog = object: VideoLengthDialog(requireContext(), options) {
                    override fun onApply(position: Int) {
                        if(DPBInfo.name.contains("DPB10")) {
                            setUSBSetting(Command.VIDEO_LENGTH, position)
                        }else if(DPBInfo.model.contains("40")) {
                            setNewBleSetting(Command.VIDEO_LENGTH, "000303$position")
                        }else{
                            setSetting(Command.VIDEO_LENGTH, position.toString())
                        }
                    }
                }
                var index = getInt(getSettingsValue()[Command.VIDEO_LENGTH]?.get())
                if (index != null) {
                    dialog.show(index)
                }
            }
        }

    }

    fun showLightFrequencyDialog() {
        val options = getOptions(Command.LIGHT_FREQUENCY)
        if (context != null && options != null) {
            var dialog = object: LightFrequencyDialog(requireContext(), options) {
                override fun onApply(position: Int) {
                    if(DPBInfo.name.contains("DPB10")) {
                        setUSBSetting(Command.LIGHT_FREQUENCY, position)
                        if(nowMode==timeLapseMode){
                            if(getSettingsValue()[Command.LIGHT_FREQUENCY]?.get()?.toInt()==0){
                                lightValue!!.text = context?.getString(R.string.str50hz)
                            }else{
                                lightValue!!.text = context?.getString(R.string.str60hz)
                            }
                        }
                    }else if(DPBInfo.model.contains("40")) {
                        setNewBleSetting(Command.LIGHT_FREQUENCY, "000309$position")
                    }else{
                        setSetting(Command.LIGHT_FREQUENCY, position.toString())
                    }
                }
            }
            var index = getInt(getSettingsValue()[Command.LIGHT_FREQUENCY]?.get())
            if (index != null) {
                dialog.show(index)
            }
        }
    }

    fun showRecordModeDialog() {
            val AUTO_RECORD_ON = 1
            val options = getOptions(Command.AUTO_RECORD)
            if (context != null && options != null) {
                var dialog = object: RecordModeDialog(requireContext(), options) {
                    override fun onApply(position: Int) {
                        if(DPBInfo.model==Model.DPB10D){
                            setUSBSetting(Command.AUTO_RECORD, position.toString())
                        }else{
                            setSetting(Command.AUTO_RECORD, position.toString())
                        }
                        isAutoRecord = (position == AUTO_RECORD_ON)
                    }
                }
                var index = getInt(getSettingsValue()[Command.AUTO_RECORD]?.get())
                if (index != null) {
                    dialog.show(index)
                }
            }
    }

    fun showAutoTriggerDialog() {
        if((DPBInfo.model==Model.DPB5071|| DPBInfo.model==Model.DPB5070) && viewModel?.isSupportModeChange()!!){
            val autoOptions = getInt(getSettingsValue()[Command.AUTO_MODE]?.get())
            if(autoOptions==1){
                val dialog = context?.let { AlertDialog.Builder(it, R.style.AppAlertDialog) }
                dialog?.setTitle(R.string.auto_mode_setting)
                dialog?.setPositiveButton("Ok") { _, _ ->
                }
                dialog?.show()
            }else{
                val options = getOptions(Command.AUTO_TRIGGER)
                if (context != null && options != null) {
                    var dialog = object: RecordModeDialog(requireContext(), options) {
                        override fun onApply(position: Int) {
                            if(DPBInfo.model.contains("40")) {
                                setNewBleSetting(Command.AUTO_TRIGGER, "00030D$position")
                            }else{
                                setSetting(Command.AUTO_TRIGGER, position.toString())
                            }
                        }
                    }
                    var index = getInt(getSettingsValue()[Command.AUTO_TRIGGER]?.get())
                    if (index != null) {
                        dialog.show(index)
                    }
                }
            }
        }else if (DPBInfo.model==Model.DPB10D){
            val options = getOptions(Command.AUTO_TRIGGER)
            if (context != null && options != null) {
                var dialog = object: RecordModeDialog(requireContext(), options) {
                    override fun onApply(position: Int) {
                        setUSBSetting(Command.AUTO_TRIGGER, position)
                    }
                }
                var index = getInt(getSettingsValue()[Command.AUTO_TRIGGER]?.get())
                if (index != null) {
                    dialog.show(index)
                }
            }
        }else{
            val options = getOptions(Command.AUTO_TRIGGER)
            if (context != null && options != null) {
                var dialog = object: RecordModeDialog(requireContext(), options) {
                    override fun onApply(position: Int) {
                        if(DPBInfo.model.contains("40")) {
                            setNewBleSetting(Command.AUTO_TRIGGER, "00030D$position")
                        }else{
                            setSetting(Command.AUTO_TRIGGER, position.toString())
                        }
                    }
                }
                var index = getInt(getSettingsValue()[Command.AUTO_TRIGGER]?.get())
                if (index != null) {
                    dialog.show(index)
                }
            }
        }

    }

    fun showBufferLengthDialog() {
        val options = ArrayList(getOptions(Command.BUFFER_LENGTH)) ?: return
        val resolutionIndex = getInt(getSettingsValue()[Command.RESOLUTION]?.get())
        val eisIndex = getInt(getSettingsValue()[Command.EIS]?.get())

        filterBufferOptions(options, resolutionIndex, eisIndex)
        showBufferDialog(options)
    }
    private fun filterBufferOptions(options: ArrayList<String>, resolutionIndex: Int, eisIndex: Int) {
        when {
            isBle507x() -> filterBle507xOptions(options, resolutionIndex)
            DPBInfo.model == Model.DPB10D -> filterDPB10DOptions(options, resolutionIndex, eisIndex)
            else -> filterDefaultOptions(options, resolutionIndex)
        }
    }
    private fun filterBle507xOptions(options: ArrayList<String>, resolutionIndex: Int) {
        if (!DPBInfo.config.hasBufferLengthLimitation) return

        when (resolutionIndex) {
            index1440P, index1440P30FPS -> removeOptions(options, listOf("90", "120"))
            index1080P30FPS -> {
                if (VersionUtils.numberOf(DPBInfo.fwVersion) <= VersionUtils.numberOf("1.2.1")) {
                    removeOptions(options, listOf("120"))
                }
            }
        }
    }
    private fun filterDPB10DOptions(options: ArrayList<String>, resolutionIndex: Int, eisIndex: Int) {
        when {
            resolutionIndex == 0 -> removeOptions(options, listOf("60"))
            (resolutionIndex == 1 || resolutionIndex == 3) && eisIndex == 1 -> removeOptions(options, listOf("60"))
        }
    }
    private fun filterDefaultOptions(options: ArrayList<String>, resolutionIndex: Int) {
        if (DPBInfo.config.hasBufferLengthLimitation && (resolutionIndex == index1440P || resolutionIndex == index480P)) {
            removeOptions(options, listOf("90", "120"))
        }
    }
    private fun removeOptions(options: ArrayList<String>, targets: List<String>) {
        targets.forEach { target ->
            options.removeAll { it.contains(target) }
        }
    }
    private fun showBufferDialog(options: ArrayList<String>) {
        val dialog = object : BufferLengthDialog(requireContext(), options) {
            override fun onApply(position: Int) {
                applyBufferSetting(position, options)
            }
        }

        val index = getInt(getSettingsValue()[Command.BUFFER_LENGTH]?.get()) ?: return
        dialog.show(index)
    }
    private fun applyBufferSetting(position: Int, options: List<String>) {
        when (DPBInfo.model) {
            Model.DPB5070, Model.DPB5071, Model.DPB40 -> setNewBleSetting(Command.BUFFER_LENGTH, "000304$position")
            Model.DPB10D -> {
                if (options[position].contains("60")) setUSBSetting(Command.BUFFER_LENGTH, 1)
                if (options[position].contains("30")) setUSBSetting(Command.BUFFER_LENGTH, 0)
            }
            else -> setSetting(Command.BUFFER_LENGTH, position.toString())
        }
    }


    fun showAutoIRDialog() {
        val options = getOptions(Command.AUTO_IR)
        if (context != null && options != null) {
            var dialog = object: AutoIRDialog(requireContext(), options) {
                override fun onApply(position: Int) {
                    if(DPBInfo.name.contains("DPB10")){
                        setUSBSetting(Command.AUTO_IR, position)
                    }else if(DPBInfo.model.contains("40")) {
                        setNewBleSetting(Command.AUTO_IR, "000307$position")
                    }else{
                        setSetting(Command.AUTO_IR, position.toString())
                    }
                }
            }
            var index = getInt(getSettingsValue()[Command.AUTO_IR]?.get())
            if (index != null) {
                dialog.show(index)
            }
        }
    }

    private fun showVideoLabelDialog() {
        var dialog = object: VideoLabelDialog(requireContext()) {
            override fun onApply(result: String) {
                if(DPBInfo.name.contains("DPB10")) {

                    setUSBSetting(Command.VIDEO_LABEL, result)
//                    val label = DataUtils.textToUnicode(result)
//                    var test = 0
                }else if (DPBInfo.model==Model.DPB5071|| DPBInfo.model==Model.DPB5070) {
                    val length = result.length+2
                    if(length>=16){
                        setNewBleSetting(Command.VIDEO_LABEL, "00"+Integer.toHexString(length)+"50"+result)
                    }else{
                        setNewBleSetting(Command.VIDEO_LABEL, "000"+Integer.toHexString(length)+"50"+result)
                    }
                }else if (DPBInfo.config.useUnicode(DPBInfo.fwVersion)) {
                    val label = DataUtils.textToUnicode(result)
                    setSetting(Command.VIDEO_LABEL_UNICODE, label, result)
                    getSettingsValue()[Command.VIDEO_LABEL]?.set(result)
                }else {
                    setSetting(Command.VIDEO_LABEL, result)
                }
            }
        }
        var label = getSettingValue(Command.VIDEO_LABEL)
        getViewModel()?.recordSetting(Command.VIDEO_LABEL, label)
        dialog.show(label)
    }

    fun showWifiBandDialog() {
        val INDEX_WIFI_BAND_5G = 0
        val options = getOptions(Command.WIFI_BAND)
        if (context != null && options != null) {
            var dialog = object: WifiBandDialog(requireContext(), options) {
                override fun onApply(position: Int) {
                    if (position == INDEX_WIFI_BAND_5G && !NetworkUtils.is5GBandSupported(context)) {
                        // if user's phone does not support 5G band, disable 5G band option
                    } else {
                        setSetting(Command.WIFI_BAND, position.toString())
                    }
                }
            }
            var index = getInt(getSettingsValue()[Command.WIFI_BAND]?.get())
            if (index != null) {
                dialog.show(index)
            }
        }
    }

    fun showWifiDialog() {
        if (context != null) {
            var ssid = getSettingValue(Command.WIFI_SSID)
            var password = getSettingValue(Command.WIFI_PASSWORD)
            if (DPBInfo.hasBluetooth) {
                var dialog = object: WifiPasswordDialog(requireContext()) {
                    override fun onApply(wifi: WifiSsidPass) {
                        setWifi(wifi.ssid, wifi.pass)
                        popRebootHint()
                    }
                    override fun onCancel() {}
                }
                dialog.show(WifiPasswordDialog.WifiSsidPass(ssid, password))
            } else {
                var dialog = object: WiFiSettingDialog(requireContext()) {
                    override fun onApply(wifi: WifiSsidPass) {
                        setWifi(wifi.ssid, wifi.pass)
                        popRebootHint()
                    }
                }
                dialog.show(WiFiSettingDialog.WifiSsidPass(ssid, password))
            }
        }
    }

    fun showDateTimeFormatDialog() {
        var YMD = "YYYY/MM/DD"
        var MDY = "MM/DD/YYYY"
        var DMY = "DD/MM/YYYY"
        context?.apply {
            val resIdYMD = this.resources.getIdentifier("y_m_d", "string", this.packageName)
            YMD = this.resources.getString(resIdYMD)
            val resIdMDY = this.resources.getIdentifier("m_d_y", "string", this.packageName)
            MDY = this.resources.getString(resIdMDY)
            val resIdDMY = this.resources.getIdentifier("d_m_y", "string", this.packageName)
            DMY = this.resources.getString(resIdDMY)
        }

        var options = ArrayList<String>()
        options.add(YMD)
        options.add(MDY)
        options.add(DMY)
        options.add("24HR")
        options.add("AM/PM")
        var dialog = object: DateTimeFormatDialog(requireContext(), options) {
            override fun onApply(index: DateTime) {
                if(DPBInfo.name.contains("DPB10")) {
                    var originDateTimeFormat = getSettingsValue()[Command.DATE_FORMAT]?.get()
                    var originDateTime = viewModel?.getDisplayDateTime(originDateTimeFormat?.toInt()?: 0)
                    setUSBSetting(Command.DATE_FORMAT, index.date)
                    Thread.sleep(500)
                    setUSBSetting(Command.TIME_FORMAT, index.time)
                    var displayIndex = viewModel?.getDateTimeDisplayIndex(index.date.toString(), index.time.toString())
                    getSettingsValue()[Command.DATE_FORMAT]?.set(displayIndex.toString())
                    if(nowMode==timeLapseMode){
                        val dateFormatOptions = arrayListOf(context?.getString(R.string.y_m_d)+" "+context?.getString(R.string.str24hr), context?.getString(R.string.y_m_d)+" "+context?.getString(R.string.string_am_pm), context?.getString(R.string.m_d_y)+" "+context?.getString(R.string.str24hr), context?.getString(R.string.m_d_y)+" "+context?.getString(R.string.string_am_pm), context?.getString(R.string.d_m_y)+" "+context?.getString(R.string.str24hr), context?.getString(R.string.d_m_y)+" "+context?.getString(R.string.string_am_pm))
                        dateValue!!.text = dateFormatOptions[getSettingsValue()[Command.DATE_FORMAT]?.get()!!.toInt()]
                    }
                }else{
                    setDateTimeFormat(index.date, index.time)
                }
            }
        }
        var dateTimeIndex = getSettingValue(Command.DATE_FORMAT)
        var dateFormat = getViewModel()?.getDisplayDateTime(getInt(dateTimeIndex))
        try {
            dialog.show(dateFormat)
        } catch (e: Exception){}
    }

    private fun popRebootHint() {
        val dialog = context?.let { AlertDialog.Builder(it, R.style.AppAlertDialog) }
        dialog?.setTitle(context?.getString(R.string.string_config_work_after_next_reboot))
        dialog?.setPositiveButton(this?.getString(R.string.confirm)
        ) { _, _ ->}
        dialog?.show()
    }

    private fun popLowBatteryMsg() {
        val dialog = context?.let { AlertDialog.Builder(it, R.style.AppAlertDialog) }
        dialog?.setTitle(context?.getString(R.string.fw_upgrade_low_battery_level))
        dialog?.setPositiveButton(this?.getString(R.string.confirm)
        ) { _, _ ->}
        dialog?.show()
    }

    private fun showSyncTime() {
        val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss")
        val date = Date()
        val datetime = dateFormat.format(date)
        val dialog = context?.let { AlertDialog.Builder(it, R.style.AppAlertDialog) }
        dialog?.setTitle(context?.getString(R.string.ask_sync_time))
        dialog?.setMessage(datetime)
        dialog?.setPositiveButton(context?.getString(R.string.confirm)) { _, _ -> }
        dialog?.show()
    }

    private fun getInt(value: String?): Int {
        return try {
            value?.toInt()?: 0
        } catch (e: Exception) {
            0
        }
    }

    private fun setWifi(ssid: String, password: String) {
        getViewModel()?.setWifi(ssid, password)
    }

    private fun setDateTimeFormat(dateFormat: Int, timeFormat: Int) {
        getViewModel()?.setDateTimeFormat(dateFormat.toString(), timeFormat.toString())
    }

    private fun syncTime() {
        getViewModel()?.syncTime()
    }
    private fun reset() {
        resetDialog()

    }

    fun resetDialog() {
        val dialog = context?.let { AlertDialog.Builder(it, R.style.AppAlertDialog) }
        dialog?.setTitle(context?.getString(R.string.reset_dialog))
        dialog?.setPositiveButton(context?.getString(R.string.confirm)){ _, _ ->
            try {
                getViewModel()?.reset()
            } catch (e: java.lang.Exception) {}
        }
        dialog?.setNegativeButton(context?.getString(R.string.cancel)){ _, _ ->
            try {

            } catch (e: java.lang.Exception) {}
        }
        dialog?.show()
    }

    var first = true
    private fun checkFwUpgrade() {
        if (isNewFirmwareAvailable(DPBInfo.model, DPBInfo.fwVersion) && isFwFileDownloaded(DPBInfo.model)) {
            context?.apply {
                AppPref.setDelayUpgradeFw(this, System.currentTimeMillis())
            }
            if (isWifiConnected() == true) {
                if (getViewModel()?.isValidBatteryLevel() == true) {
                    gotoFwUpgrade(DPBInfo.model)
                } else {
                    popLowBatteryMsg()
                }
            } else {
                if(DPBInfo.name.contains("DPB10")){
                    viewModel?.isGettingSetting?.postValue(true)
                    viewModel?.reOpenMSDC()
                    android.os.Handler(Looper.getMainLooper()).postDelayed({
                        gotoFwUpgrade(DPBInfo.model)
                    }, 5000)
                }else{
                    openDPBWifi()
                }
                needUpgrade = true


            }
        } else {
            showLatestVersionDialog(VersionUtils.getDoubleDigitVersion(DPBInfo.fwVersion))
        }
    }
    private fun isNewFirmwareAvailable(model: String, curDpFwVer: String): Boolean {
        return getViewModel()?.isNewFirmwareAvailable(model, curDpFwVer)?: false
    }

    private fun isFwFileDownloaded(model: String): Boolean {
        return getViewModel()?.isFwFileDownloaded(model)?: false
    }

    private fun showLatestVersionDialog(version: String?) {
        android.app.AlertDialog.Builder(context,R.style.AppAlertDialog)
            .setTitle(context?.resources?.getString(R.string.upgraded_firmware))
            .setMessage(version)
            .setPositiveButton(context?.resources?.getString(R.string.confirm), null)
            .show()
    }

    private fun getSettingValue(key: String): String {
        return getSettingsValue()[key]?.get()?: AppConst.EMPTY
    }

    private fun setSetting(command: String, par: String, displayStr: String = par) {
        getViewModel()?.setSetting(command, par, displayStr)
    }

    private fun setNewBleSetting(command: String, par: String, displayStr: String = par) {
        getViewModel()?.setNewBleSetting(command, par, displayStr)
    }

    private fun setResolutionBleSetting(command: String, par: String, displayStr: String = par,next:Boolean) {
        getViewModel()?.setResolutionBleSetting(command, par, displayStr,next)
    }

    private fun setUSBSetting(command: String, par: Int) {
        getViewModel()?.setUSBSetting(command, par)
    }

    private fun setUSBSetting(command: String, par: ByteArray,status: Int) {
        getViewModel()?.setUSBSetting(command, par,status)
    }

    private fun setUSBSetting(command: String, par: String) {
        getViewModel()?.setUSBSetting(command, par)
    }

    private fun getOptions(settingID: String): ArrayList<String>? {
        var options = ArrayList<String>()
        getSettingList().forEach { item ->
            if (item.id == settingID) {
                options = item.options
            }
        }
        return options
    }

    private fun isWifiConnected(): Boolean? {
        return getViewModel()?.isWifiConnected()
    }

    private fun openDPBWifi() {
        getViewModel()?.openDPBWifi()
    }

    private fun getViewModel(): SettingsViewModel? {
        return viewModel
    }

    private fun gotoFwUpgrade(model: String) {
        var bundle = Bundle()
        bundle.putString(AppConst.KEY_UPGRADE_MODEL, model)
        bundle.putString(AppConst.KEY_PRODUCT_NAME, DPBInfo.config.productName)
        findNavController().navigate(R.id.nav_fw_upgrade, bundle)
    }
}