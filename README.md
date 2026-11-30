# Animo

An original, clean-room 2D frame-by-frame animation app for Android. The UI is
Kotlin + Jetpack Compose; the document model, stroke rasterisation, onion-skin
compositing, history and file I/O are implemented in C++ and reached through
JNI.

No third-party app code, assets, branding or network APIs are used.

## Features (v1)

- Freehand drawing and erasing with adjustable brush size and colour palette
- Frame-by-frame workflow: add, duplicate, delete and select frames
- Playback with adjustable FPS (event-driven; no background render loop)
- Onion skinning of previous/next frames with tint and adjustable opacity
- Multiple layers with visibility, opacity, add/delete and selection
- Undo/redo (up to 40 document snapshots)
- Save/load project as a portable text document in app-private storage
- Export frames as a ZIP of PNG images

## Architecture

```
app/src/main/cpp/animo.h        C++ document model and engine API
app/src/main/cpp/animo.cpp      Rasteriser, compositor, history, serialisation
app/src/main/cpp/animo-jni.cpp  JNI bridge
app/src/main/java/com/animo/
    Native.kt                   JNI declarations
    AnimoView.kt                Touch input + frame buffer blit
    MainActivity.kt             Compose UI and playback driver
```

The C++ engine keeps one fixed-size RGBA buffer (720x1280) and only recomposites
it when its dirty flag is set, so idle frames cost nothing.

## Building

Push to `main` (or use the Actions "Run workflow" button). The workflow in
`.github/workflows/build.yml` installs JDK 17, Android SDK 34, NDK 26.1 and
CMake 3.22, runs `./gradlew assembleDebug`, and uploads `app-debug.apk` as a
downloadable artifact.
