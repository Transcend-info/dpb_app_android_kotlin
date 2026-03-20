package com.transcend.bcr

import com.transcend.bcr.constant.AppConst
import java.net.InetSocketAddress
import java.net.Socket


object WifiSocket {
    const val BLOCK = 5 * 1000
    const val SOCKET = 5 * 1000

    private var socket: Socket? = null
    private var ip: String? = null

    fun init(ip: String) {
        WifiSocket.ip = ip
    }

    fun setUpSockets() : Boolean {
        try {
            val mISA = InetSocketAddress(AppConst.IP, AppConst.SOCKET_PORT)
            socket = Socket()
            socket?.connect(mISA, SOCKET)
            socket?.soTimeout = BLOCK
        } catch (e: Exception) {
            return false
        }
        return true
    }

    fun releaseSocket() {
        socket?.close()
        socket = null
    }

    fun getEventSocket(): Socket? {
        return socket
    }
}