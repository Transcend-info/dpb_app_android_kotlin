package com.transcend.bcr.settings

import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDeviceConnection
import android.hardware.usb.UsbEndpoint
import android.hardware.usb.UsbInterface
import android.util.Log
import com.transcend.bcr.utils.UsbUtils
import java.nio.ByteBuffer
import java.nio.ByteOrder

object  ScsiCommand {
//     var usbEndpointIn: UsbEndpoint? = null
//     var usbEndpointOut: UsbEndpoint? = null
    lateinit var usbInterface: UsbInterface
    var cmd_82h_csw_result = -1

    private  val FORCE_CLAIM = true
    private  var MAX_BUFFER_SIZE = 4
    val CBW_SIGNATURE = 1128420181
    val CBW_SIZE = 31
    val SCSI_IOCTL_DATA_IN = 0x80
    val SCSI_IOCTL_DATA_OUT = 0x00
    val cmd_82h_csw = ByteBuffer.allocate(13)

    fun init() {
        var EndIn: UsbEndpoint? = null
        var EndOut: UsbEndpoint? = null
        if (UsbUtils.usbDevice != null && UsbUtils.usbDevice!!.interfaceCount > 0) {
            usbInterface = UsbUtils.usbDevice!!.getInterface(0)
            for (i in 0 until usbInterface.endpointCount) {
                if (usbInterface.getEndpoint(i).type == UsbConstants.USB_ENDPOINT_XFER_BULK) {
                    if (usbInterface.getEndpoint(i).direction == UsbConstants.USB_DIR_IN) {
                        EndIn = usbInterface.getEndpoint(i)
                    } else {
                        EndOut = usbInterface.getEndpoint(i)
                    }
                }
            }
        }
        if (EndIn != null && EndOut != null) {
            UsbUtils.usbEndpointIn = EndIn
            UsbUtils.usbEndpointOut = EndOut
        }
    }

    fun rebotCommand(command:Byte) {
        UsbUtils.usbDeviceConnection = UsbUtils.usbManager?.openDevice(UsbUtils.usbDevice)
        if (UsbUtils.usbDeviceConnection != null) {  //此處可能因為USB斷線產生null
            UsbUtils.usbDeviceConnection?.claimInterface(usbInterface, FORCE_CLAIM)
            val byteBuffer = ByteBuffer.allocate(16)
            /* ID */
            byteBuffer.put(0xC5.toByte())
            byteBuffer.put(0x07.toByte())
            byteBuffer.put(0x00.toByte())
            byteBuffer.put(0x00.toByte())
            byteBuffer.put(0x00.toByte())
            byteBuffer.put(0x00.toByte())
            byteBuffer.put(0x00.toByte())
            byteBuffer.put(0x00.toByte())
            byteBuffer.put(0x00.toByte())
            byteBuffer.put(0x04.toByte())
            byteBuffer.put(0x02.toByte())
            byteBuffer.put(0x03.toByte())
            byteBuffer.put(command)
            byteBuffer.put(0x00.toByte())
            byteBuffer.put(0x00.toByte())
            byteBuffer.put(0x00.toByte())
            val ret = SendCommand(byteBuffer, false,4)

//            if(!ret){
//                throw IdTableException()
//            }
        }
    }

    private fun SendCommand(bufCommand: ByteBuffer, isWrite: Boolean,size:Byte): Boolean{
        val cbw = ByteBuffer.allocate(CBW_SIZE)
        cbw.order(ByteOrder.LITTLE_ENDIAN)
        cbw.putInt(CBW_SIGNATURE)
        cbw.putInt(10)
        cbw.putInt(size.toInt())
        if (isWrite)
            cbw.put(SCSI_IOCTL_DATA_OUT.toByte())
        else
            cbw.put(SCSI_IOCTL_DATA_IN.toByte())
        cbw.put(0.toByte())
        cbw.put(bufCommand.capacity().toByte())
        cbw.put(bufCommand.array())
        val ret = UsbUtils.usbDeviceConnection!!.bulkTransfer(
            UsbUtils.usbEndpointOut,
            cbw.array(),
            cbw.capacity(),
            3000
        )
        if(isWrite){
            subSendData()
        }
        return ret >= 0
    }

    fun scsiDPBCommandFirst(command:Byte,size:Byte) {
        val interfaceObj = UsbUtils.usbInterface
        if (interfaceObj == null) {
             Log.e("ScsiCommand", "scsiDPBCommandFirst: Interface is null, command aborted.")
            return
        }
        UsbUtils.usbDeviceConnection = UsbUtils.usbManager?.openDevice(UsbUtils.usbDevice)
        if (UsbUtils.usbDeviceConnection != null) {  //此處可能因為USB斷線產生null
//            UsbUtils.usbDeviceConnection?.claimInterface(UsbUtils.usbInterface, FORCE_CLAIM)
            UsbUtils.usbDeviceConnection?.claimInterface(interfaceObj, FORCE_CLAIM)
            val byteBuffer = ByteBuffer.allocate(16)
            /* ID */
            byteBuffer.put(0xC5.toByte())
            byteBuffer.put(0x07.toByte())
            byteBuffer.put(0x00.toByte())
            byteBuffer.put(0x00.toByte())
            byteBuffer.put(0x00.toByte())
            byteBuffer.put(0x00.toByte())
            byteBuffer.put(0x00.toByte())
            byteBuffer.put(0x00.toByte())
            byteBuffer.put(0x00.toByte())
            byteBuffer.put(size)
            byteBuffer.put(0x02.toByte())
            if(command==0xc8.toByte()||command==0xc7.toByte()||command==0xcc.toByte()){
                byteBuffer.put(0x03.toByte())
            }else{
                byteBuffer.put(0x01.toByte())
            }
            byteBuffer.put(command)
            byteBuffer.put(0x00.toByte())
            byteBuffer.put(0x00.toByte())
            byteBuffer.put(0x00.toByte())
            if(command==0xc8.toByte()||command==0xc7.toByte()||command==0xcc.toByte()){
                val ret = SendCommand(byteBuffer, true,size)
            }else{
                val ret = SendCommand(byteBuffer, false,size)
            }
        }
    }

    fun scsiDPBCommandSecond(command: Byte,size:Byte) {
        val interfaceObj = UsbUtils.usbInterface
        if (interfaceObj == null) {
             Log.e("ScsiCommand", "scsiDPBCommandSecond: Interface is null, command aborted.")
            return
        }
        UsbUtils.usbDeviceConnection = UsbUtils.usbManager?.openDevice(UsbUtils.usbDevice)
        if (UsbUtils.usbDeviceConnection != null) {  //此處可能因為USB斷線產生null
//            UsbUtils.usbDeviceConnection?.claimInterface(UsbUtils.usbInterface, FORCE_CLAIM)
            UsbUtils.usbDeviceConnection?.claimInterface(interfaceObj, FORCE_CLAIM)
            val byteBuffer = ByteBuffer.allocate(16)
            /* ID */
            byteBuffer.put(0xC5.toByte())
            byteBuffer.put(0x07.toByte())
            byteBuffer.put(0x00.toByte())
            byteBuffer.put(0x00.toByte())
            byteBuffer.put(0x00.toByte())
            byteBuffer.put(0x00.toByte())
            byteBuffer.put(0x00.toByte())
            byteBuffer.put(0x00.toByte())
            byteBuffer.put(0x00.toByte())
            byteBuffer.put(size)
            byteBuffer.put(0x02.toByte())
            byteBuffer.put(0x02.toByte())
            byteBuffer.put(command)
            byteBuffer.put(0x00.toByte())
            byteBuffer.put(0x00.toByte())
            byteBuffer.put(0x00.toByte())
            val ret = SendCommand(byteBuffer, false,size)
        }
    }

    private fun subSendData(){
        val byteBuffer = ByteBuffer.allocate(4)
        byteBuffer.put(0x00.toByte())
        byteBuffer.put(0x00.toByte())
        byteBuffer.put(0x00.toByte())
        byteBuffer.put(0x00.toByte())
        val ret2 = UsbUtils.usbDeviceConnection!!.bulkTransfer(
            UsbUtils.usbEndpointOut,
            byteBuffer.array(),
            byteBuffer.capacity(),
            3000
        )
        cmd_82h_csw_result  = UsbUtils.usbDeviceConnection!!.bulkTransfer(UsbUtils.usbEndpointIn, cmd_82h_csw.array(), cmd_82h_csw.capacity(), 3000)
    }
}