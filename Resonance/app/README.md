# Resonance — offline Android music player

Kotlin + Jetpack Compose + Media3 (ExoPlayer). No internet permission at all.

## Build the APK (easiest: GitHub Actions)
1. Create a new GitHub repo, push this whole folder to `main`.
2. Open the repo -> Actions -> "Build APK" -> wait ~4 min.
3. Download artifact `Resonance-apk` -> unzip -> install `app-debug.apk` on your phone
   (allow "install unknown apps" once).

## Or build locally
Open the folder in Android Studio (Koala+), let Gradle sync, press Run. Or: `gradle assembleDebug`
(Gradle 8.9, JDK 17, Android SDK 34).
