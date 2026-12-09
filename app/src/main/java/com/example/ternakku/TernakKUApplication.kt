package com.example.ternakku

import android.app.Application
import com.example.ternakku.di.AppContainer
import com.example.ternakku.di.DefaultAppContainer

/**
 * Application class TernakKU yang memegang satu instance [AppContainer]
 * selama siklus hidup proses aplikasi.
 *
 * Seluruh dependensi berat di dalam [DefaultAppContainer] diinisialisasi secara lazy,
 * sehingga [onCreate] tetap ringan, non-blocking, dan tidak pernah menggunakan `runBlocking`.
 */
class TernakKUApplication : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = DefaultAppContainer(context = this)
    }
}
