# Requirements: eSpeak NG Java Editor

**Milestone:** 1 — Finish the JNI migration
**Defined:** 2026-11-26
**Core Value:** The editor must show exactly what the native eSpeak NG engine produces, with no CLI round-trip.

## v1 Requirements

### Native Foundation

- [ ] **NATIVE-01**: The application initializes one eSpeak NG engine instance per run and terminates it on shutdown; repetitive actions do not re-initialize the engine.
- [ ] **NATIVE-02**: All native engine calls are serialized through a single execution path so translate, playback, traces, and compile cannot interleave on eSpeak NG global state.
- [ ] **NATIVE-03**: A missing/unloadable native library or data path produces an actionable UI error and leaves open/save/editor functionality usable; no production path calls `System.exit`.
- [ ] **NATIVE-04**: The engine data path is resolved from a user-visible configuration (`ESPEAK_DATA_PATH` or preference) with the sibling `../espeak-ng` checkout as documented fallback.

### Audio Playback

- [ ] **AUDIO-01**: Speak on the Text tab, Speak File, Speak with punctuation, character-name, and by-symbol all synthesize and play through JNI + Java Sound; no `espeak-ng --stdout`, no `aplay`, no shell.
- [ ] **AUDIO-02**: Pause, Resume, and Stop affect only the editor's own audio stream; no `pkill`, `pgrep`, `kill -STOP`, or process-name matching.
- [ ] **AUDIO-03**: Starting a new Speak action while audio is playing interrupts the current utterance and starts the new one.
- [ ] **AUDIO-04**: Speak menu items reflect playback state (disabled/enabled) and the audio line is released on stop, error, and window close.
- [ ] **AUDIO-05**: Multi-sentence text plays without pipe-buffer deadlock or truncation.

### Text Output

- [ ] **TEXT-01**: Show Rules displays the same phoneme trace as the former `espeak-ng -X` invocation, produced in-process, with no temp files.
- [ ] **TEXT-02**: Show IPA displays the same output as the former `espeak-ng --ipa` invocation, produced in-process.
- [ ] **TEXT-03**: Punctuation list, character-name, and by-symbol modes are configured through the native API parameters rather than shell quoting.
- [ ] **TEXT-04**: For a fixed voice and input text, Rules and IPA output match the previous CLI output (recorded as fixtures).

### Prosody

- [ ] **PROSODY-01**: The Prosody tab obtains its phoneme/length/pitch data from an in-process MBROLA phoneme trace; no `--pho` child process.
- [ ] **PROSODY-02**: Prosody panel rendering is unchanged — same phoneme grouping, lengths, and pitch pairs for the existing sample inputs.
- [ ] **PROSODY-03**: Prosody data acquisition reports parse/trace failures to the user instead of adding an empty or partial tab silently.

### Compile Actions

- [ ] **COMPILE-01**: Compile Dictionary invokes `espeak_ng_CompileDictionary` in-process with the selected voice/file semantics and data path.
- [ ] **COMPILE-02**: Compile Phoneme Data, Compile MBROLA Phonemes, and Compile Intonations invoke `espeak_ng_CompilePhonemeDataPath`, `espeak_ng_CompileMbrolaVoice`, and `espeak_ng_CompileIntonation` in-process.
- [ ] **COMPILE-03**: Compile completion reports success or the native status/error message to the user; no silent fire-and-forget.
- [ ] **COMPILE-04**: No compile action spawns `../espeak-ng/src/espeak-ng` or any child process.

### Seam Hygiene

- [ ] **SEAM-01**: No production code path uses `/bin/bash -c` for eSpeak functionality; `CommandUtilities`/`ProcessThread` are removed or confined to non-eSpeak uses.
- [ ] **SEAM-02**: Native additions regenerate `org_espeakng_jeditor_jni_ESpeakService.h` and rebuild `libespeakservice.so` via the documented script; Java/C struct mirrors stay in sync.
- [ ] **SEAM-03**: Each migrated feature has at least one automated test that does not require the `espeak-ng` CLI binary (a native library/data path may still be required).

## v2 Requirements

Deferred to a future milestone. Tracked but not in current roadmap.

### Distribution

- **DIST-01**: Packaged JAR runs without a sibling `espeak-ng` source checkout.
- **DIST-02**: Native library built reproducibly (Maven profile or CI), with committed `.so`/`.o` binaries removed from Git.
- **DIST-03**: Pinned/bundled eSpeak NG version documented and loadable via `java.library.path`.

### Quality Infrastructure

- **QUAL-01**: Headless CI test profile (xvfb or headless-safe split) with coverage measurement.
- **QUAL-02**: Destructive compile tests isolated from the sibling repository.
- **QUAL-03**: JUnit 5 migration with environment-assumption guards.

### Structure

- **STRUCT-01**: `MainWindow`, `EventHandlers`, and `Graph` decomposed; static GUI singletons removed.
- **STRUCT-02**: JNI bindings generated via SWIG or equivalent instead of hand-maintained mirrors.

### Leftovers

- **MISC-01**: Vowel-file export no longer shells `--compile-mbrola` and reads the chart in-process.
- **MISC-02**: Help/documentation links use `Desktop.browse` with existence checks.

## Out of Scope

- New editor features (Lexicon menu implementation, amplitude frame, new file formats) — separate product work.
- UI redesign and new translations — not part of the native migration.
- Cross-platform support (Windows/macOS native builds) — Linux-only remains.
- Changing the on-disk SpectSeq or eSpeak NG data formats.

## Traceability

Mapped by roadmap creation (2026-11-26). Every v1 requirement maps to exactly one phase.

| Requirement | Phase | Status |
|-------------|-------|--------|
| NATIVE-01 | Phase 1 | Pending |
| NATIVE-02 | Phase 1 | Pending |
| NATIVE-03 | Phase 1 | Pending |
| NATIVE-04 | Phase 1 | Pending |
| AUDIO-01 | Phase 2 | Pending |
| AUDIO-02 | Phase 2 | Pending |
| AUDIO-03 | Phase 2 | Pending |
| AUDIO-04 | Phase 2 | Pending |
| AUDIO-05 | Phase 2 | Pending |
| TEXT-01 | Phase 3 | Pending |
| TEXT-02 | Phase 3 | Pending |
| TEXT-03 | Phase 3 | Pending |
| TEXT-04 | Phase 3 | Pending |
| PROSODY-01 | Phase 4 | Pending |
| PROSODY-02 | Phase 4 | Pending |
| PROSODY-03 | Phase 4 | Pending |
| COMPILE-01 | Phase 5 | Pending |
| COMPILE-02 | Phase 5 | Pending |
| COMPILE-03 | Phase 5 | Pending |
| COMPILE-04 | Phase 5 | Pending |
| SEAM-01 | Phase 6 | Pending |
| SEAM-02 | Phase 6 | Pending |
| SEAM-03 | Phase 6 | Pending |
