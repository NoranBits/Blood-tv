# Coordinator status

- Task ID: `COORDINATOR-001`
- Owner: `coordinator`
- Branch: `taskboard/coordinator`
- Dependency: None
- Status: IN_PROGRESS
- Acceptance criteria:
  - Shared index exists.
  - Agent status ownership is explicit.
  - Existing work is preserved.
  - No master/CI/push/session expansion occurs.
- Evidence:
  - Repository branch at `taskboard/coordinator`.
  - Base exp head: `56f86b6abe203297656136e5cf6362b20c8d597c`.
  - Existing untracked `BLOOD-REFERENCES.md` left untouched.
  - Cloud report received from `bt-cloud-exp-20270101-01`.
  - Cloud source/worktree: exp/remote `56f86b6abe203297656136e5cf6362b20c8d597c` / worktree `d27024ebfa0e46b386fb8aafc9387705d12d0d0c`.
  - Cloud JDK 21.0.13.1 was executable; compileSdk 37.1 was configured.
  - No Android SDK, Studio SDK environment, emulator, or sdkmanager was available.
  - `:app:common:testDebugUnitTest` stopped before compilation because `org.gradle.kotlin.kotlin-dsl:6.7.13` could not resolve from Gradle Central Plugin Repository; no repository files changed.
  - A cache-refresh retry confirms DNS resolution and HTTP 200 for the plugin marker POM, but Gradle Central Plugin Repository still does not find `org.gradle.kotlin.kotlin-dsl:6.7.13`; worktree unchanged.
  - Cloud/Linux environment has no mounted `C:\Program Files\Android`, `/mnt/c`, `/c`, or executable SDK/Studio path; JDK21 remains available, but Android SDK/emulator validation is blocked.
- Handoff:
  - Board structure is ready.
  - Player/translation agent is blocked by runtime targets.
  - Reconcile report after the Windows host provides a device or AVD.

## Forward plan

1. `build-baseline` supplies or confirms JDK21, compileSdk37.1/SDK and Gradle daemon evidence. This is a separate ownership task; coordinator does not install or duplicate it.
2. BUILD-BASELINE-002 runs only after that evidence: unchanged `exp`, `genericGeckoExcluded`, and common JVM tests. Build success and JVM-test success remain separate gates.
3. PLAYER-YOUTUBE-001 runs the stable YouTube desktop-watch URL on an emulator or Sony and records playback, D-pad, gear, captions, Hungarian translation, and audio tracks. No code change before this evidence.
4. OFFLINE-AIDL-003 verifies Sony ABI, package signature, explicit AIDL bind, model availability, and fixed en→hu behavior. TTS stays opt-in and separate.
5. BLOOD-PERF-004 compares only isolated workloads after a real Kotlin/JS baseline exists. JNI/WASM overhead, footprint, arm64/armv7 coverage, and 32-bit userspace remain gates.
6. BRAND-APK-005 starts only after verified implementation evidence and explicit owner permission to fork/package.

Stop condition: a runtime, package, or toolchain dependency is missing; no build, CI, install, push, master edit, or integration is inferred.

## Evidence reconciliation

- E01 — SOURCE_CONFIRMED — `exp` and baseline revision confirmed.
- E02 — SOURCE_CONFIRMED — compileSdk 37.1/JDK21 build requirement confirmed from repository; local D:\Android JDK17/API34 setup is insufficient.
- E03 — SOURCE_CONFIRMED / UNKNOWN — v0.9.0 release and manifest AIDL source confirmed; Sony ABI, installed package, signer, bind, and invocation unknown.
- E04 — OWNER_OBSERVED — desktop browser menu observed by owner; TV/mobile and this checkout are not yet reproduced.
- E05 — TESTED / UNKNOWN — L01 5/5 and L08 9/9 synthetic reports; L02/P04 Android build/device status unknown.
- E06 — SOURCE_CONFIRMED / UNKNOWN — Blood 0.0.28 ARM64 target source-confirmed; 32-bit ABI and JNI/WASM TV benefit unknown.

## Review reconciliation

- Reviewed taskboard index and all currently present status files.
- Finding: `OFFLINE-AIDL-001` in its status file does not match index task `OFFLINE-AIDL-003`; the owner must reconcile the ID without coordinator editing the assigned status file.
- Finding: `BUILD-BASELINE-002`, `BLOOD-PERF-004`, and `BRAND-APK-005` previously lacked dedicated status records. Dedicated records are now required before those tasks leave blocked/read-only state.
- Finding: runtime UI, Sony package/signature/ABI, and any Android build evidence remain unverified; no report is promoted to TESTED solely from source inspection or owner observation.
- Finding: no task currently has coordinator approval for code, APK, package install, CI, push, or integration.
- Handoff: keep the board at task reconciliation/review. Reconcile task IDs and add real owner/branch assignments before any implementation session.

## YouTube direction reconciliation

- Direction received: YouTube direct launch/navigation allowlist.
- WebView remains the only approved engine path; Gecko work requires explicit approval.
- One shared TTS lifecycle and sentence/cue cancellation are required.
- Caption observation is limited to a narrow YouTube container.
- No general browser chrome/feature expansion or broad UI/player/audio removal.
- Runtime timing remains UNVERIFIED until engine/device reproduction.

## YouTube workstream review

- New cloud task: restore Gradle plugin/dependency resolution and rerun the common JVM test with JDK21.2.
- New unit task: rerun only the smallest available WebView desktop/fullscreen/caption unit tests after the baseline passes.
- New device task: remains unauthorized until the user explicitly approves device validation.
- Constraint: source/branch must remain exp/latest in a dedicated worktree; no public push, CI, PR, publish, merge, master edit, or exp edit.
