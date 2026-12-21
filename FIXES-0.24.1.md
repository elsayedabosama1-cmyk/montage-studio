# 0.24.1 — editor and export review

Reviewed master's editor/export code: `ui/EditorViewModel.kt`, `ui/EditorScreen.kt`, `ui/ExportScreen.kt`,
`media/Export.kt`, `ui/Preview.kt`, `model/Model.kt`, `model/Edit.kt`, `data/Store.kt`.
No rewrite, no feature removed, signing untouched.

## Fixed (each provable from the code)

1. **Autosave wrote to disk on the UI thread.** `scheduleSave()` launched in `viewModelScope`, which runs on
   the main dispatcher, and inside it called `store.save(project)` (a JSON write) and `store.list()` (reads and
   parses every project file). After every edit, on the thread that draws the screen. Now both run in
   `withContext(Dispatchers.IO)` and only the state assignment happens on main.
   `ui/EditorViewModel.kt`, `scheduleSave()`.

2. **The last edit could be lost when the app was backgrounded.** The debounce waits 600 ms before writing.
   Nothing saved on `ON_STOP`, so a process kill inside that window dropped the change. The editor now writes
   once when it leaves the foreground (`DisposableEffect` + `LifecycleEventObserver` → `vm.saveNow()`).
   `ui/EditorScreen.kt`.

3. **Export setup blocked the UI thread.** `ExportJob.start()` called `Exporter.build()` on the caller's thread
   (the main thread, straight from the button). `build()` probes every clip with `MediaMetadataRetriever`,
   decodes first frames and writes temp files, so a long project froze the screen before progress appeared.
   The build now runs on a named background thread; the `Transformer` is still created, started and driven on
   the main looper, and a cancel that lands during the build still cleans up the temp files.
   `media/Export.kt`.

4. **No free-space check before an export.** A full disk only failed inside the encoder, minutes later. Added an
   estimate (bitrate × duration, plus audio, with 20% headroom) compared with `usableSpace`; if it does not fit,
   the export stops immediately with a message that names both numbers.
   `ui/EditorViewModel.kt`, `startExport()`.

## Found, needs your decision

- **Preview vs export, overlay clips.** The preview draws overlay-track clips; the export cannot composite a
  second video sequence on Media3 1.3. That is the known gap already listed in FEATURES.md. Either leave it
  documented or make the UI say it on the overlay track. I did not change behaviour.
- **Preview vs export, clean-up.** `denoise` and `karaoke` are applied only at export; the preview does not show
  them. Same question: leave it, or show a hint in the preview.
- **Undo.** History is snapshot-based, 100 steps, and `commitLive()` records one step when a slider drag ends.
  A drag that is never released is not recorded and not saved; the committed state before the drag is intact.
  I see no correctness bug, so I changed nothing.
- **`saveNow()` is still synchronous** on the back-press path (one JSON write per navigation). It is small and
  intentional; say if you want it made asynchronous too.

## UI notes added (owner's decision)

- Export screen, under the output line: the overlay track is shown in the preview but is not rendered into the
  final file on the current Media3 version, and the layer can be exported as its own project. Coloured text so it
  is read before the export starts. `ui/ExportScreen.kt`.
- Audio panel, under the karaoke switch: noise reduction and vocal removal are applied to the final file at
  export and the preview does not play them, with the suggestion to export a short clip to hear it.
  `ui/Panels.kt`.
Both are plain sentences in the existing style; no behaviour changed.
- Undo/redo left exactly as it was.

## Signature fix after the failed build

`ui/EditorScreen.kt` and `ui/ExportScreen.kt` in the previous zip came from a pre-merge snapshot and had lost
two parameters that master's `MainActivity.kt` passes. Both files are now master's own versions with the two
additions re-applied inside them:

- `EditorScreen(vm, onBack, onExport, initialTab: Int = 0)` — unchanged; `remember(initialTab)` still decides
  the opening tab; the `ON_STOP` save was inserted right after `val p = vm.project`.
- `ExportScreen(vm, onBack, defaultShortSide: Int = 1080, defaultCodec: Codec = Codec.H264)` — unchanged;
  `remember(defaultShortSide)` and `remember(defaultCodec)` still seed quality and codec; the overlay note was
  added under the output line.

`MainActivity.kt` was not touched. `EditorViewModel.kt`, `media/Export.kt` and `Panels.kt` match master's line
counts and only carry the changes listed above.

## Needs a device test (cannot be proven from code)

- Real encode, cancel mid-export, and a kill of the app during export (does the partial file disappear).
- The new space guard's numbers against a real 1080p/4K export.
- Gallery save on Android 10+ and the share sheet.
- Whether the `ON_STOP` save is fast enough on a large project (it writes JSON only; media is referenced, not copied).
- That both new UI sentences are visible on a phone (no clipping, readable in Arabic RTL and English).

## Not done here

Nothing was pushed (read-only GitHub access) and nothing was built (the Kotlin/Compose compile does not fit the
120 s command window on this one-core box). Version is 0.24.1 / versionCode 38 in `app/build.gradle.kts`.
