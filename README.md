# Resonance — offline music + video player (Android)

No internet permission. Kotlin, Jetpack Compose, Media3/ExoPlayer, FFmpeg decoders (NextLib).

## Get the APK (GitHub Actions)
1. Create a GitHub repo, push this whole folder to `main`.
2. Repo -> Actions -> "Build APK" -> wait ~5 min.
3. Download artifact `Resonance-apk`, unzip, install `app-debug.apk` (allow unknown apps once).

## Local build
Android Studio (Ladybug or newer) -> open folder -> Run. Or `gradle assembleDebug` (Gradle 8.9, JDK 17).
