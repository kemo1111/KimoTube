# KimoTube

An ad-free Android app for watching YouTube, with a home feed, search and a player.
Kotlin, Jetpack Compose and Material 3, on top of
[NewPipe Extractor](https://github.com/TeamNewPipe/NewPipeExtractor) for data and stream URLs
and [AndroidX Media3](https://developer.android.com/media/media3) (ExoPlayer) for playback.

The look follows YouTube's dark theme closely (near-black background, white text, red accent,
rounded thumbnails, the same kind of card and typographic hierarchy) but every asset and the name
are the app's own: no Google logo, no YouTube wordmark, no trademarked artwork.

## What works in this first version

- **Home**: a scrollable feed of video cards (thumbnail, duration, title, channel, views, age) built
  from YouTube's trending kiosk, with endless scrolling. If trending is unavailable, it falls back to
  a search feed so the screen is never empty.
- **Search**: the top bar turns into a search field; results scroll and paginate. The category chips
  (Music, Gaming, News, ...) run a search for that topic.
- **Watch**: tap any card to open the watch screen: 16:9 player, title, views and age, channel row
  with a Subscribe button, action row, description and a related-videos list you can keep tapping
  through. Playback is ad-free and tries HLS first, then DASH, then a muxed progressive stream.
- **Shorts** and **Subscriptions** are placeholders for now.

## Build

Requirements: JDK 17 or newer, Android SDK platform 35 (build-tools 35.0.0).

```bash
# from the repository root
./gradlew :app:assembleDebug
```

The debug APK lands in `app/build/outputs/apk/debug/app-debug.apk`. Install it on a device with
Android 8.0 (API 26) or newer:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Point Gradle at your SDK either with `ANDROID_HOME` or a `local.properties` file:

```properties
sdk.dir=/path/to/Android/Sdk
```

### Continuous integration

`.github/workflows/build.yml` builds the debug APK on every push to `main` (and on manual dispatch)
and uploads it as the build artifact `KimoTube-debug-apk`. Open the run under the repository's
**Actions** tab and download the artifact from its summary page.

## How it is put together

```
app/src/main/java/com/kemo1111/kimotube/
├── KimoTubeApp.kt              initialises NewPipe Extractor once per process
├── MainActivity.kt             single activity, hosts the Compose UI
├── data/
│   ├── NewPipeDownloader.kt    HttpURLConnection downloader for the extractor
│   ├── YouTubeRepository.kt    trending, search, pagination, stream URLs, related videos
│   ├── Models.kt               feed / video models used by the UI
│   └── Formatters.kt           view counts and durations
└── ui/
    ├── MainViewModel.kt        feed and watch state
    ├── KimoTubeRoot.kt         tabs, search mode, navigation
    ├── components/             top bar, bottom bar, video cards, player
    └── screens/                home, search, watch, placeholders
```

Data and stream URLs come from NewPipe Extractor (`com.github.TeamNewPipe:NewPipeExtractor` from
JitPack, the library's published coordinate); playback is Media3 ExoPlayer with a browser user agent
so the stream servers serve the app.

## Known limits

- No YouTube sign-in, so no personal subscriptions, watch history or playlists.
- YouTube sometimes asks a client to prove it is not a bot (a "PoToken" challenge). This version does
  not implement a token provider, so some videos or sessions may fail to resolve a stream. Retrying
  later usually works.
- Age-restricted, members-only and live videos are not handled.
- No quality picker; the player takes the manifest YouTube offers and adapts.
- Only the debug build is set up. A release build would need your own signing key.

## Licence

GPL-3.0-or-later. NewPipe Extractor is GPL-3.0, so apps that use it must be too. See `LICENSE`.
