package com.transcend.bcr

import android.app.Application
import android.content.Intent
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleObserver
import androidx.lifecycle.OnLifecycleEvent
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import com.transcend.bcr.command.Command
import com.transcend.bcr.constant.AppConst
import com.transcend.bcr.constant.Event
import com.transcend.bcr.constant.Model
import com.transcend.bcr.constant.Parameter
import com.transcend.bcr.home.DPBInfo

class AppApplication: Application(), LifecycleObserver {
    private var moveToBackground = false

    override fun onCreate() {
        super.onCreate()
        ProcessLifecycleOwner.get().lifecycle.addObserver(this)
    }

    @OnLifecycleEvent(Lifecycle.Event.ON_START)
    fun onMoveToForeground() {
        if (moveToBackground) {
            backToHome()
            moveToBackground = false
        }
    }

    @OnLifecycleEvent(Lifecycle.Event.ON_STOP)
    fun onMoveToBackground() {
        moveToBackground = true
        startRec()
    }

    private fun startRec() {
        if (DPBInfo.isInit) {
            CommandManager.execute(Command.RECORDING_MODE, Parameter.START_REC) { _, _ -> }
        }
    }

    private fun backToHome() {
        if(DPBInfo.model!= Model.DPB10C&&DPBInfo.model!= Model.DPB10D){
            var broadcast = LocalBroadcastManager.getInstance(this)
            val intent = Intent(AppConst.DPB_EVENT)
            intent.putExtra(AppConst.EVENT, Event.BACK_HOME)
            broadcast.sendBroadcast(intent)
        }
    }
}