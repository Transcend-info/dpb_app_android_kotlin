package com.transcend.bcr.browser

import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import com.transcend.bcr.data.FileInfo

class FileViewModel : ViewModel() {
    val fileList = MutableLiveData<List<FileInfo>>()
}