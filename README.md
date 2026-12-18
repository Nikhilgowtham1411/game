# Ghost Squad

A lightweight, offline-first Android companion prototype for BGMI practice and combat awareness.

## Current prototype
- No sign-in, account, cloud backend, analytics SDK or BGMI credentials.
- Kotlin + Jetpack Compose UI.
- Android TextToSpeech coaching prompts (English and Telugu; installed device voices determine language quality).
- User-triggered Android screen-capture permission entry point.
- Position/cover reminders, recoil practice prompts and squad-coordination reminders.
- Designed with a low-dependency footprint for testing on older Android phones such as Realme 6.

## Important current limitation
This is an initial app shell, not a finished live computer-vision assistant. The screen-capture permission flow only requests Android consent and reports the result; it does not yet capture frames, detect enemies, generate screen markers, or infer cover/zone positions. Those require a separately implemented and tested on-device vision pipeline.

## Fair-play and privacy boundaries
- No BGMI login or credential collection.
- No game memory/process access, injection, packet manipulation, automated aiming, firing, movement, looting, or revive actions.
- Screen capture is opt-in and user initiated.
- Third-party overlays or screen capture may still be subject to game/platform rules; no zero-ban-risk guarantee is made. Check current BGMI rules before using capture/overlay features during live matches.
- Coaching and markers must be based only on information legitimately visible to the player.

## Build
Open this repository in Android Studio (JDK 17, Android SDK 35), allow Gradle sync, then run the `:app` configuration on an Android device.

Minimum SDK: 23. Target SDK: 35.
