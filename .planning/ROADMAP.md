# Roadmap: eSpeak NG Java Editor

## Overview

Milestone 1 removes the last CLI round-trips from the editor. The phases follow the real dependency chain rather than a generic template: first a single long-lived, serialized eSpeak NG engine handle with a configurable data path and non-fatal failures; then everything that consumes that handle — speech playback, text traces (Rules and IPA), the Prosody tab's MBROLA trace, and the Compile menu; finally the seam is closed and proven by editor-level parity tests that run without the `espeak-ng` binary. No phase introduces new UI or visual design: existing menus, tabs, and dialogs are rewired onto the native seam. All native work uses only APIs exported by `libespeak-ng.so.1`, and `updateJNIchanges.sh` remains the native rebuild path.

## Milestones

- 🚧 **Milestone 1 — Finish the JNI Migration** - Phases 1-6 (in progress)

## Phases

**Phase Numbering:**
- Integer phases (1, 2, 3): Planned milestone work
- Decimal phases (2.1, 2.2): Urgent insertions (marked with INSERTED)

Decimal phases appear between their surrounding integers in numeric order.

- [ ] **Phase 1: Native Engine Foundation** - One serialized engine instance, configured data path, non-fatal native errors
- [ ] **Phase 2: In-Process Speech Playback** - Every Speak variant synthesizes and plays through JNI + Java Sound
- [ ] **Phase 3: In-Process Text Traces** - Show Rules and Show IPA from native phoneme traces, CLI-identical
- [ ] **Phase 4: Prosody From MBROLA Trace** - Prosody tab data captured in-process with unchanged rendering
- [ ] **Phase 5: In-Process Compile Actions** - All Compile menu actions use exported library calls and report status
- [ ] **Phase 6: Seam Closure & Parity Verification** - No shell/child process paths remain; rebuild and parity tests prove it

## Phase Details

### Phase 1: Native Engine Foundation
**Goal**: Every editor action shares one eSpeak NG engine instance behind a single serialized call path, with a user-resolvable data path, and native failures become UI errors instead of `System.exit`.
**Depends on**: Nothing (first phase)
**Requirements**: NATIVE-01, NATIVE-02, NATIVE-03, NATIVE-04
**Success Criteria** (what must be TRUE):
  1. Opening the editor initializes the engine once; subsequent Translate, playback, trace, and compile actions reuse that engine (no re-initialization visible in native logs or a call counter).
  2. Translate, playback, traces, and compile invoked from different threads never interleave on engine state — the serialized path is the only way into native code.
  3. Launching with `.lib/libespeakservice.so` missing or an unset/invalid data path shows an actionable error and leaves file open, save, and editing usable; no production path calls `System.exit`.
  4. The data path the engine actually uses comes from `ESPEAK_DATA_PATH` or a saved preference, falls back to `../espeak-ng`, and is visible/changed from the UI.

**Primary files/APIs**: `ESpeakService.java` (library load, native declarations), a new serialized engine facade, `eSpeakService.c` (`nativeInitialize`/`nativeTerminate`), `MainWindow.setUp`, `EventHandlers` preferences.
**Plans**: TBD

### Phase 2: In-Process Speech Playback
**Goal**: All Speak variants synthesize and play inside the editor through JNI + Java Sound, with transport controls scoped to the editor's own audio stream.
**Depends on**: Phase 1 (long-lived retrieval-mode engine and serialized native path)
**Requirements**: AUDIO-01, AUDIO-02, AUDIO-03, AUDIO-04, AUDIO-05
**Success Criteria** (what must be TRUE):
  1. Speak, Speak File, Speak with punctuation, character name, and by symbol all produce audible speech with `aplay` unavailable and the `espeak-ng` binary off `PATH`.
  2. Pause, Resume, and Stop affect only the editor's playback — no other process on the machine is signalled, matched by name, or killed.
  3. Starting a new Speak while audio is playing interrupts the current utterance and starts the new one promptly.
  4. Speak/Pause/Resume/Stop items enable and disable with actual playback state, and the audio line is released on stop, error, and window close (repeated play/stop cycles do not exhaust audio lines).
  5. Multi-paragraph text plays to completion without truncation, pipe deadlock, or a stuck "playing" state.

**Primary files/APIs**: `EventHandlers` (`speak`, `speakFile`, `pauseFile`, `stopFile`, monitor thread), `ESpeakService.playWav`, `eSpeakService.c` (retrieval output + `espeak_SetSynthCallback`), a new playback/transport controller.
**Plans**: TBD

### Phase 3: In-Process Text Traces
**Goal**: Show Rules and Show IPA are produced from in-process phoneme traces whose output matches the former CLI invocations for the same voice and text.
**Depends on**: Phase 1
**Requirements**: TEXT-01, TEXT-02, TEXT-03, TEXT-04
**Success Criteria** (what must be TRUE):
  1. Show Rules displays the same phoneme trace as `espeak-ng -X` for a fixed voice and text, with no `MyFile.txt`/`testOut.txt` written anywhere.
  2. Show IPA displays the same output as `espeak-ng --ipa` for the same input.
  3. Punctuation list, character-name, and by-symbol modes are selected through native API parameters; text containing quotes, `$(...)`, or backticks is treated as literal text.
  4. Recorded Rules and IPA fixtures for a fixed voice and input text pass as automated tests.

**Primary files/APIs**: `EspeakNg.java` (`getRunTimeCommand`, `runTimeCommand`, `createFileInput`/`createFileOutput`), `eSpeakService.c` (in-memory trace capture via `espeak_SetPhonemeTrace`), `src/test/resources` fixtures.
**Plans**: TBD

### Phase 4: Prosody From MBROLA Trace
**Goal**: The Prosody tab builds from an in-process MBROLA phoneme trace, renders identically to today's CLI-derived data, and reports failures instead of showing an empty chart.
**Depends on**: Phase 3 (reuses the in-process trace capture path)
**Requirements**: PROSODY-01, PROSODY-02, PROSODY-03
**Success Criteria** (what must be TRUE):
  1. Speaking text on the Text tab populates the Prosody tab with no `--pho` child process.
  2. For the existing sample inputs the prosody chart shows the same phoneme grouping, lengths, and pitch pairs as before, verified by feeding the captured trace through `Utilities.getProsodyData` against recorded fixtures.
  3. A trace or parse failure shows an error message and does not silently add an empty or partial Prosody tab.

**Primary files/APIs**: `EventHandlers` speak path, `Utilities.getProsodyData`, `ProsodyPanel`/`ProsodyPhoneme`, `eSpeakService.c` (MBROLA phoneme trace).
**Plans**: TBD

### Phase 5: In-Process Compile Actions
**Goal**: Every Compile menu action calls exported library compile APIs in-process and reports its result to the user.
**Depends on**: Phase 1
**Requirements**: COMPILE-01, COMPILE-02, COMPILE-03, COMPILE-04
**Success Criteria** (what must be TRUE):
  1. Compile Dictionary produces the same dictionary output as the CLI for the same voice and data path, and reports success or the native error message.
  2. Compile Phoneme Data, Compile MBROLA Phonemes, and Compile Intonations complete in-process and report their native status.
  3. Every compile action still works with `../espeak-ng/src/espeak-ng` renamed or missing, and spawns no child process.
  4. A failing compile (bad path, unwritable data directory) produces a visible error instead of a silent no-op.

**Primary files/APIs**: `EventHandlers` `CompileListener`, `eSpeakService.c` (`espeak_ng_CompileDictionary`, `espeak_ng_CompilePhonemeDataPath`, `espeak_ng_CompileMbrolaVoice`, `espeak_ng_CompileIntonation`), `ESpeakService` status reporting.
**Plans**: TBD

### Phase 6: Seam Closure & Parity Verification
**Goal**: No eSpeak functionality runs through a shell or child process, and the regenerated native build plus CLI-free regression tests prove the migration is complete.
**Depends on**: Phases 2, 3, 4, 5 (on the Phase 1 foundation)
**Requirements**: SEAM-01, SEAM-02, SEAM-03
**Success Criteria** (what must be TRUE):
  1. A source audit finds no production eSpeak path that builds a `/bin/bash -c` string or spawns `espeak-ng`/`aplay`; `CommandUtilities`/`ProcessThread` are removed or confined to non-eSpeak uses.
  2. `updateJNIchanges.sh` regenerates `org_espeakng_jeditor_jni_ESpeakService.h` and rebuilds `libespeakservice.so` from a clean checkout with every new native method, and the Java struct mirrors match the C layouts.
  3. Each migrated feature — audio, Rules, IPA, prosody, compile — has at least one automated test that passes with the `espeak-ng` CLI binary absent from `PATH`.
  4. Open, edit, save, vowel chart, and phoneme replay still work end to end, and no CLI fallback is used by any of them.

**Primary files/APIs**: `updateJNIchanges.sh`, `org_espeakng_jeditor_jni_ESpeakService.h`, `eSpeakService.c`, `utils/CommandUtilities.java` + `utils/ProcessThread.java` (removal/containment), `src/test/java/org/espeakng/jeditor/**`.
**Plans**: TBD

## Deferred Beyond Milestone 1

Tracked in REQUIREMENTS.md v2 section; intentionally not phased here:

- **Distribution** (DIST-01..03) — packaged JAR without a sibling checkout, reproducible native build, pinned eSpeak NG version.
- **Quality infrastructure** (QUAL-01..03) — headless CI profile, isolated destructive compile tests, JUnit 5 migration.
- **Structure** (STRUCT-01..02) — god-class decomposition, generated bindings instead of hand-maintained mirrors.
- **Leftovers** (MISC-01..02) — vowel-file export without `--compile-mbrola`, documentation links via `Desktop.browse`.

## Progress

**Execution Order:**
Phases execute in numeric order: 1 → 2 → 3 → 4 → 5 → 6

| Phase | Plans Complete | Status | Completed |
|-------|----------------|--------|-----------|
| 1. Native Engine Foundation | TBD | Not started | - |
| 2. In-Process Speech Playback | TBD | Not started | - |
| 3. In-Process Text Traces | TBD | Not started | - |
| 4. Prosody From MBROLA Trace | TBD | Not started | - |
| 5. In-Process Compile Actions | TBD | Not started | - |
| 6. Seam Closure & Parity Verification | TBD | Not started | - |
