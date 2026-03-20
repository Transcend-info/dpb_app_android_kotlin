package com.transcend.bcr.liveview

import android.app.Application
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.transcend.bcr.R
import com.transcend.bcr.constant.Model
import com.transcend.bcr.constant.State
import com.transcend.bcr.home.BaseFragment.Companion.isAutoRecord
import com.transcend.bcr.home.BaseViewModel
import com.transcend.bcr.home.DPBInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class LiveViewViewModel(application: Application) : BaseViewModel(application) {

    var isLoading = MutableLiveData<Boolean>().apply { value = false }

    fun onModeChange() {
        isLoading.postValue(false)
    }
    fun onSnapShot() {
//        isLoading.postValue(false)
    }
}