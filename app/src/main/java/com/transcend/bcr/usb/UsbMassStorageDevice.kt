package com.transcend.bcr.usb


import android.content.Context
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbEndpoint
import android.hardware.usb.UsbManager
import android.util.Log
import kotlin.jvm.java

class UsbMassStorageDevice(
    /**
     * This returns the [android.hardware.usb.UsbDevice] which can be used
     * to request permission for communication.
     *
     * @return Underlying [android.hardware.usb.UsbDevice] used for
     * communication.
     */
    val usbDevice: UsbDevice
) {

    companion object {

        private val TAG = UsbMassStorageDevice::class.java.simpleName

        /**
         * subclass 6 means that the usb mass storage device implements the SCSI
         * transparent command set
         */
        private const val INTERFACE_SUBCLASS = 6

        /**
         * protocol 80 means the communication happens only via bulk transfers
         */
        private const val INTERFACE_PROTOCOL = 80

        @JvmStatic
        fun UsbDevice.getMassStorageDevices(context: Context): List<UsbMassStorageDevice> {
            return (0 until this.interfaceCount)
                .map { getInterface(it) }
                .filter {
                    // we currently only support SCSI transparent command set with
                    // bulk transfers only!
                    it.interfaceClass == UsbConstants.USB_CLASS_MASS_STORAGE
                            && it.interfaceSubclass == INTERFACE_SUBCLASS
                            && it.interfaceProtocol == INTERFACE_PROTOCOL
                }
                .map { usbInterface ->
                    Log.i(TAG, "Found usb interface: $usbInterface")

                    // Every mass storage device has exactly two endpoints
                    // One IN and one OUT endpoint
                    val endpointCount = usbInterface.endpointCount
                    if (endpointCount != 2) {
                        Log.w(TAG, "Interface endpoint count != 2")
                    }

                    var outEndpoint: UsbEndpoint? = null
                    var inEndpoint: UsbEndpoint? = null

                    for (j in 0 until endpointCount) {
                        val endpoint = usbInterface.getEndpoint(j)
                        Log.i(TAG, "Found usb endpoint: $endpoint")
                        if (endpoint.type == UsbConstants.USB_ENDPOINT_XFER_BULK) {
                            if (endpoint.direction == UsbConstants.USB_DIR_OUT) {
                                outEndpoint = endpoint
                            } else {
                                inEndpoint = endpoint
                            }
                        }
                    }

                    if (outEndpoint == null || inEndpoint == null) {
                        Log.e(
                            TAG,
                            "Not all needed endpoints found. In: ${outEndpoint != null}, Out: ${outEndpoint != null}"
                        )
                        return@map null
                    }

                    return@map UsbMassStorageDevice(
                        this
                    )
                }
                .filterNotNull()
        }

        /**
         * This method iterates through all connected USB devices and searches for
         * mass storage devices.
         *
         * @param context
         * Context to get the [UsbManager]
         * @return An array of suitable mass storage devices or an empty array if
         * none could be found.
         */
        @JvmStatic
        fun getMassStorageDevices(context: Context): Array<UsbMassStorageDevice> {
            val usbManager = context.getSystemService(Context.USB_SERVICE) as UsbManager

            return usbManager.deviceList
                .map {
                    val device = it.value
                    Log.i(TAG, "found usb device: $it")
                    device.getMassStorageDevices(context)
                }
                .flatten()
                .toTypedArray()
        }
    }
}
