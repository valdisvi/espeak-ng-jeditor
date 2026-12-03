# Phase 1: Native Engine Foundation — Context

**Gathered:** 2026-11-26, reconciled 2026-12-03
**Status:** Partially implemented ahead of planning (see Reconciliation)
**Requirements:** NATIVE-01, NATIVE-02, NATIVE-03, NATIVE-04

## Domain

One long-lived eSpeak NG engine instance shared by every editor action, reached only through a serialized native entry path, with a user-resolvable data path and non-fatal native initialization failures. This phase delivers no new visible feature; it establishes the seam that audio, traces, prosody, and compile phases consume.

## Decisions

### Engine lifecycle

- **D-01 — Initialize once per application run.** The native layer keeps a static `engine_sample_rate` guard (`eSpeakService.c`, `ensure_engine`) and never calls `espeak_Terminate` during normal operation. Escaping per-call `Initialize/Terminate` is required because repeated init/terminate inside one JVM is fragile, especially after compiling a dictionary.
- **D-02 — Pass `espeakINITIALIZE_DONT_EXIT`.** Library-level fatal exits must be disabled so the JVM controls failure handling.
- **D-03 — No teardown API in this phase.** Shutdown relies on process exit. If a future phase needs path changes at runtime, it must add an explicit reset/reinit native call rather than silently re-initializing.

### Serialization

- **D-04 — Serialize at the Java boundary.** Every native method that touches engine global state is declared `public static synchronized` on `ESpeakService`; this is the single lock for translate, synthesis, traces, prosody, and compile.
- **D-05 — Struct I/O stays outside the lock only if it cannot touch the engine.** Pure SpectSeq file load/save may remain unsynchronized; anything that calls `ensure_engine` must be synchronized. Verify each native entry point during planning.
- **D-06 — Do not rely on per-method ad-hoc `synchronized` alone for new APIs.** New native entry points must be added to the synchronized façade, not called through a separate bridge.

### Failure behavior (NOT yet implemented)

- **D-07 — `System.exit` must be removed from production paths.** `ESpeakService`'s static initializer currently loads `${user.dir}/.lib/libespeakservice.so` and calls `System.exit(1)` on `UnsatisfiedLinkError` (`ESpeakService.java:429-433`).
- **D-08 — Loading becomes explicit and observable.** Preferred shape: a `NativeLibrary`/bootstrap call at startup that resolves and loads the library, throws a descriptive exception on failure, and lets `MainWindow` show an actionable error dialog.
- **D-09 — Degraded editor is acceptable.** If the native library is unavailable, the editor still opens for SpectSeq view/edit/save; actions that need the engine are disabled or report the same error on use. Startup must never terminate the JVM.
- **D-10 — Library discovery order:** `java.library.path` / `System.loadLibrary`, then `${user.dir}/.lib`, then the packaged `lib/` location; verify the file is a regular file before loading. No relative-path load from an untrusted CWD.

### Data path (decision pending confirmation)

- **D-11 — Single "eSpeak NG root" setting.** One root directory that contains `espeak-ng-data` (engine data) and, when present, `phsource/`, `dictsource/`, `src/` (compile sources). Derived paths replace the scattered literals in `EventHandlers.dataPath`, `Graph`, `VowelChart`, and compile listeners.
- **D-12 — Proposed precedence (unconfirmed):** `ESPEAK_DATA_PATH` → saved preference → sibling `../espeak-ng` → library default (`NULL`, compiled-in search). Rationale: env overrides for CI/tests, preference for normal use, sibling preserves today's zero-config behavior.
- **D-13 — Resolve before first native call.** `ensure_engine` binds the path on first use and ignores later path arguments. The resolved path must therefore be chosen at startup before any translate/speak/trace/compile call; a changed preference requires either an engine reset native call or an application restart (state this in the UI).
- **D-14 — Validate on selection.** Accept a directory only if it contains `espeak-ng-data` (and warn, but do not block, when `phsource`/`dictsource` are absent, since engine-only use is valid). Persist with `java.util.prefs.Preferences`, following the existing `EventHandlers` prefs pattern.
- **D-15 — Surface it in the existing UI.** Options → Set Paths already exists; add/rename an entry that shows the current resolved root, its source (env/preference/fallback), and a picker. No new dialog framework.

> **Open item:** D-12/D-15 were selected for discussion but the confirmation question was interrupted twice by environment restarts. Treat D-12 as the default unless the user objects; record any change in this file before planning.

## Code Context

- `src/main/java/org/espeakng/jeditor/jni/ESpeakService.java` — native declarations, `synchronized` façade, WAV playback via `javax.sound.sampled.Clip`, static loader with `System.exit`.
- `src/main/java/org/espeakng/jeditor/jni/eSpeakService.c` — `ensure_engine()` (`espeak_ng_InitializePath` + `espeak_Initialize(..., espeakINITIALIZE_DONT_EXIT)`), retrieval-mode synthesis, in-memory traces, compile wrappers.
- `src/main/java/org/espeakng/jeditor/gui/MainWindow.java` — entry point; `setUp()` copies `lib/*.so` to `.lib/` after the window is visible.
- `src/main/java/org/espeakng/jeditor/gui/EventHandlers.java` — owns `dataPath = new File("../espeak-ng").getAbsolutePath()`; already uses `java.util.prefs.Preferences` for file-chooser state; Options → Set Paths menu exists.
- `src/main/java/org/espeakng/jeditor/data/Graph.java`, `VowelChart.java` — each constructs its own `new File("../espeak-ng")` data path for playback.
- `updateJNIchanges.sh` — regenerates the JNI header and rebuilds `lib/libespeakservice.so`; requires sibling `../espeak-ng` with `-fPIC`.

## Canonical Refs

- `.planning/PROJECT.md` — core value, constraints, locked decisions.
- `.planning/REQUIREMENTS.md` — NATIVE-01..04 and full v1 set.
- `.planning/ROADMAP.md` — Phase 1 goal and success criteria.
- `.planning/codebase/CONCERNS.md` — fatal native load, per-call init, thread safety, leaked JNI refs.
- `.planning/codebase/ARCHITECTURE.md` — native library path contract and external data path contract.
- `/home/valdis/code/espeak-ng/src/include/espeak-ng/speak_lib.h` — `espeak_Initialize` flags, `espeakINITIALIZE_DONT_EXIT`.
- `/home/valdis/code/espeak-ng/src/include/espeak-ng/espeak_ng.h` — `espeak_ng_InitializePath` and compile APIs.

## Deferred Ideas

- Engine reset/reinit API for changing data path without restart — only if the restart UX proves unacceptable.
- Compile status dialogs — Phase 5 (`COMPILE-03`); current listeners ignore the boolean result.
- Removing `CommandUtilities`/`ProcessThread` entirely — Phase 6 (`SEAM-01`); production no longer references them.
- Persisting all folder selections (phoneme source, dict source) — fold into the same preferences work if cheap, otherwise Phase 6.

## Reconciliation (2026-12-03)

The repository moved past the plan while this session was down. Commits `9c972b7`, `32e6bb2`, `255a2d1`, `b7b4a45` and follow-ups implement most of the milestone outside GSD tracking.

| Req | Code status | Evidence / gap |
|-----|-------------|----------------|
| NATIVE-01 | ✅ Implemented | Single static `ensure_engine` guard; no `espeak_Terminate` calls remain |
| NATIVE-02 | ✅ Implemented (verify edge methods) | All engine-touching natives `synchronized`; `nativeGetSpectSeq`/`nativeSaveSpectSeq`/`nativeGetEspeakNgVersion` unsynchronized — confirm they do not touch the engine |
| NATIVE-03 | ❌ Not implemented | `ESpeakService.java:431` still `System.exit(1)`; load remains in static initializer before any UI exists |
| NATIVE-04 | ❌ Not implemented | `dataPath` still hardcoded `../espeak-ng`; first `ensure_engine` call binds it; no env var, preference, or UI |

Related status outside this phase (for the roadmap): AUDIO-01/02/03/05, TEXT-01/02/03, PROSODY-01/02, COMPILE-01/02/04 have in-process implementations; COMPILE-03 (user-visible status) and parts of AUDIO-04/PROSODY-03 need verification. Phase 6 seam closure is partial: production no longer calls `CommandUtilities`, but the class files still exist and `SEAM-03` tests need a CLI-free run.
