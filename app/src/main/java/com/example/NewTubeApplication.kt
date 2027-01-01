package com.example

import android.app.Application
import android.graphics.Bitmap
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.liskovsoft.sharedutils.prefs.GlobalPreferences
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/**
 * Initializes SharedModules GlobalPreferences and configures a low-RAM friendly Coil ImageLoader.
 */
class NewTubeApplication : Application(), ImageLoaderFactory {
  override fun onCreate() {
    super.onCreate()
    GlobalPreferences.instance(this)
  }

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
