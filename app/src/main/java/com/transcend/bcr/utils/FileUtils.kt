package com.transcend.bcr.utils

import android.content.Context
import android.os.Build
import com.transcend.bcr.preference.AppPref
import java.io.File
import java.io.FileInputStream
import java.io.FileNotFoundException
import java.io.IOException
import java.lang.Exception
import java.math.BigInteger
import java.security.MessageDigest
import java.security.NoSuchAlgorithmException

object FileUtils {
    fun calculateMD5(file: File): String? {
        val digest = try {
            MessageDigest.getInstance("MD5")
        } catch (e: NoSuchAlgorithmException) {
            return null
        }
        val inputStream = try {
            FileInputStream(file)
        } catch (e: FileNotFoundException) {
            return null
        }
        val buffer = ByteArray(8192 * 2)
        var read: Int
        return try {
            while (inputStream.read(buffer).also { read = it } > 0) {
                digest.update(buffer, 0, read)
            }
            val md5sum = digest.digest()
            val bigInt = BigInteger(1, md5sum)
            var output = bigInt.toString(16)
            // Fill to 32 chars
            output = String.format("%32s", output).replace(' ', '0')
            output
        } catch (e: IOException) {
            throw RuntimeException("Unable to process file for MD5", e)
        } finally {
            try {
                inputStream.close()
            } catch (e: IOException) {

            }
        }
    }

    fun useMediaStoreAPI(context: Context): Boolean {
        return SDKUtils.isOverQ() && !useLegacyDownload(context)
    }

    private fun useLegacyDownload(context: Context): Boolean {
        /** There is a great possibility of incomplete downloaded files by using uri on sony/Android One phones */
        return (Build.MANUFACTURER.lowercase().contains("sony") || SDKUtils.isAndroidOne()) && AppPref.hasIncompleteDownload(context)
    }

    fun getBytes(size: String): Long {
        return try {
            if (size.contains("MB")) {
                val mb = size.trim().replace("MB", "").toLong()
                mb * 1024 *1024
            }  else if (size.contains("KB")) {
                val kb = size.trim().replace("KB", "").toLong()
                kb * 1024
            } else {
                size.trim().replace("B", "").toLong()
            }
        } catch (e: Exception) {
            0L
        }
    }
}