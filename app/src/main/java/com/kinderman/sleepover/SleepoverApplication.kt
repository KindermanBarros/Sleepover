package com.kinderman.sleepover

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import com.kinderman.sleepover.feature.home.di.homeModule
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin

class SleepoverApplication : Application(), ImageLoaderFactory {
    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidContext(this@SleepoverApplication)
            modules(homeModule(this@SleepoverApplication, getString(R.string.default_web_client_id), getString(R.string.omdb_key)) {
                resources.openRawResource(R.raw.tmdb_api_read_token).bufferedReader().use { it.readText().trim() }
            })
        }
    }

    override fun newImageLoader() = ImageLoader.Builder(this)
        .diskCache {
            DiskCache.Builder().directory(cacheDir.resolve("posters"))
                .maxSizeBytes(500_000_000L).build()
        }.build()
}
