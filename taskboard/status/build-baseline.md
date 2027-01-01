# Build baseline status

- Task ID: `BUILD-BASELINE-002`
- Owner: `build-baseline`
- Branch: no implementation branch; environment review only
- Dependency: JDK21, compileSdk37.1, Android SDK or a resolvable Gradle plugin repository
- Status: BLOCKED_TOOLCHAIN
- Acceptance criteria:
  - Record exact JDK/Gradle/SDK versions and checkout revision.
  - Run unchanged `genericGeckoExcluded` build separately from JVM tests.
  - Run `:app:common:testDebugUnitTest` only after plugin resolution succeeds.
- Evidence:
  - Cloud JDK21.0.13.1 was executable.
  - compileSdk37.1 was configured.
  - Android SDK/emulator/sdkmanager were unavailable.
  - Kotlin DSL plugin resolution failed before compilation.
- Handoff:
  - No source or dependency changes.
  - P10 or a separately assigned build owner supplies environment evidence.
