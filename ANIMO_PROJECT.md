# ANIMO — Evidence-Backed Project Record

This document is separate from any earlier project notes. Every claim about the
analysis target is tied to REA output from the APK supplied by the user at
`/sdcard/flipa/com.vblast.flipaclip.apk`. Claims that are not supported by that
output are labelled as such.

## 1. Analysis method and evidence

| Step | REA operation | Result |
|---|---|---|
| Package identity | `inspect-android-package` (REA 6.10.1, jadx-headless-mcp 0.7.1 JAR) | Evidence bundle `/root/rea-work/flipa-apk-evidence.json` |
| Class discovery | `search-android-classes` (same provider) | Per-query JSON under `/root/rea-work/classes/` |

The APK was never executed. Some class-name searches hit the provider's 120 s
deadline; those were retried with a longer deadline. A timeout is **not** proof
that no matching class exists.

### Target identity (observed)
- Package `com.vblast.flipaclip`, version 5.2.0 (code 989), minSdk 29, targetSdk 36
- 65,493 classes, 4,128 resources
- First-party activities: `StageActivity`, `StageActivityV2`, `SearchActivity`,
  `AiAudioActivity`, `AiAudioCloneActivity`
- First-party receiver: `ShareMediaReceiver` (`android.intent.action.SEND`)
- Notable permissions: `RECORD_AUDIO`, `INTERNET`, `GET_ACCOUNTS`,
  `USE_CREDENTIALS`, `POST_NOTIFICATIONS`, `FOREGROUND_SERVICE_MEDIA_PROCESSING`

## 2. Features confirmed by first-party class names

These are exact class names returned by REA; they establish that the named
modules/screens exist. They do **not** by themselves prove runtime behaviour.

### Drawing / brush system
- `com.vblast.fclib.canvas.tools.draw2.modifier.BrushModifierData`
- `com.vblast.fclib.canvas.tools.draw2.property.BrushProperty`,
  `FloatBrushProperty`, `IntBrushProperty`, `ColorListBrushProperty`,
  `ImageListBrushProperty`, `BlendModeListBrushProperty`, `ColorSource`,
  `ImageSource`
- `com.vblast.feature_brushes.data.database.BrushDatabase`, `BrushDatabase_Impl`
- `com.vblast.feature_brushes.presentation.BrushColorFragment`,
  `BrushListFragment`, `BrushSettingsFragment`
- `FragmentBrushPickerBinding`, `FragmentBrushListBinding`,
  `FragmentBrushSettingsBinding`, `FragmentBrushColorPickerBinding`

→ Confirmed: a persisted brush library with brush list, picker, settings and
brush colour picker screens, plus typed brush properties, colour lists, image
lists and blend modes. Animo currently has one round brush, an eraser, a size
slider and a fixed swatch palette. **Missing:** brush library/presets, image
brushes, blend modes, brush settings screen.

### Canvas tools
- `com.vblast.fclib.canvas.tools.DrawTool`, `EyeDropperTool`, `FloodFillTool`,
  `ImageTool`, `LassoTool`, `TextTool`, `TransformInterface`, `Tool`
- `com.vblast.fclib.fc2.tools.Fc2ToolManager`, `Fc2ToolType`, `Fc2Tool`,
  `Fc2DrawTool`, `Fc2EyeDropperTool`, `Fc2FloodFillTool`, `Fc2LassoTool`,
  `Fc2MoveTool`, `Fc2TextTool`, `Fc2FillMode`, `Fc2RulerType`,
  `Fc2TransformMode`, `transform.Fc2TransformControls`
- `com.vblast.feature_stage.presentation.view.tools.StageToolsMenuView`

→ Confirmed: draw, eyedropper, flood fill, image, lasso, text, move and
transform tools with a tool manager, fill modes, ruler and transform controls.
Animo has only brush and eraser. **Missing:** eyedropper, fill, image, lasso,
text, move/transform, ruler.

### Layers
- `com.vblast.fclib.layers.Layer`, `LayersManager`
- `com.vblast.feature_stage.presentation.layersettings.LayerSettingsFragment`,
  `LayerSettingsBlendModeFragment`, `LayerSettingsGlowColorFragment`,
  `LayersListFragment`
- `com.vblast.feature_studio.presentation.view.track.layer.LayerTrackView`,
  `trackheader.layer.LayerTrackHeaderView`, `minilayerpicker.MiniLayerPickerRowView`

→ Confirmed: a layers manager, layers list, layer settings with blend mode and
glow colour, and layer tracks in the studio timeline. Animo has layer
add/delete/select/visibility/opacity only. **Missing:** blend modes, glow colour,
layer settings screen, layer tracks.

### Colour picker
- Module `com.vblast.feature_color_picker.R$*` exists (anim, animator, array,
  attr, color, dimen, drawable, font, id, integer, interpolator, layout, mipmap,
  navigation, plurals, string, style, styleable, xml).

→ Confirmed: a dedicated colour-picker feature module. **Missing in Animo:** a
colour picker (only fixed swatches exist).

### Timeline / frames / studio
- `com.vblast.feature_stage.presentation.view.timeline.frames.FramesTimelineView`
  and `FramesTimelineLayoutManager`, `MinimalFramesTimelineView`
- `com.vblast.feature_stage.presentation.view.timeline.audio.AudioTimelineView`
  and `AudioTimelineLayoutManager`
- `com.vblast.feature_studio.presentation.view.timeline.normal.TimelineView`,
  `AddTrackItemButtonView`, `MiniTimelineView`
- `com.vblast.fclib.fc2.multitrack.Fc2KeyframeData`

→ Confirmed: frame timeline, audio timeline, multi-track studio timeline and
keyframe data. Animo has a numbered frame timeline and play/pause with FPS;
**missing:** audio timeline, multi-track timeline, keyframes.

### Projects / image editor / movie build
- `com.vblast.core_data.projects.data.worker.ImportProjectWorker`
- `com.vblast.fclib.fc2.project.Fc2ProjectEditor`, `Fc2ProjectSettings`
- `com.vblast.feature_projects.databinding.ActivityBuildMovieBinding`,
  `ActivityEditProjectBinding`, `ActivityImageEditorBinding`,
  `BgPickerPresetItemBinding`, `BgPickerSectionItemBinding`

→ Confirmed: project import/edit/settings, image editor, background picker and
a "build movie" screen. Animo has single-project save/load and PNG-frame export;
**missing:** project browser/import, image editor, background picker, movie build.

### Movie build and video import
- `com.vblast.feature_projects.presentation.buildmovie.BuildMovieActivity`,
  `BuildMovieFormatFragment`, `BuildMovieProgressFragment`,
  `BuildMovieSettingsFragment`, `service.BuildMovieService`
- `com.vblast.feature_movies.databinding.FragmentMoviesBinding`,
  `ViewholderMovieBinding`, `ViewholderMovieFilterBinding`,
  `presentation.EpoxyMovieController`
- `com.vblast.feature_stage.presentation.importvideo.ImportVideoActivity`,
  `ImportVideoFragment`, `view.VideoTrimControlsView`

→ Confirmed: a movie-build flow with format/settings/progress screens and a
background service, a movies library screen, and video import with trim
controls. Animo has no video import or movie build. **Missing in Animo:**
video import/trim, movie build with format selection and progress.

### Audio
- `com.vblast.audiolib.data.database.AudioLibDatabase`,
  `AudioLibDatabase_Impl`, `data.worker.DownloadAudioProductWorker`,
  `ActivityAudioLibraryBinding`, `FragmentAudioProductDetailsBinding`,
  `FragmentAudioProductsBinding`, `FragmentAudioSampleSearchBinding`
- `com.vblast.feature_import_audio.data.ImportAudioWorker`,
  `presentation.fragment.ImportAudioFragment`, `RecordAudioFragment`,
  `IncludeAudioImportWaveformBinding`, `IncludeTrimAudioControlsBinding`
- Activities from manifest: `AiAudioActivity`, `AiAudioCloneActivity`

→ Confirmed: audio library with database/download, audio import, recording,
waveform and trim controls, AI-audio screens. **Missing in Animo:** all audio.

### Clipboard
- `com.vblast.fclib.clipboard.Clipboard`, `ClipboardItem`, `ClipboardItemType`,
  `FramesClipboardItem`

→ Confirmed: clipboard with frame items. **Missing in Animo:** clipboard/copy-paste.

### Sharing
- `com.vblast.feature_share.data.YouTubeUploadWorker`,
  `ActivityShareMediaBinding`, `FragmentShareMediaOptionsBinding`,
  `FragmentShareMediaPrivacyBinding`, `FragmentShareMediaFormBinding`,
  `FragmentShareMediaUploadBinding`, `FragmentShareMediaCompleteBinding`
- Manifest receiver `ShareMediaReceiver` with `ACTION_SEND`

→ Confirmed: share flow with options/privacy/form/upload/complete stages and a
YouTube upload worker. Animo has a basic `ACTION_SEND` share of the PNG ZIP
(implemented from this evidence, commit 7aa92e1). **Missing:** rich share flow,
YouTube upload.

### Other confirmed modules
- `com.vblast.feature_startup.presentation.screens.tutorial.StartupTutorialFragment`
  → onboarding/tutorial exists. **Missing in Animo.**
- `com.vblast.feature_search.presentation.SearchActivity` (manifest) → search.
- `com.vblast.feature_flips.R$*` → "flips" module.
- `com.vblast.core_ui.presentation.component.timeline.*` → shared timeline UI.
- `com.vblast.feature_player.PlayerActivity`, `VimeoPlayerActivity`,
  `VimeoPlayerFragment` → dedicated playback/video-player screens.
- The `render` class-name query returned **zero** first-party matches;
  rendering is likely native and was not established by this class-name search.

## 3. Searches that did NOT produce supporting evidence

Bounded class-name searches (not proof of absence in resources or DEX strings):

- **Rigging / IK:** query `rig` returned only names containing "Trigger"
  (e.g. `PaywallTriggerAction`, `Fc2ChangeEventTrigger`) and `TextureOriginType`.
  No bone/IK/rig classes were observed.
- **Lip sync:** query `lip` matched substrings of `Clip`, `Clipboard`,
  `feature_flips`, etc. No lip-sync class was observed.
- **Vector shapes:** query `shape` returned only generic UI classes
  (`ShapeContainerView`, `ShapeImageButtonView`), not shape/vector editing.
- **Export:** query `export` returned zero class-name matches; the movie-build
  capability is instead evidenced by the `buildmovie` classes above.
- **GIF:** query `gif` returned zero class-name matches. No GIF-specific class
  was observed (this does not prove resources or native code lack GIF support).

## 4. Animo implementation status

Implemented (original C++/Kotlin, no copied code or assets):
- C++ engine: frames → layers → strokes, round-cap polygon rasterisation,
  eraser, layer opacity/visibility, onion skin with red/blue tint, undo/redo
  (40 snapshots), text save/load format, fixed 720x1280 buffer with dirty flag.
- JNI bridge for all of the above plus raw frame-buffer access.
- Kotlin/Compose: drawing canvas, brush/eraser, size slider, six swatches,
  layers, frame add/duplicate/delete/select, playback with FPS, onion toggle
  and opacity, undo/redo, save/load, PNG-ZIP export, `ACTION_SEND` share.
- GitHub Actions builds `app-debug.apk` on every push.

Not implemented, but now **evidenced** in the target (priority order for next
work):
1. Brush library/presets, brush settings, colour lists, blend modes.
2. Canvas tools: eyedropper, flood fill, lasso, text, image, move/transform, ruler.
3. Layer blend modes and glow colour.
4. Colour picker.
5. Clipboard with frame copy/paste.
6. Project browser/import and multiple projects.
7. Audio import/record/library with waveform and trim; audio timeline.
8. Multi-track studio timeline with keyframes.
9. Movie build with format/settings/progress and video import/trim.
10. Rich share flow, movies library and image editor/background picker.
11. Startup tutorial.

Not implemented and **not evidenced** in the target: skeletal rigging/IK,
dedicated lip-sync classes, vector shape editing. These should not be treated as
"missing FlipaClip features" on the basis of this analysis.

## 5. Build verification

Latest successful run: GitHub Actions run #7, commit `fcac9e1`,
`assembleDebug` + artifact upload both green.
`https://github.com/abhiproooo/Animo/actions/runs/46416275906`

## 6. Scope boundary

Animo is an original implementation of the **behaviours** identified above. It
does not contain the target's code, resources, icons, artwork, trademarks,
logo, or copied UI layouts. Analysis output is kept in `/root/rea-work/` and is
not part of the app.
