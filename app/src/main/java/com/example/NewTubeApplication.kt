package com.example

import android.app.Application
import android.graphics.Bitmap
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/**
 * Configures a low-RAM friendly Coil ImageLoader with bounded caches and limited concurrent requests.
 */
class NewTubeApplication : Application(), ImageLoaderFactory {
  override fun newImageLoader(): ImageLoader {
    val dispatcher = Dispatcher().apply {
      maxRequests = 8
      maxRequestsPerHost = 4
    }
    val okHttpClient = OkHttpClient.Builder()
      .dispatcher(dispatcher)
      .connectTimeout(10, TimeUnit.SECONDS)
      .readTimeout(12, TimeUnit.SECONDS)
      .build()

    return ImageLoader.Builder(this)
      .okHttpClient(okHttpClient)
      .memoryCache {
        MemoryCache.Builder(this)
          .maxSizePercent(0.15)
          .build()
      }
      .diskCache {
        DiskCache.Builder()
          .directory(cacheDir.resolve("image_cache"))
          .maxSizeBytes(48L * 1024L * 1024L)
          .build()
      }
      .bitmapConfig(Bitmap.Config.RGB_565)
      .allowHardware(true)
      .crossfade(false)
      .build()
  }
}
