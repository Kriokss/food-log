# Food Log (Yemek Günlüğü)

A small, ad-free calorie tracker for Android 13 and newer (arm64), in English and Turkish.

- Type a food in, or take or pick a photo: Gemini lists every food in it with calories and macros.
- Daily goal and deficit worked out from your height, weight, age and activity.
- Steps are counted in the background and added to the calories you burn.
- 7 and 30 day progress, weight line and CSV export.

The log stays in a database on the phone. Photos are sent to the Gemini API only when you ask for an estimate.

## How it is built

- `core/`: Rust. Calculations, SQLite storage, Gemini requests and parsing.
- `app/`: Kotlin and Jetpack Compose. The screens, camera, network and step counter.

## Build

You need JDK 17, Gradle 9.9.4, Android SDK 37.1, NDK 30.0.16248370, and Rust with the Android target:

```
rustup target add aarch64-linux-android
gradle :app:assembleRelease
```

Set `ANDROID_HOME` to the SDK folder first. The APK lands in `app/build/outputs/apk/release/`. It is signed with the debug key, so use your own key before publishing it.

Tests for the core: `cd core && cargo test --lib`

## Gemini key

No key is included. Enter your own under Settings in the app.
