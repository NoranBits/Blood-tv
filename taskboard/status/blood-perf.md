# Blood performance review status

- Task ID: `BLOOD-PERF-004`
- Owner: `blood-perf`
- Branch: no implementation branch; benchmark review only
- Dependency: identical corpus, real baseline, JDK/SDK environment, and device or emulator
- Status: READY_REVIEW
- Acceptance criteria:
  - Record exact revision and compiler/toolchain.
  - Compare an existing Kotlin/JS workload before any Blood implementation.
  - Report p50/p95, peak RSS/PSS, APK size/delta, and ABI coverage.
  - Require a concrete measured benefit before integration.
- Evidence:
  - Adblock benchmark structure is not itself a TV Bro Android proof.
  - Blood 0.0.28 ARM64 source evidence exists.
  - 32-bit ABI and JNI/WASM Android TV benefit remain unknown.
- Handoff:
  - Reference-only until an identical workload is measured.
  - No rewrite, dependency, APK, CI, or push action.
