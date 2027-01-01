# Blood-tv taskboard

Base branch: `exp`
Coordinator branch: `taskboard/coordinator`
Coordinator owner: `coordinator`

## Ownership rules

- The coordinator owns this index and reconciles reports.
- `coordinator` is the only owner allowed to edit `taskboard/INDEX.md`.
- Each agent may edit only its assigned status file and scoped code paths.
- Agent work starts from `exp` on a distinct task branch.
- Coordinator approval is required before any integration.
- No master, CI, push, or extra-session action is part of this board.
- Evidence labels are only `SOURCE_CONFIRMED`, `TESTED`, `OWNER_OBSERVED`, or `UNKNOWN`.

## YouTube coordination rules

- Active scope is YouTube-only.
- `caption-bridge` owns YouTube origin gating, JavaScript injection, cue extraction, and the bridge contract/tests.
- `sherpa-tts` owns native TTS lifecycle, queue, voice/volume `Config`, and `PlayerScreenView` integration through the bridge contract.
- Neither agent may edit a file owned by the other.
- Shared integration files (`AndroidJSInterface` and `PlayerScreenView`) are not allocated until the coordinator assigns one owner at a time.
- Shared cue contract: immutable `CaptionCue(startMs,endMs,text)` plus generation/page/tab IDs for stale reset.
- No general-browser bridge exposure, unrelated native-player behavior, or AIDL/translation claims are allowed before real AIDL source, signer, package, and model verification.
- Interface mismatch or need for another owner's file requires stop-and-handoff to the coordinator.
- Integration approval is required before cross-session edits or any live `exp` worktree change.

## YouTube-only product direction

- Prioritize direct YouTube launch and navigation allowlisting.
- Preserve the existing WebView architecture; Gecko changes require explicit approval.
- Use one shared TTS lifecycle with sentence/cue cancellation.
- Observe only a narrow YouTube caption container; do not broaden to general browser chrome.
- Runtime timing is `UNVERIFIED` until engine/device reproduction.
- No broad UI/browser removal or player/audio change is approved.
- Implementation and live-`exp` integration remain blocked until ownership and acceptance evidence are assigned.

## Evidence intake

| Evidence ID | Status | Summary |
|---|---|---|
| E01 | SOURCE_CONFIRMED | Repository `NoranBits/Blood-tv`, local/remote `exp` head `56f86b6abe203297656136e5cf6362b20c8d597c`. |
| E02 | SOURCE_CONFIRMED | Repo requires compileSdk 37.1 and JetBrains JDK21 for the Gradle daemon; D:\Android JDK17/API34 is insufficient alone. JVM unit baseline needs no emulator. |
| E03 | SOURCE_CONFIRMED | Offline Translator v0.9.0 release source identifies ARM64 no-accessibility and ARMv7 full APK variants. |
| E04 | OWNER_OBSERVED | Chrome/Brave/Opera GX reportedly show translation controls for the owner's YouTube video; TV/mobile reportedly do not. Not reproduced. |
| E05 | UNKNOWN | L01 5/5 and L08 9/9 synthetic JS tests were reported, but no local test artifacts or direct run evidence are available. |
| E06 | SOURCE_CONFIRMED | Blood 0.0.28 Android ARM64 target is source-confirmed. |
| E07 | UNKNOWN | Sony ABI, installed package/signature, AIDL bind, Hungarian model, TTS behavior, Android build success, 32-bit TV ABI, and JNI/WASM benefit remain unverified. |

## Tasks

| Task ID | Owner | Branch | Dependency | Status | Acceptance criteria | Evidence | Handoff |
|---|---|---|---|---|---|---|---|
| PLAYER-YOUTUBE-001 | `player-translation` | `taskboard/player-translation` | Device, emulator, or Android TV image | BLOCKED_RUNTIME | One stable YouTube desktop-watch URL opens in desktop browser, phone UI, and System WebView TV UI; playback/fullscreen/D-pad/gear/captions/Hungarian Auto-translate/audio-track controls work or blockers are exact; original controls remain intact; no hidden API, stream extraction, or DRM bypass. | Static source review complete; runtime evidence pending because no Android device, AVD, or Android TV image is available. | Use `taskboard/status/player-translation.md`; no code changes until runtime acceptance evidence exists. |
| BUILD-BASELINE-002 | `build-baseline` | distinct build-only branch | JDK21, compileSdk37.1, Android SDK or a resolvable Gradle plugin repository | BLOCKED_TOOLCHAIN | Unchanged `genericGeckoExcluded` build and `:app:common:testDebugUnitTest` evidence; actual Gradle daemon JDK and revision recorded. | Cloud JDK21.0.13.1 was available, but Android SDK/emulator absent and Kotlin DSL plugin resolution failed. | Build owner supplies environment; no source change or emulator setup duplication. |
| GRADLE-RESOLUTION-007 | `build-baseline` | distinct build-only branch | Network or cached Gradle plugin/dependency repository resolution | BLOCKED_TOOLCHAIN | Restore Kotlin DSL/plugin resolution, rerun `./gradlew :app:common:testDebugUnitTest` with JDK21.2, and record exact command/exit plus environment blocker. | Cloud baseline has JDK21.0.13.1, compileSdk37.1, and plugin resolution failure. JDK21.2 and SDK/emulator install are unperformed. | No SDK/emulator install without authorization; no source/edit/CI/push action. |
| WEBVIEW-UNIT-008 | `player-translation` | distinct test-only branch | Successful common JVM baseline and available WebView desktop/fullscreen/caption unit tests | BLOCKED_DEPENDENCY | Run the smallest available WebView desktop/fullscreen/caption-focused unit tests; record exact command and exit. | No baseline pass or test selection evidence yet. | Wait for GRADLE-RESOLUTION-007; no source or device work. |
| DEVICE-YOUTUBE-009 | `player-translation` | dedicated worktree/branch based on exp latest | User authorization plus device or emulator | BLOCKED_PERMISSION | Reproduce desktop playback, fullscreen entry/exit, and Hungarian caption menu selection against the same stable URL. | Runtime evidence is not available. | No work until authorization; no CI/PR/publish/push/merge/master-exp edits. |
| CAPTION-BRIDGE-010 | `caption-bridge` | dedicated YouTube branch based on exp latest | Integration approval and YouTube runtime evidence | BLOCKED_PERMISSION | Implement only YouTube origin gating, cue extraction, bridge contract/tests, and stale reset IDs. | No runtime or implementation approval. | Do not edit `AndroidJSInterface` or `PlayerScreenView` until coordinator allocation. |
| SHERPA-TTS-011 | `sherpa-tts` | dedicated YouTube branch based on exp latest | Caption contract approval and native TTS runtime evidence | BLOCKED_PERMISSION | Implement native TTS lifecycle, bounded queue, voice/volume Config, and consume `CaptionCue` only through the approved bridge. | No verified TTS runtime or contract implementation. | Do not edit `AndroidJSInterface` or `PlayerScreenView` until coordinator allocation. |
| OFFLINE-AIDL-003 | `offline-translator` | distinct AIDL review/implementation branch | Sony ABI, installed package/signature, service bind, Hungarian model | BLOCKED_RUNTIME | Package and signer are exact; explicit bind works; fixed en→hu translates locally; queue cancellation and no-online/no-TTS requirements pass tests. | Source and release APK evidence verified; runtime/package/ABI evidence unknown. | Next proof is package/signature/ABI and explicit AIDL bind. |
| BLOOD-PERF-004 | `blood-perf` | distinct benchmark-only branch | identical corpus, JDK/SDK environment, device or emulator | READY_REVIEW | Independent evidence inventory, Kotlin/JS baseline, p50/p95, peak RSS/PSS, APK delta and ABI matrix; no rewrite gate without measured benefit. | Existing adblock benchmark pattern is reusable, but no Android or 32-bit measurement exists. | Review exact revisions and keep all Blood candidates reference-only until a proof passes. |
| BRAND-APK-005 | unassigned | distinct fork-branding branch | owner approval and verified implementation evidence | BLOCKED_PERMISSION | Locally signed distinct APK with original upstream notices and no TV Bro name, icon, package ID, or endorsement reuse. | No implementation or signing scope approved. | Do not package or publish without owner permission. |

## Status files

| Agent ID | Status file | Scoped code paths |
|---|---|---|
| `coordinator` | `taskboard/status/coordinator.md` | `taskboard/INDEX.md`; integration review only |
| `player-translation` | `taskboard/status/player-translation.md` | `app/src/main/java/com/phlox/tvwebbrowser/webengine/webview/` and directly related player test code, only after coordinator approval |
| `offline-translator` | `taskboard/status/offline-translator.md` | no code paths currently owned; future AIDL/adapter work requires coordinator approval |
| `build-baseline` | `taskboard/status/build-baseline.md` | Gradle/environment verification only; no source-code edits |
| `gradle-resolution` | `taskboard/status/gradle-resolution.md` | Gradle plugin/dependency resolution and common JVM test only |
| `webview-unit` | `taskboard/status/webview-unit.md` | WebView desktop/fullscreen/caption unit tests only |
| `device-youtube` | `taskboard/status/device-youtube.md` | Authorized device/emulator validation only |
| `caption-bridge` | `taskboard/status/caption-bridge.md` | YouTube origin gating, JS injection, cue extraction, bridge contract/tests |
| `sherpa-tts` | `taskboard/status/sherpa-tts.md` | Native TTS lifecycle, queue, Config, and consumed CaptionCue contract |
| `blood-perf` | `taskboard/status/blood-perf.md` | benchmark-only tests and explicitly approved benchmark assets |
| `brand-apk` | `taskboard/status/brand-apk.md` | no code scope until owner approval |

## Integration

1. Owner updates only its status file and assigned code paths.
2. Owner records evidence and handoff in the status file.
3. Coordinator deduplicates dependencies and reviews the diff.
4. Coordinator approves integration to `exp`; it never modifies master.
