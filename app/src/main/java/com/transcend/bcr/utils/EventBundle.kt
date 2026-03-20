package com.transcend.bcr.utils

class EventBundle(val code: Int, val value: Int) {
    override fun toString(): String {
        return "\t($code,$value)"
    }
}