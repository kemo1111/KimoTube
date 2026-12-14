package com.kemo1111.kimotube

import android.app.Application
import com.kemo1111.kimotube.data.NewPipeDownloader
import com.kemo1111.kimotube.data.Downloads
import com.kemo1111.kimotube.data.History
import com.kemo1111.kimotube.data.Playlists
import com.kemo1111.kimotube.data.Settings
import com.kemo1111.kimotube.data.Subscriptions
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.localization.ContentCountry
import org.schabi.newpipe.extractor.localization.Localization
import java.util.Locale

class KimoTubeApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Settings.init(this)
        Subscriptions.init(this)
        History.init(this)
        Playlists.init(this)
        Downloads.init(this)
        val locale = Locale.getDefault()
        val language = locale.language.ifBlank { "en" }
        val country = locale.country.ifBlank { "US" }
        NewPipe.init(
            NewPipeDownloader(),
            Localization(language, country),
            ContentCountry(country)
        )
    }
}
