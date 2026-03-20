package com.transcend.bcr.utils

import android.graphics.Bitmap
import android.util.LruCache


class ThumbnailCache(maxSizeBytes: Int) : LruCache<String, Bitmap>(maxSizeBytes) {

    override fun sizeOf(key: String, value: Bitmap): Int {
        return value.byteCount
    }
}