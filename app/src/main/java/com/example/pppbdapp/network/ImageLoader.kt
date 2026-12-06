package com.example.pppbdapp.network

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Handler
import android.os.Looper
import android.util.LruCache
import android.widget.ImageView
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.Executors

object ImageLoader {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val executor = Executors.newFixedThreadPool(4)
    private val memoryCache = object : LruCache<String, Bitmap>(16 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    fun load(
        imageView: ImageView,
        rawUrl: String?,
        placeholderResId: Int = 0,
        onLoaded: ((Boolean) -> Unit)? = null
    ) {
        val resolvedUrl = GriyaApi.resolveAssetUrl(imageView.context, rawUrl)
        imageView.tag = resolvedUrl

        if (resolvedUrl.isNullOrBlank()) {
            if (placeholderResId != 0) {
                imageView.setImageResource(placeholderResId)
            } else {
                imageView.setImageDrawable(null)
            }
            onLoaded?.invoke(false)
            return
        }

        memoryCache.get(resolvedUrl)?.let { cached ->
            imageView.setImageBitmap(cached)
            onLoaded?.invoke(true)
            return
        }

        if (placeholderResId != 0) {
            imageView.setImageResource(placeholderResId)
        }

        val cacheDir = File(imageView.context.cacheDir, "gk_img_cache").apply { mkdirs() }
        executor.execute {
            var bmp: Bitmap? = null
            try {
                val diskFile = File(cacheDir, sha256(resolvedUrl))
                if (diskFile.exists() && diskFile.length() > 0) {
                    bmp = decodeSampled(diskFile.readBytes(), 1080)
                }
                if (bmp == null) {
                    val conn = (URL(resolvedUrl).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 7000
                        readTimeout = 9000
                        instanceFollowRedirects = true
                    }
                    if (conn.responseCode in 200..299) {
                        val bytes = conn.inputStream.use { it.readBytes() }
                        if (bytes.isNotEmpty()) {
                            diskFile.writeBytes(bytes)
                            bmp = decodeSampled(bytes, 1080)
                        }
                    }
                    conn.disconnect()
                }
                if (bmp != null) {
                    memoryCache.put(resolvedUrl, bmp)
                }
            } catch (_: Exception) {
                bmp = null
            }

            mainHandler.post {
                if (imageView.tag == resolvedUrl) {
                    if (bmp != null) {
                        imageView.setImageBitmap(bmp)
                        onLoaded?.invoke(true)
                    } else {
                        if (placeholderResId != 0) {
                            imageView.setImageResource(placeholderResId)
                        }
                        onLoaded?.invoke(false)
                    }
                }
            }
        }
    }

    private fun decodeSampled(bytes: ByteArray, maxDim: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sample = 1
        while (bounds.outWidth / sample > maxDim || bounds.outHeight / sample > maxDim) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
    }

    private fun sha256(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return bytes.joinToString("") { "%02x".format(it) }
    }
}
