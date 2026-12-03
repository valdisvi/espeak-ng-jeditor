# eSpeak NG Java Editor

## What This Is

A Java Swing desktop editor for eSpeak NG phoneme and spectral data. Voice developers use it to open and edit SpectSeq phoneme files, inspect keyframes and spectral peaks, view vowel and prosody charts, preview speech, and compile dictionary/phoneme data — all from one GUI.

It is a development tool, not a production speech application; it targets Linux desktops and assumes a local eSpeak NG installation and data tree.

## Core Value

The editor must show exactly what the native eSpeak NG engine will produce. Every preview, trace, and compile result comes from the same library the editor edits data for — with no CLI round-trip that can diverge, block, or break on shell quoting.

## Requirements

### Validated

<!-- Inferred from the existing codebase (.planning/codebase/ARCHITECTURE.md, STACK.md, git history). -->

- ✓ Opens, renders, and edits eSpeak NG SpectSeq phoneme files with keyframe/peak editing — existing
- ✓ JNI bridge loads and saves SpectSeq data and synthesizes phonemes in-process — existing
- ✓ Text tab Translate converts text to phonemes through nativeTextToPhonemes — existing
- ✓ Swing UI with voice selection, speed options, zoom, vowel chart, word-frequency window, 7 UI languages — existing
- ✓ Native .so build pipeline (updateJNIchanges.sh) generates the JNI header and links against libespeak-ng — existing
- ✓ Recent work already replaced CLI playback of individual phonemes/vowels with direct JNI synthesis (8fcd063, 6f5a498) — existing

### Active

<!-- Milestone 1: finish the JNI migration. IDs map to REQUIREMENTS.md. -->

- [ ] NATIVE-01: One long-lived engine instance, initialized once per application run
- [ ] NATIVE-02: All native calls serialized through a single execution path
- [ ] NATIVE-03: Native failures surface as UI errors; no System.exit anywhere
- [ ] NATIVE-04: Engine data path resolved from configuration/environment
- [ ] AUDIO-01: All Speak variants synthesize and play in-process (no aplay, no --stdout)
- [ ] AUDIO-02: Pause/Resume/Stop control only the editor's own stream
- [ ] AUDIO-03: New Speak request interrupts current playback
- [ ] AUDIO-04: Playback state and audio-line lifecycle are consistent
- [ ] TEXT-01: Show Rules rendered in-process (no -X child process, no temp files)
- [ ] TEXT-02: Show IPA rendered in-process (no --ipa child process)
- [ ] TEXT-03: Punctuation/character/symbol modes configured via API
- [ ] TEXT-04: Output parity with the previous CLI output for the same voice/text
- [ ] PROSODY-01: Prosody tab data produced in-process from the MBROLA phoneme trace
- [ ] PROSODY-02: Prosody rendering unchanged for existing inputs
- [ ] COMPILE-01: Compile Dictionary uses espeak_ng_CompileDictionary in-process
- [ ] COMPILE-02: Compile Phoneme Data / MBROLA / Intonations use library calls in-process
- [ ] COMPILE-03: Compile success/failure is reported to the user
- [ ] COMPILE-04: No compile action spawns ../espeak-ng/src/espeak-ng
- [ ] SEAM-01: No eSpeak functionality runs through /bin/bash -c
- [ ] SEAM-02: JNI additions regenerate the header and rebuild the documented native library
- [ ] SEAM-03: Each migrated feature has a test that does not require the espeak-ng CLI binary

### Out of Scope

- **SWIG / generated bindings** — README TODO, but it would rewrite the entire JNI seam; a separate structural milestone.
- **OO refactor of MainWindow / EventHandlers / Graph** — real debt, but unrelated to the native seam; defer.
- **Packaged-JAR distribution and per-platform native builds** — requires bundling/pinning eSpeak NG and CI matrix work; separate milestone.
- **CI pipeline, headless/xvfb test profile, coverage gating** — separate milestone; this one only requires migration-specific tests.
- **New editor capabilities** (Lexicon menu, amplitude frame, new file formats) — scope creep.
- **UI redesign or new translations** — unchanged by this milestone.

## Context

- The editor grew around shelling out to the `espeak-ng` CLI: speech (`--stdout | aplay`), traces (`-X`, `--ipa`, `--pho`), and compile (`../espeak-ng/src/espeak-ng --compile-*`). Recent commits started moving synthesis to JNI, leaving a mixed seam.
- The remaining CLI paths cause: shell-injection exposure from raw text/paths concatenated into `/bin/bash -c`, process-name-wide `pkill`/`pgrep aplay`, a 64 KB pipe-buffer deadlock risk, temp files (`MyFile.txt`, `testOut.txt`) in the CWD, and a hard dependency on a sibling source checkout.
- `.planning/codebase/CONCERNS.md` documents the related bugs: leaked JNI local refs in `nativeTextToPhonemes`, fatal `System.exit(1)` on missing `.so`, engine re-initialization per call, and thread-unsafe native calls.
- The sibling `espeak-ng` checkout at `/home/valdis/code/espeak-ng` is available and its headers confirm the required APIs are exported by the shared library: `espeak_CompileDictionary`, `espeak_ng_CompileDictionary`, `espeak_ng_CompilePhonemeDataPath`, `espeak_ng_CompileMbrolaVoice`, `espeak_ng_CompileIntonation`, `espeak_SetPhonemeTrace`, `espeak_TextToPhonemes`, `espeak_SetSynthCallback`.
- The `--pho` format consumed by `Utilities.getProsodyData` is the `espeakPHONEMES_MBROLA` phoneme trace, so it can be captured in-process without a format redesign.

## Constraints

- **Tech stack**: Java 8 source/target, Maven, Swing, JNI, C99. No new runtime dependencies (no JNA, no Panama — the JDK target precludes it).
- **Native API surface**: only APIs exported by `libespeak-ng.so.1` may be used. Internal compile functions that are not exported would require vendoring eSpeak NG code, which is not acceptable.
- **Threading**: eSpeak NG global state is not reentrant. The migration must serialize native calls; ad-hoc `synchronized` on some methods is not sufficient.
- **Platform**: Linux desktop only, as today. Audio must work through Java Sound; no assumption that `aplay` exists.
- **Build workflow**: `updateJNIchanges.sh` remains the documented way to regenerate the JNI header and rebuild the native bridge; it depends on a sibling `../espeak-ng` checkout.
- **Behavioral parity**: traces, IPA, prosody data, and compile results must match what the CLI produced for the same inputs, so existing user workflows do not silently change.

## Key Decisions

| Decision | Rationale | Outcome |
|----------|-----------|---------|
| Milestone 1 is "finish the JNI migration" | Recent commits already moved synthesis to JNI; the remaining mixed seam is the largest correctness/security risk | — Pending |
| Migrate audio, text output, prosody, **and** compile in-process | User chose the full scope: the editor should not depend on the `espeak-ng` CLI binary at all | — Pending |
| Compile must be an in-process library call, not `ProcessBuilder` | User requirement; verified feasible because the shared library exports the compile APIs | — Pending |
| Keep hand-written JNI; do not adopt SWIG this milestone | SWIG would rewrite the seam and block the behavioral migration; tracked as out of scope | — Pending |
| Introduce a single long-lived engine handle behind a serialized facade | Eliminates per-call Initialize/Terminate, fixes races, and is required by retrieval-mode audio and in-process traces | — Pending |
| Playback semantics: interrupt-and-play, editor-scoped Stop | Matches current user expectation without `pkill`; implementation detail to be validated in planning | — Pending |
| Capture traces through an in-memory stream rather than temp files | Removes CWD pollution and the pipe/waitFor deadlock class of bugs | — Pending |
| Preserve CLI-equivalent output formats (MBROLA trace, IPA, compile status) | Users compare against `espeak-ng` output; changing formats is a silent regression | — Pending |

## Evolution

This document evolves at phase transitions and milestone boundaries.

**After each phase transition** (via `/gsd-transition`):
1. Requirements invalidated? → Move to Out of Scope with reason
2. Requirements validated? → Move to Validated with phase reference
3. New requirements emerged? → Add to Active
4. Decisions to log? → Add to Key Decisions
5. "What This Is" still accurate? → Update if drifted

**After each milestone** (via `/gsd-complete-milestone`):
1. Full review of all sections
2. Core Value check — still the right priority?
3. Audit Out of Scope — reasons still valid?
4. Update Context with current state

---
*Last updated: 2026-11-26 after initialization*
