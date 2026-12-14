package com.kemo1111.kimotube

import android.app.Application
import com.kemo1111.kimotube.data.NewPipeDownloader
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.localization.ContentCountry
import org.schabi.newpipe.extractor.localization.Localization
import java.util.Locale

class KimoTubeApp : Application() {
    override fun onCreate() {
        super.onCreate()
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
