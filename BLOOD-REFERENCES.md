# Proposed Blood references

Scope snapshot: TV Bro `exp` is unchanged from `master` at `56f86b6abe203297656136e5cf6362b20c8d597c`; `origin/exp` has no commit difference. The curated catalog is revision `26de97fd5b25222f2e6c9b673b8887365ed68241`. No dependencies or source from these references should be copied into TV Bro by this proposal.

## Decisions

| Candidate | Upstream URL | Exact revision | License | Compiler pin | Android ABI evidence | Footprint | Intended use | Verified evidence | Limitations | Decision |
|---|---|---|---|---|---|---|---|---|---|---|
| Blood 0.0.28 | https://github.com/anomalyco/blood | `c3b7430d145ebedb7248e0b92a86780d14c8c211` | MIT | `v0.0.28` | Official target doc: `android-arm64` / arm64-v8a, API 28+, cross-compile via NDK; no arm32/x86/x86_64 Android target in the target table | Compiler and toolchain; WASM/FFI packages as selected | Compiler, native Android cdylib, WASM exports, FFI, bounded task loops, allocation/perf counters | `docs/targets.md`, `docs/guide/ffi.md`, `docs/guide/concurrency.md`, `docs/guide/perf.md` and exact tag | Official Android support is cross-compile/API 28+; TV Bro does not need a compiler rewrite | reference-only |
| lingua-blood | https://github.com/JonasDoesThings/lingua-blood | `fa8330fcdc5008e2d54bd517e6432b5e9c7ac0e2` | Apache-2.0 plus model/tokenizer upstream terms | Blood 0.0.28; v1.0.0-rc.3 package guidance | No Android ARM build or TV measurement; WASM and native Apple M1 measurements | 266 MB models shared by 76 languages; browser/native package | Language detection and WASM-to-JavaScript interoperability | 225,790-text parity; 600-text benchmark: WASM 0.025 ms median vs 2.285-2.318 ms, native 0.017 ms vs 2.398 ms | Large models, blocking detection, Apple M1-only benchmark, no Android ARM evidence | test candidate |
| blood-web-ports | https://github.com/Zhang-JiahangH/blood-web-ports | `b015106fc16380e21e6b0a2103998a640b9655eb` | MIT | Blood 0.0.28; blood-web v4 pins `ed824e8`/`7fa7b4e` | No Android TV or native ABI evidence; browser/WASM only | Core npm package has no required runtime dependency; optional CodeMirror/Chart.js peers | Bounded command queue and Blood/Wasm-JavaScript bidirectional bridge | Chrome verification for protocol, types, standalone HTML and browser interactions; 32-command/16 KiB limits | Experimental; no persistent delivery/timeouts; not a WebView bridge and no TV measurement | test candidate |
| blood-subtitle | https://github.com/Sepinz/blood-subtitle | `7e014e90080219204a5239639d1852761ecbd34a` | MIT | README tested with Blood 0.0.25; no 0.0.28 pin | No Android or ARM evidence | No dependencies or C code | Pure SRT/WebVTT parsing, conversion and timing shifts | API and parser test commands are documented; no Android or cross-implementation measurement | Stale compiler pin, known malformed-file edge cases, no measured TV Bro benefit | reject |
| blood-stt | https://github.com/forktheseguys/blood-stt | `2fb772b29bbe92bda003717d8d09748d4e8bf197` | Apache-2.0 | Version 0.1.1 measurements; no exact catalog compiler pin | Linux/macOS measurements only; no Android ABI/TV evidence | Speech models 30 MB to over 335 MB plus runtime dependencies | Offline speech-to-text and language recognition | Measured CPU/GPU latency and memory; includes 4-thread Linux and M4 comparisons | STT, not TTS; model size and desktop GPU/CPU setup, no Android benefit | reject |
| blood-i18n | https://github.com/Kyza/blood-i18n | `edc62affe871b78c5a93c479299f93196aa46677` | License file not present in the inspected checkout | README requires 0.0.22 or newer, not 0.0.28 | No Android ABI evidence | Pure generated enum dispatch; optional JSON catalog | Compile-time/localized message formatting, not machine translation | Repository has compile-time and runtime examples plus benchmark evidence | Ambiguous license, no automatic or offline translation engine, no Android/TV measurement | reject |
| blood-benchmarks | https://github.com/anomalyco/blood-benchmarks | `3834e197aa3d716287d1f4e27a5f9e0a0bc3db5` | MIT | workspace pins Blood 0.0.29; displayed receipts are primarily 0.0.17 | No Android TV evidence | Python/Node harness plus native benchmark dependencies | Cross-language performance measurement and methodology | Methodology and many raw receipts; some qualified wins, many inconclusive/provisional results | Shared/cloud VM and old compiler receipts; not a 0.0.28 Android result | reject |
| Blood Native | https://github.com/erkamyaman/blood-native | `a646914a31dc358779a226ef25539e18e63555cb` | MIT | README pins Blood 0.0.30; Plasma experimental | Android host and arm64 emulator evidence; official line also mentions arm64 only | Expo/React Native/Fabric or Plasma native host; substantial SDK/toolchain footprint | Native Android UI in Blood | Android emulator/layout and Media3 examples | Early alpha; no WebView/browser/WebEngine bridge; TV/D-pad/physical-device validation incomplete; compiler pin mismatch | reference-only |
| blood-web | https://github.com/anomalyco/blood-web | `3d09b9d3a2099c84f9745422fa05c2d1a091cdfa` | MIT | Blood 0.0.28-compatible in current checkout; exact package pin not in this snapshot | WASM/browser only | Web framework and browser runtime dependencies | Static/server-rendered Blood pages with WASM islands | Build and browser examples | Not an Android host and no measured TV Bro interoperability gain | reference-only |

## Official 0.0.28 implementation references

- Android target: `android-arm64`, API 28+, arm64 only in the target table.
- FFI/WASM: `ffi: Ffi`, `@export`, C ABI, WebAssembly imports/exports and `blood_alloc`/`blood_free`.
- Bounded work: `std.tasks.for_n_bounded`/`for_n_unordered`, max 64 workers, plus scoped task limits.
- Performance: `std.perf.now_ns`, allocation/copy counters and `blood bench`.
- Native UI: `pkg/ui` and `pkg/tui` are references for rendering concepts, not TV Bro integration targets.

## Rejected for the current upgrade

- Direct Android rewrite: none of the candidates currently embeds TV Bro's WebView or GeckoView engine.
- TTS/offline machine translation: no catalog candidate with an Android/TV, 0.0.28, measured implementation was found.
- Android/TV candidate: `blood-native` and `oxide` are not added as test candidates because their Android evidence is emulator/arm64 and lacks WebEngine interoperability.
- Copying benchmark results into production decisions: all external numbers are non-Android and no measured TV Bro workload exists.

## Suggested test-only gates

1. `lingua-blood`: build the pinned 0.0.28 WASM module and one arm64-Android smoke program, then compare 76-language vs a 12-language subset in startup, RSS and detection latency.
2. `blood-web-ports`: run the 32-command/16 KiB queue in a disposable WebView JavaScript bridge, but only if it remains compatible with TV Bro's existing page scripts and no extra JavaScript runtime is required.

Do not add either to `:app`, `:app:common`, `:app:gecko`, Gradle, package manifests, or assets until a test proves a measured TV Bro benefit.
