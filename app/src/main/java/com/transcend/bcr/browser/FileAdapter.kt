package com.transcend.bcr.browser

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.lifecycle.MutableLiveData

import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.transcend.bcr.data.FileInfo
import com.transcend.bcr.databinding.ItemGridviewBinding
import com.transcend.bcr.databinding.ItemListviewBinding
import com.transcend.bcr.databinding.ItemSectionBinding
import java.text.SimpleDateFormat
import java.util.*
import kotlin.collections.ArrayList
import kotlin.collections.HashMap

class FileAdapter(val isDownload: Boolean) : ListAdapter<FileInfo, RecyclerView.ViewHolder>(FileDiffCallback) {
    companion object {
        const val GRID = 0
        const val LIST = 1
        const val HEADER = 2
    }
    private var fileGroups = HashMap<String, ArrayList<FileInfo>>()
    private var groupStatus = HashMap<String, Boolean>()
    private var displayType = GRID

    var fileInfoList = ArrayList<FileInfo>()
    var actionMode = false
    var groupIndex = HashMap<Int, String>() /**Header index*/
    var selectedFiles = MutableLiveData<MutableSet<FileInfo>>().apply { postValue(mutableSetOf()) }

    fun updateDataSet(list: ArrayList<FileInfo>, type: Int) {
        fileInfoList = list
        displayType = type
        init()
    }
    fun updateDataSetOTG(list: ArrayList<FileInfo>, type: Int) {
        fileInfoList = list
        displayType = type
        initOTG()
    }

    fun init() {
        resetData()
        groupFiles()
        initSectionIndex()
        notifyDataSetChanged()
    }
    fun initOTG() {
        resetData()
        groupFiles()
        initSectionIndex()
    }
    fun finish() {
        notifyDataSetChanged()
    }
    fun enableActionMode() {
        actionMode = true
        notifyDataSetChanged()
    }

    fun updateDisplayType(type: Int) {
        displayType = type
        notifyDataSetChanged()
    }

    private fun resetData() {
        groupIndex.clear()
        fileGroups.clear()
        cancel()
    }
    fun cancel(){
        actionMode = false
        clearCheckState()
        clearSelectedFiles()
        notifyDataSetChanged()
    }
    fun cancelActionMode() {
        actionMode = false
        clearCheckState()
        clearSelectedFiles()
        notifyDataSetChanged()
    }

    private fun clearCheckState() {
        fileInfoList.forEach { fileInfo ->
            fileInfo.isSelected = false
        }
    }

    private fun clearSelectedFiles() {
        selectedFiles.postValue(mutableSetOf())
    }

    private fun groupFiles() {
        for (fileInfo in fileInfoList) {
            /**Group files by modified date*/
            var groupName = getGroupName(fileInfo.getLastModified())
            var list = fileGroups[groupName] ?: ArrayList()
            list.add(fileInfo)
            fileGroups[groupName] = list
            groupStatus[groupName] = false
        }
    }

    private fun initSectionIndex() {
        var itemCount = 0
        var curGroupName = ""
        for (fileInfo in fileInfoList) {
            /**Group files by modified date*/
            var groupName = getGroupName(fileInfo.getLastModified())
            if (curGroupName != groupName) {
                var count = fileGroups[groupName]?.size?.plus(1)
                groupIndex[itemCount] = groupName
                if (count != null) {
                    itemCount += count
                }
                curGroupName = groupName
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return when (viewType) {
            LIST -> ListViewHolder(ItemListviewBinding.inflate(inflater))
            GRID -> GridViewHolder(ItemGridviewBinding.inflate(inflater))
            else -> SectionViewHolder(ItemSectionBinding.inflate(inflater))
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        /** Fixme: workaround to prevent indexOutOfBound exception */
        if (getFileIndex(position) < fileInfoList.size) {
            when (holder) {
                is ListViewHolder    -> holder.bind(fileInfoList[getFileIndex(position)], position)
                is GridViewHolder    -> holder.bind(fileInfoList[getFileIndex(position)], position)
                is SectionViewHolder -> groupIndex[position]?.apply { holder.bind(this)}
            }
        }
    }

    override fun getItemCount() = fileInfoList.size + fileGroups.keys.size

    override fun getItemViewType(position: Int): Int {
        return if (groupIndex.containsKey(position)) {
            HEADER
        } else if (displayType == GRID){
            GRID
        } else {
            LIST
        }
    }

    inner class SectionViewHolder(var itemSectionBinding: ItemSectionBinding): RecyclerView.ViewHolder(itemSectionBinding.root) {
        fun bind(group: String) {
            val isSelected = groupStatus[group]?: false
            itemSectionBinding.actionMode = actionMode
            itemSectionBinding.title = group
            itemSectionBinding.isSelected = isSelected
            itemSectionBinding.item.setOnLongClickListener {
                enableActionMode()
                onGroupClicked(group, true)
                true
            }
            itemSectionBinding.status.setOnClickListener {
                if (actionMode && groupStatus[group] != null ) {
                    groupStatus[group] = !isSelected
                    onGroupClicked(group, groupStatus[group]!!)
                }
            }
        }
    }

    inner class GridViewHolder(var itemGridviewBinding: ItemGridviewBinding): RecyclerView.ViewHolder(itemGridviewBinding.root) {
        fun bind(fileInfo: FileInfo, position: Int) {
            fileInfo.displayMode = GRID
            itemGridviewBinding.fileInfo = fileInfo
            itemGridviewBinding.actionMode = actionMode
            itemGridviewBinding.isDownload = isDownload
            itemGridviewBinding.item.setOnClickListener {
                if (actionMode) {
                    onFileClicked(fileInfo)
                    notifyItemChanged(position)
                } else {
                    onFileSelected(fileInfo)
                }
            }
            itemGridviewBinding.item.setOnLongClickListener {
                onFileLongClicked(fileInfo, position)
                true
            }
        }
    }

    inner class ListViewHolder(private val listviewBinding: ItemListviewBinding): RecyclerView.ViewHolder(listviewBinding.root) {
        fun bind(fileInfo: FileInfo, position: Int) {
            fileInfo.displayMode = LIST
            listviewBinding.fileInfo = fileInfo
            listviewBinding.actionMode = actionMode
            listviewBinding.isDownload = isDownload
            listviewBinding.item.setOnClickListener {
                onFileClicked(fileInfo)
                if (actionMode) notifyItemChanged(position)
            }
            listviewBinding.item.setOnLongClickListener {
                onFileLongClicked(fileInfo, position)
                true
            }
        }
    }

    private fun getFileIndex(position: Int): Int {
        var groupCount = 0
        groupIndex.keys.forEach { index ->
            if (position >= index) {
                groupCount++
            }
        }
        return position - groupCount
    }

    private fun onFileClicked(fileInfo: FileInfo) {
        if (actionMode) {
            fileInfo.isSelected = !fileInfo.isSelected
            if (fileInfo.isSelected) {
                onFileSelected(fileInfo)
            } else {
                onFileUnSelected(fileInfo)
            }
        } else {
            onFileSelected(fileInfo)
        }
    }

    private fun onFileLongClicked(fileInfo: FileInfo, position: Int) {
        if (!actionMode) {
            enableActionMode()
        } else {
            notifyItemChanged(position)
        }
        fileInfo.isSelected = true
        onFileSelected(fileInfo)
    }

    private fun onFileSelected(fileInfo: FileInfo) {
        var files = selectedFiles.value
        if (actionMode) {
            var group = getGroupName(fileInfo.getLastModified())
            updateGroupStatus(group)
        } else {
            files?.clear()
        }
        files?.add(fileInfo)
        files?.apply { selectedFiles.postValue(this)}
    }

    private fun onFileUnSelected(fileInfo: FileInfo) {
        if (actionMode) {
            var files = selectedFiles.value
            files?.remove(fileInfo)
            files?.apply { selectedFiles.postValue(this)}
            var group = getGroupName(fileInfo.getLastModified())
            updateGroupStatus(group)
        }
    }

    private fun getGroupName(time: Long): String {
        val df = SimpleDateFormat("yyyy/MM/dd")
        return df.format(Date(time)).toString()
    }

    private fun updateGroupStatus(group: String) {
        var fileInfoList = fileGroups[group]
        fileInfoList?.forEach { fileInfo ->
            if (!fileInfo.isSelected) {
                groupStatus[group] = false
                groupIndex.keys.forEach { index ->
                    if (groupIndex[index] == group) {
                        notifyItemChanged(index)
                    }
                }
                return
            }
            groupStatus[group] = true
            groupIndex.keys.forEach { index ->
                if (groupIndex[index] == group) {
                    notifyItemChanged(index)
                }
            }
        }
    }

    private fun onGroupClicked(group: String, isSelected: Boolean) {
        var fileInfoList = fileGroups[group]
        fileInfoList?.forEach { fileInfo ->
            fileInfo.isSelected = isSelected
            if (isSelected) {
                onFileSelected(fileInfo)
            } else {
                onFileUnSelected(fileInfo)
            }
        }
        groupStatus[group] = isSelected
        notifyDataSetChanged()
    }

    fun selectAllFile(isSelected: Boolean) {
        enableActionMode()
        fileGroups.keys.forEach { group->
            onGroupClicked(group, isSelected)
        }
    }
}

object FileDiffCallback: DiffUtil.ItemCallback<FileInfo>() {
    override fun areContentsTheSame(oldItem: FileInfo, newItem: FileInfo): Boolean {
        return oldItem.getLastModified() == newItem.getLastModified()
    }

    override fun areItemsTheSame(oldItem: FileInfo, newItem: FileInfo): Boolean {
        return oldItem.getLastModified() == newItem.getLastModified()
    }
}