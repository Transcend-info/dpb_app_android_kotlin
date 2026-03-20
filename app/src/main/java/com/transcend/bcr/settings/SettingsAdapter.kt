package com.transcend.bcr.settings

import android.content.Context
import android.graphics.PorterDuff
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.databinding.ObservableField

import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.transcend.bcr.R
import com.transcend.bcr.constant.AppConst
import com.transcend.bcr.command.Command
import com.transcend.bcr.constant.Model
import com.transcend.bcr.databinding.SettingsItemIndexBinding
import com.transcend.bcr.databinding.SettingsItemTextBinding
import com.transcend.bcr.databinding.SettingsItemWithToggleBinding
import com.transcend.bcr.home.DPBInfo
import com.transcend.bcr.utils.SettingsUtils
import java.lang.Exception

/**Settings item adapt data binding
 * If index value changing,
 * UI will be updated new settings value corresponding to the new index
 * **/
class SettingsAdapter(): ListAdapter<SettingItem, RecyclerView.ViewHolder>(FileDiffCallback) {
    companion object {
        const val SECTION     = 0
        const val ITEM_INDEX  = 1
        const val ITEM_SWITCH = 2
        const val ITEM_TEXT   = 3
    }

    private lateinit var settingItems: List<SettingItem>
    /**Map of settings id <-> current index**/
    private lateinit var settingsValue: HashMap<String, ObservableField<String>>
    private lateinit var callback: SettingsFragment.ItemClickListener
    private lateinit var context: Context

    private var sectionIndexMap = HashMap<Int, String>()

    constructor(context: Context, settingItems: List<SettingItem>, settingsValue: HashMap<String, ObservableField<String>>, callback: SettingsFragment.ItemClickListener): this() {
        this.context = context
        this.settingItems = settingItems
        this.settingsValue = settingsValue
        this.callback = callback
        /**Get each section setting item count**/
        var sectionMap = LinkedHashMap<String, Int>()
        settingItems.forEach {
            var section = SettingsUtils.getSection(context, it.id)
            if (sectionMap.containsKey(section)) {
                sectionMap[section] = sectionMap[section]!!.plus(1)
            } else {
                sectionMap[section] = 1
            }
        }
        /**Get each section index in UI**/
        var total = 0
        sectionMap.forEach {
            sectionIndexMap[total] = it.key
            total += it.value + 1
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return when (viewType) {
            SECTION     -> SectionViewHolder(inflater.inflate(R.layout.settings_section_item, parent, false))
            ITEM_INDEX  -> ItemIndexViewHolder(SettingsItemIndexBinding.inflate(inflater))
            ITEM_SWITCH -> ItemSwitchViewHolder(SettingsItemWithToggleBinding.inflate(inflater))
            else        -> ItemTextViewHolder(SettingsItemTextBinding.inflate(inflater))
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        var index = getSettingItemIndex(position)
        when (holder) {
            is SectionViewHolder    -> sectionIndexMap[position]?.let { holder.bind(it) }
            is ItemIndexViewHolder  -> holder.bind(settingItems[index])
            is ItemSwitchViewHolder -> holder.bind(settingItems[index])
            is ItemTextViewHolder   -> holder.bind(settingItems[index])
        }
    }

    override fun getItemCount() = settingItems.size + sectionIndexMap.size

    override fun getItemViewType(position: Int): Int {
        if (sectionIndexMap.contains(position)) return SECTION
        var index = getSettingItemIndex(position)
        var settingObject = settingItems[index]
        /**Containing true option is considered as switch**/
        return if (isNotIndexType(settingObject.id)) ITEM_TEXT
                else if (settingObject.options.contains("true")) ITEM_SWITCH
                else ITEM_INDEX
    }

    private fun isNotIndexType(id: String): Boolean {
        return id == Command.VIDEO_LABEL ||
                id == Command.WIFI_SSID ||
                id == Command.TIME_SYNC ||
                id == Command.FIRMWARE_VERSION
    }

    inner class SectionViewHolder(itemView: View): RecyclerView.ViewHolder(itemView) {
        fun bind(sectionName: String) {
            itemView.findViewById<TextView>(R.id.section_name).text = sectionName
        }
    }

    inner class ItemIndexViewHolder(private val binding: SettingsItemIndexBinding): RecyclerView.ViewHolder(binding.root) {
        fun bind(settingItem: SettingItem) {
                try {
                    /**Check whether value can be cast to integer in advance
                     * Otherwise, assign default value 0 */
                    Integer.valueOf(settingsValue[settingItem.id]?.get()!!)
                    binding.index = settingsValue[settingItem.id]
                } catch (e: Exception) {
                    binding.index = ObservableField("0")
                }
                binding.settingObj = settingItem
                binding.icon = SettingsUtils.getIcon(settingItem.id)
                binding.settingsName.text = context.resources.getString(settingItem.nameRes)
                binding.root.setOnClickListener {
                    if (settingItem.id != AppConst.EMPTY) {
                        callback.onClick(settingItem.id)
                    }
                }
                binding.itemLayout.visibility =
                if (settingItem.id == Command.TIME_LAPSE) View.GONE else View.VISIBLE

                binding.settingsIcon.setColorFilter(ContextCompat.getColor(context, R.color.dialogPrimaryColor), PorterDuff.Mode.SRC_ATOP)
           }
    }

    inner class ItemSwitchViewHolder(private val binding: SettingsItemWithToggleBinding): RecyclerView.ViewHolder(binding.root) {
        fun bind(settingItem: SettingItem) {
            try {
                /**Check whether value can be cast to integer in advance
                 * Otherwise, assign default value 0 */
                Integer.valueOf(settingsValue[settingItem.id]?.get())
                binding.index = settingsValue[settingItem.id]
            } catch (e: Exception) {
                binding.index = ObservableField("0")
            }
            binding.settingObj = settingItem
            binding.icon = SettingsUtils.getIcon(settingItem.id)
            binding.settingsName.text = context.resources.getString(settingItem.nameRes)
            if(DPBInfo.model==Model.DPB10D && binding.settingsName.text== context.resources.getString(R.string.settings_entry_eis)){
                binding.settingsSwitch.setOnClickListener {
                    val resolutionIndex = settingsValue[Command.RESOLUTION]?.get()?.toInt() ?: 0
                    if (resolutionIndex == 0 || resolutionIndex == 2) {
                        if (binding.settingsSwitch.isChecked) {
                            binding.settingsSwitch.isChecked = false
                            Toast.makeText(context, R.string.eis_not_supported, Toast.LENGTH_LONG).show()
                            return@setOnClickListener
                        }
                    }

                    val par = if (binding.settingsSwitch.isChecked) 1 else 0
                    if (settingItem.id != AppConst.EMPTY) {
                        callback.onSwitch(settingItem.id, par)
                    }
                }
            }else if(DPBInfo.model==Model.DPB10D && binding.settingsName.text== context.resources.getString(R.string.settings_shake_stare)){
                binding.settingsSwitch.setOnClickListener {
                    val timeLapseIndex = settingsValue[Command.TIME_LAPSE]?.get()?.toInt() ?: 0
                    if (timeLapseIndex != 0 && binding.settingsSwitch.isChecked) {
                        binding.settingsSwitch.isChecked = false
                        Toast.makeText(context, "縮時攝影開啟時無法開啟", Toast.LENGTH_SHORT).show()
                        return@setOnClickListener
                    }

                    val par = if (binding.settingsSwitch.isChecked) 1 else 0
                    if (settingItem.id != AppConst.EMPTY) {
                        callback.onSwitch(settingItem.id, par)
                    }
                }
            } else{
                binding.settingsSwitch.setOnClickListener {
                    var par = if (binding.settingsSwitch.isChecked) 1 else 0
                    if (settingItem.id != AppConst.EMPTY) {
                        callback.onSwitch(settingItem.id, par)
                    }
                }
            }



            binding.settingsIcon.setColorFilter(ContextCompat.getColor(context, R.color.dialogPrimaryColor), PorterDuff.Mode.SRC_ATOP)
        }
    }

    inner class ItemTextViewHolder(private val binding: SettingsItemTextBinding): RecyclerView.ViewHolder(binding.root) {
        fun bind(settingItem: SettingItem) {
            binding.settingObj = settingItem
            binding.icon = SettingsUtils.getIcon(settingItem.id)
            binding.settingsName.text = context.resources.getString(settingItem.nameRes)
            binding.root.setOnClickListener {
                callback.onClick(settingItem.id)
            }
            binding.settingValue = when (settingItem.id) {
                Command.VIDEO_LABEL -> settingsValue[settingItem.id]
                Command.WIFI_SSID -> settingsValue[settingItem.id]
                Command.TIME_SYNC -> settingsValue[settingItem.id]
                Command.TIME_LAPSE -> settingsValue[settingItem.id]
                Command.FIRMWARE_VERSION -> settingsValue[settingItem.id]
                else -> ObservableField("")
            }
            if (settingItem.id == Command.FIRMWARE_VERSION && settingsValue[settingItem.id]?.get()?.contains("->")==true) {
                /**Using red color to remind user new firmware is available*/
                binding.settingsValue.setTextColor(ContextCompat.getColor(context, R.color.fwVersion))
            } else {
                binding.settingsValue.setTextColor(ContextCompat.getColor(context, R.color.settingsTextColor))
            }
            binding.settingsIcon.setColorFilter(ContextCompat.getColor(context, R.color.dialogPrimaryColor), PorterDuff.Mode.SRC_ATOP)
        }
    }

    private fun getSettingItemIndex(position: Int): Int {
        var index = position
        sectionIndexMap.forEach {
            /**Minus section counts**/
            if (it.key < position) {
                index--
            }
        }
        return index
    }

    fun notifyItemChange(id: String) {
        var index = 0
        var sectionName = ""
        for (i in settingItems.indices) {
            if (settingItems[i].id == id) {
                index = i
                sectionName = SettingsUtils.getSection(context, id)
            }
        }
        for (section in sectionIndexMap) {
            if (section.value == sectionName) {
                break
            } else {
                index++
            }
        }
        notifyItemChanged(index)
    }
}

object FileDiffCallback: DiffUtil.ItemCallback<SettingItem>() {
    override fun areContentsTheSame(oldItem: SettingItem, newItem: SettingItem): Boolean {
        return oldItem.id == newItem.id
    }

    override fun areItemsTheSame(oldItem: SettingItem, newItem: SettingItem): Boolean {
        return oldItem.id == newItem.id
    }
}