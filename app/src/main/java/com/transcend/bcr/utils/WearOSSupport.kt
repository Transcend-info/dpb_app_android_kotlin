package com.transcend.bcr.utils

import com.transcend.bcr.constant.Model

object WearOSSupport {
    fun isSupportWearOS(model:String):Boolean{
        return model != Model.DPB5071&&model != Model.DPB5070&&model != Model.DPB40&&model != Model.DPB5033&&model != Model.DPB5060&&model != Model.DPB5032&&model != Model.DPB5031&&model != Model.DPB5051&&model != Model.DPB5052&&model != Model.DPB60
    }
}