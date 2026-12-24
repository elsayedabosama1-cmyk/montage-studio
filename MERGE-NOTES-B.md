# Merge notes B — one video app, phase A and B

Date: 24 December 2026. Base app: Montage Studio. Target branch: off `fix/0.24.1`.

## Read this first

**This change set is unbuilt and untested.** It was written without an Android toolchain (no SDK,
no kotlinc, no Gradle) and without access to Actions, so nothing here has been compiled and no test
has been run. Do not describe it as ready. The test count and the first real compile both have to
come from a CI run on the branch.

**The repo check behind it compared content, not history.** I read `app/build.gradle.kts` (versionCode
43 / 0.24.6), the root file list and the `ui` package and they matched the last known state, but
there is no commit log in my tool surface. If another writer has an uncommitted or unseen commit,
that is exactly where this would bite. Look at the branch head before building on it.

## Files and where they land

All paths are relative to the repository root.

| # | Path | State |
|---|------|-------|
| 1 | `app/src/main/java/studio/montage/app/script/IdeaToScript.kt` | new |
| 2 | `app/src/main/java/studio/montage/app/script/VoiceReport.kt` | new |
| 3 | `app/src/main/java/studio/montage/app/ui/IdeaAndVoice.kt` | new |
| 4 | `app/src/main/java/studio/montage/app/script/ScriptProduction.kt` | modified |
| 5 | `app/src/main/java/studio/montage/app/script/ScriptProductionWorker.kt` | modified |
| 6 | `app/src/main/java/studio/montage/app/ui/ScriptScreen.kt` | modified |
| 7 | `app/src/main/java/studio/montage/app/ui/ExportScreen.kt` | modified |
| 8 | `app/src/test/java/studio/montage/app/IdeaToScriptTest.kt` | new |
| 9 | `app/src/test/java/studio/montage/app/VoiceReportTest.kt` | new |

## What each one does

1. **IdeaToScript** — the piece NOVA VIDEO AI had and the editor never did: idea in, first-draft
   script out, in the exact format `ScriptParser` already reads (blank line between scenes, `#` line
   for the image prompt). Nine content types, five hook options where the fifth means no hook, scene
   count 3 to 9, length 15 to 180 seconds, English image prompts so no translation call is needed.
   Rules only, no model, no network, deterministic. It structures an idea; it does not write real
   narration, and the UI says so.

2. **VoiceReport** — counts per narration source for one production (Azure, Edge, phone, silent) plus
   the one line the UI shows, and a small SharedPreferences store for the last one. This is what makes
   the free Edge default honest: a scene that fell back to the phone voice stops being invisible.

3. **IdeaAndVoice** — three composables: `IdeaPanel` (idea field, content type, hook chips, scenes,
   length, writes the draft into the script field), `VoiceTestRow` (synthesizes one line with the
   selected voice and plays it), `LastVoiceReport` (shows the last production's voice line).

4. **ScriptProduction** — adds an `onReport` callback parameter (default empty, placed before
   `progress` so the existing trailing lambda still binds to `progress`), counts each scene's audio
   source from the file it produced, and appends the voice line to the progress notes.

5. **ScriptProductionWorker** — passes the report into the store and adds `voiceReport` to the
   success output data.

6. **ScriptScreen** — three insertions: `IdeaPanel` above the script field (same state resets the
   existing script editor does), `VoiceTestRow` under the voice chips, `LastVoiceReport` at the end.

7. **ExportScreen** — an SRT section: builds cues from the project's caption texts, writes the file to
   cache and shares it. `Srt.parse` and `Srt.format` already existed in `ai/Framing.kt` with tests
   (`srtRoundTrip`, `srtIgnoresGarbage`); only the button was missing.

8 and 9. **Tests** — six cases for the idea generator (determinism, output parses through the real
   `ScriptParser` into the requested scene count, every scene has narration and a prompt, clamping,
   five hooks with the last empty, word budget) and four for the report (totals, named sources, silent
   scenes not hidden, empty production).

## One deliberate deviation

The voice test button sits in the AI studio next to the voice chips, not in Settings. The selected
voice is local state in `ScriptScreen`; Settings has no voice state, so a button there would test a
different voice from the one production uses. Move it if you disagree, but then the voice choice has
to move to Settings too.

## What did not move, and why

- **Video Maker and NOVA VIDEO AI source.** Both are gone: `video-maker-app` returns 404, the NOVA
  build environment was wiped on 15 December, and both APKs were deleted from `apk-releases` on 21
  December. Only records survive, so anything else he remembers from those two has to be rebuilt from
  his description, not ported.
- **Motion engine and lip sync** (NOVA): cancelled by him on 12 December.
- **Paid video generation**: Replicate stays off by default behind the existing consent gate. Nothing
  in this change set turns it on or spends anything.
- **Azure**: available when he enters a key, never required. Edge is the default and the phone voice
  is the fallback.

## Doc fixes for whoever pushes (not in the zip, because I have not read the whole file)

`README.md` still carries three stale version strings. Replace exactly:

- `> **الإصدار الحالي: 0.23.0 (versionCode 34).**` → `> **الإصدار الحالي: 0.24.6 (versionCode 43).**`
- `The current Gradle source is **0.12.0 (versionCode 12)**.` → `The current Gradle source is **0.24.6 (versionCode 43)**.`
- `- الإصدار الحالي في Gradle: 0.12.0 (versionCode 12)` → `- الإصدار الحالي في Gradle: 0.24.6 (versionCode 43)`

## What the pusher should report back

1. The branch name and head SHA.
2. Whether it compiles, with the exact errors if not.
3. The real test count from CI, against the 164 recorded before this change set.
4. Anything the compile forced to change, so the next reader knows where the written code and the
   compiler disagreed.

## Not in this change set, on purpose

No APK, no version bump, no release, no `latest.json` change. Phase A's version and signing stay as
they are (versionCode 43, package `studio.montage.app`, key 71:7B). The final build is one build, later.
