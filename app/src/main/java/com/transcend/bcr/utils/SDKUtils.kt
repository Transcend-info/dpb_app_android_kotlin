package com.transcend.bcr.utils

import android.os.Build

class SDKUtils {
    companion object {
        fun isOverT(): Boolean {
            return Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
        }

        fun isOverS(): Boolean {
            return Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
        }

        fun isOverQ(): Boolean {
            return Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
        }

        fun isBelowO(): Boolean {
            return Build.VERSION_CODES.O > Build.VERSION.SDK_INT
        }

        fun isOverN(): Boolean {
            return Build.VERSION.SDK_INT >= Build.VERSION_CODES.N
        }

        fun isOverM(): Boolean {
            return Build.VERSION.SDK_INT >= Build.VERSION_CODES.M
        }

        fun isOverL(): Boolean {
            return Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP
        }

        fun isOver14(): Boolean {
            return Build.VERSION.SDK_INT >= Build.VERSION_CODES.ICE_CREAM_SANDWICH_MR1
        }

        fun isAndroidOne(): Boolean {
            val brand = Build.MANUFACTURER.lowercase()
            val model = Build.MODEL
            return brand.contains("google") ||
                    brand.contains("nokia") ||
                    brand.contains("general mobile") ||
                    (
                        (brand.contains("xiaomi") && model.contains("Mi A2")) ||
                        (brand.contains("xiaomi") && model.contains("Mi A3")) ||
                        (brand.contains("htc") && model.contains("HTC U11 Life")) ||
                        (brand.contains("htc") && model.contains("HTC U11 life")) ||
                        (brand.contains("lge") && model.contains("LM-Q910")) ||
                        (brand.contains("motorola") && model.contains("motorola one")) ||
                        (brand.contains("motorola") && model.contains("Motorola One Power")) ||
                        (brand.contains("motorola") && model.contains("moto x4")) ||
                        (brand.contains("sharp") && model.contains("S1")) ||
                        (brand.contains("sharp") && model.contains("S2")))
        }
    }
}