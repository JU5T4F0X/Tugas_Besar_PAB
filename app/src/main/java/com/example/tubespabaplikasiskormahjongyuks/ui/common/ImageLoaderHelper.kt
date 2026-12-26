package com.example.tubespabaplikasiskormahjongyuks.ui.common

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.LruCache
import android.view.View
import android.widget.ImageView
import java.io.File
import java.io.FileOutputStream
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

/**
 * Helper pemuat gambar baik dari Uri galeri lokal maupun URL HTTP backend Express (/uploads/...).
 * Menggunakan 127.0.0.1:3000 (ADB reverse) dengan fallback otomatis ke 10.0.2.2:3000.
 */
object ImageLoaderHelper {

    private val memoryCache by lazy { LruCache<String, Bitmap>(30) }
    private val ioExecutor by lazy { Executors.newFixedThreadPool(3) }
    private val mainHandler by lazy { Handler(Looper.getMainLooper()) }

    fun normalizeForEmulator(rawUrl: String): String =
        rawUrl.replace("http://localhost:", "http://127.0.0.1:")

    fun loadUriInto(
        imageView: ImageView,
        uriString: String?,
        fallbackView: View? = null,
    ): Boolean {
        if (uriString.isNullOrBlank()) {
            imageView.tag = null
            imageView.setImageDrawable(null)
            return false
        }

        if (uriString.startsWith("http://") || uriString.startsWith("https://")) {
            val resolvedUrl = normalizeForEmulator(uriString)
            imageView.tag = resolvedUrl

            val cached = memoryCache.get(resolvedUrl)
            if (cached != null) {
                imageView.setImageBitmap(cached)
                imageView.visibility = View.VISIBLE
                fallbackView?.visibility = View.GONE
                return true
            }

            ioExecutor.execute {
                val downloaded = downloadBitmapWithFallback(resolvedUrl)
                if (downloaded != null) {
                    memoryCache.put(resolvedUrl, downloaded)
                    mainHandler.post {
                        if (imageView.tag == resolvedUrl) {
                            imageView.setImageBitmap(downloaded)
                            imageView.visibility = View.VISIBLE
                            fallbackView?.visibility = View.GONE
                        }
                    }
                }
            }
            return true
        }

        return runCatching {
            val uri = Uri.parse(uriString)
            val bitmap = imageView.context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream)
            }
            if (bitmap != null) {
                imageView.setImageBitmap(bitmap)
                true
            } else {
                imageView.setImageDrawable(null)
                false
            }
        }.getOrElse {
            imageView.setImageDrawable(null)
            false
        }
    }

    private fun downloadBitmapWithFallback(primaryUrl: String): Bitmap? {
        return try {
            openAndDecode(primaryUrl)
        } catch (_: ConnectException) {
            if (primaryUrl.contains("127.0.0.1:")) {
                runCatching {
                    openAndDecode(primaryUrl.replace("127.0.0.1:", "10.0.2.2:"))
                }.getOrNull()
            } else {
                null
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun openAndDecode(urlStr: String): Bitmap? {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            connectTimeout = 5_000
            readTimeout = 5_000
        }
        return conn.inputStream.use { stream -> BitmapFactory.decodeStream(stream) }
    }

    fun copyUriToTempFile(context: Context, uriString: String, prefix: String): File? {
        if (uriString.startsWith("http://") || uriString.startsWith("https://")) return null
        return runCatching {
            val uri = Uri.parse(uriString)
            val mime = context.contentResolver.getType(uri) ?: "image/jpeg"
            val ext = when {
                mime.contains("png") -> ".png"
                mime.contains("webp") -> ".webp"
                else -> ".jpg"
            }
            val tempFile = File.createTempFile(prefix, ext, context.cacheDir)
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(tempFile).use { output ->
                    input.copyTo(output)
                }
            }
            tempFile
        }.getOrNull()
    }
}
