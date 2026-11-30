# Animo — Project State

Animo is an **original, clean-room 2D frame animation app for Android**. Kotlin +
Jetpack Compose for the shell, a C++ engine for all drawing/document work, reached
through JNI. It is built entirely by GitHub Actions; no local Android SDK is
needed.

No third-party app's code, artwork, branding, trademarks or network APIs were
copied into this repository.

## REA analysis that was performed

Tool: REA 6.10.1 (`inspect-android-package`) with the caller-supplied
`jadx-headless-mcp` 0.7.1 JAR, on the user-provided APK at
`/sdcard/flipa/com.vblast.flipaclip.apk`.

Observed evidence (static only; the APK was never executed):
- Package: `com.vblast.flipaclip`, 65,493 classes, 4,128 resources.
- First-party components: `StageActivity`, `StageActivityV2` (the editor),
  `SearchActivity`, `AiAudioActivity`, `AiAudioCloneActivity`, and a
  `ShareMediaReceiver`.
- Remaining manifest components are advertising/analytics/SDK providers.

Conclusions used in design (behavioral, not code or visual):
- A frame-based drawing "stage" is the core workflow → implemented as our canvas
  plus frame timeline.
- Media sharing is a useful capability → implemented as PNG-sequence ZIP export.
- Search/discover, AI audio and loading-branding were deliberately **not**
  implemented, per the user's own scope note.

Evidence bundle: `/root/rea-work/flipa-apk-evidence.json` (local analysis
artifact, not part of the app).

## What is done (v1, commit 4496e65 + UI polish)

### C++ core (`app/src/main/cpp/`)
- Document model: frames → layers → strokes, with point lists.
- Software rasteriser: round-capped thick polylines with coverage antialiasing,
  plus an eraser mode.
- Compositing: bottom-to-top layer alpha blending with per-layer opacity and
  visibility; previous/next frame onion skin with red/blue tint and adjustable
  opacity.
- Fixed 720x1280 RGBA frame buffer; recomposition only when a dirty flag is set
  (event-driven, no idle render loop).
- History: up to 40 document snapshots, undo/redo.
- Serialisation: portable text save/load format (`ANIMO1`).
- JNI bridge covering strokes, frames, layers, onion skin, FPS, history,
  save/load and raw frame-buffer access.

### Kotlin shell (`app/src/main/java/com/animo/`)
- `AnimoView`: touch → document coordinate mapping, buffer blit to a Bitmap.
- Compose UI: dark theme with green/blue accents (original design), brush/eraser
  toggle, six-colour palette, brush-size slider, clear-layer, layer add/delete/
  select/visibility/opacity, frame add/duplicate/delete/select, play/pause with
  adjustable FPS, onion-skin toggle and opacity slider, undo/redo, save/load and
  PNG-sequence ZIP export.
- `build.yml`: ubuntu-latest, JDK 17, SDK 34, NDK 26.1, CMake 3.22, uploads
  `animo-debug-apk`.

Verified: GitHub Actions run #1 completed successfully and produced the APK
artifact.

## What is missing / not implemented

Intentionally excluded, or left for later phases:

- **Visual imitation of any existing app.** The UI is an original design. It does
  not reproduce another product's look, layouts, icons, artwork, fonts or
  branding. "Same feel" was interpreted as equivalent *functionality*, not
  copied visual identity.
- **Video export** (MP4/GIF/WebM). Current export is a ZIP of PNG frames.
- **Audio**: no sound tracks, lip sync, or AI-audio features.
- **Vector tools**: no Bezier shape editing, fills, or shape primitives — strokes
  are rasterised point paths.
- **Skeletal rigging / IK**: not in this project.
- **Pressure-sensitive input / stylus tilt**: pressure is stored but fixed at 1.
- **Brush presets** (pencil/marker/airbrush textures) beyond one round brush.
- **Reference images, colour picker, asset library, project browser**.
- **Cloud sync, accounts, social/discover/feed, ads, analytics**.
- **Onboarding / animated loading screen**.
- **Tablet-specific layout**; the UI uses a single responsive column.
- **Automated tests**; verification is a successful CI build plus manual use.

## Next steps if desired

1. Add animated GIF or MP4 export (MediaCodec / native encoder).
2. Add a real brush engine with presets and pressure handling.
3. Add vector shape layers and a colour picker.
4. Add a project browser with multiple saved documents.
5. Add a tablet layout with docked side panels.

## Build

Push to `main`. `.github/workflows/build.yml` builds `assembleDebug` and uploads
`app-debug.apk` as the `animo-debug-apk` artifact.
