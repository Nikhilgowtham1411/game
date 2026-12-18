# Ghost Squad

A lightweight, offline-first Android companion prototype for BGMI practice and tactical review.

## Included in this version
- No sign-in, BGMI account, cloud backend, analytics SDK or password collection.
- Kotlin + Jetpack Compose Android app.
- Device Text-to-Speech with English and Telugu prompts (voice quality depends on installed Android TTS voices).
- Import a gameplay screenshot from the device.
- Manually place Enemy, Cover and Unsafe markers on the screenshot.
- Undo and clear markers; ask the voice assistant to read a marker-count tactical summary.
- Combat coaching prompts for cover discipline, recoil practice and squad coordination.
- GitHub Actions workflow to build a debug APK.

## Important limitations
This version does **not** perform automatic enemy recognition, automatic cover detection, live BGMI screen capture, automatic zone detection, or in-game overlay marking. The screenshot board is manually annotated by the player. Automatic recognition requires a validated on-device model and real gameplay test data; generic object detection cannot reliably identify BGMI enemies or tactical cover by itself.

## Fair-play and privacy
- No BGMI login or credential collection.
- No game memory/process access, injection, packet manipulation, automated aiming, firing, movement, looting or revive actions.
- Screenshot selection and annotations happen locally in the app.
- No third-party app can promise zero account-ban risk. Check BGMI's current rules before using any companion tool during live matches.

## Build
Open this repository in Android Studio with JDK 17 and Android SDK 35, sync Gradle, then run the `:app` configuration.

GitHub Actions builds a debug APK using Gradle 8.9 and uploads it as the `ghost-squad-debug` artifact when the workflow succeeds.

Minimum SDK: 23. Target SDK: 35.
