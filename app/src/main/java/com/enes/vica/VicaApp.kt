package com.enes.vica

import android.app.Application
import com.enes.vica.audio.AudioController
import com.enes.vica.data.AppPrefs
import com.enes.vica.data.LibraryStore
import com.enes.vica.data.LyricsService
import com.enes.vica.youtube.DownloadManager

class VicaApp : Application() {
    override fun onCreate() {
        super.onCreate()
        AppPrefs.init(this)
        LyricsService.init(this)
        LibraryStore.init(this)
        AudioController.init(this)
        DownloadManager.init(this)
    }
}
