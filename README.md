# Resonance 3.0 — offline music + video player (Android)

Kotlin, Jetpack Compose, Media3/ExoPlayer, FFmpeg decoders (NextLib). No internet permission.

## Get the APK (GitHub Actions)
1. Create a GitHub repo, push this whole folder to `main`.
2. Repo -> Actions -> "Build APK" -> wait ~5 min.
3. Download artifact `Resonance-apk`, unzip, install `app-debug.apk`.

## Local build
Android Studio (Ladybug or newer) -> open folder -> Run. Or `gradle assembleDebug` (Gradle 8.9, JDK 17).

## Note
This source has not been compiled by the author of this bundle. If the first CI build fails, send the error log.
