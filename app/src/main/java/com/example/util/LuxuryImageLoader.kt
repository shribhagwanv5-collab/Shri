package com.example.util

import android.content.Context
import android.graphics.Bitmap
import coil.Coil
import coil.ImageLoader
import coil.disk.DiskCache
import coil.memory.MemoryCache
import java.util.concurrent.atomic.AtomicBoolean

object LuxuryImageLoader {
    private val initialized = AtomicBoolean(false)

    fun ensureInitialized(context: Context) {
        if (!initialized.compareAndSet(false, true)) return
        val appContext = context.applicationContext
        val loader = ImageLoader.Builder(appContext)
            .memoryCache {
                MemoryCache.Builder(appContext)
                    .maxSizePercent(0.24)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(appContext.cacheDir.resolve("coil_luxury_cache"))
                    .maxSizeBytes(12L * 1024L * 1024L)
                    .build()
            }
            .bitmapConfig(Bitmap.Config.RGB_565)
            .allowHardware(true)
            .crossfade(false)
            .build()
        Coil.setImageLoader(loader)
    }

    fun clearDiskCache(context: Context) {
        try {
            val cacheDir = context.applicationContext.cacheDir.resolve("coil_luxury_cache")
            if (cacheDir.exists()) {
                cacheDir.deleteRecursively()
            }
            Coil.imageLoader(context.applicationContext).memoryCache?.clear()
        } catch (_: Exception) {
        }
    }
}
