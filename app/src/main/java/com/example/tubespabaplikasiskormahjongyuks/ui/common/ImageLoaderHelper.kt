package com.example.tubespabaplikasiskormahjongyuks.ui.common

import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.ImageView

/**
 * Helper ringan untuk memuat gambar lokal dari Uri galeri ke ImageView (Banner Event & Foto Profil).
 */
object ImageLoaderHelper {
    fun loadUriInto(imageView: ImageView, uriString: String?): Boolean {
        if (uriString.isNullOrBlank()) {
            imageView.setImageDrawable(null)
            return false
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
}
