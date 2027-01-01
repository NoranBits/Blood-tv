# Offline Translator evidence/status

- Task ID: `OFFLINE-AIDL-001`
- Owner: `offline-translator`
- Branch: no implementation branch; review only
- Dependency: Sony ABI and installed/known-signed Offline Translator package
- Status: BLOCKED_RUNTIME
- Evidence labels: SOURCE_CONFIRMED / TESTED / OWNER_OBSERVED / UNKNOWN

## Verified evidence

- SOURCE_CONFIRMED: the Blood TV checkout contains no `*.aidl`, no `ITranslationService` reference, and no existing Offline Translator adapter or package binding.
- SOURCE_CONFIRMED: existing reusable subtitle and queue foundations are:
  - `app/common/src/main/java/com/phlox/tvwebbrowser/webengine/PageVideos.kt:46-64`
  - `app/src/main/java/com/phlox/tvwebbrowser/player/NativePlayer.kt:260-266`
  - `app/src/main/java/com/phlox/tvwebbrowser/utils/SerialWriteQueue.kt:10-38`
  - `app/src/test/java/com/phlox/tvwebbrowser/utils/SerialWriteQueueTest.kt`
  - `app/src/test/java/com/phlox/tvwebbrowser/player/PlayerTracksTest.kt:78-108`
  - `app/src/test/java/com/phlox/tvwebbrowser/webengine/PageVideoReportsTest.kt`
- SOURCE_CONFIRMED: upstream release tag v0.9.0 source SHA `cfd92e985fbcc33a02a3765e286e83ab9d2f5d79` exports `AidlTranslationService` as action `dev.davidv.translator.ITranslationService`.
- SOURCE_CONFIRMED: public AIDL declares `translate(text, fromLanguage, toLanguage, callback)` and `translateHtml(html, fromLanguage, toLanguage, callback)` with an oneway result/error callback.
- SOURCE_CONFIRMED: upstream release assets are:
  - `translator-arm64-0.9.0.apk`, SHA-256 `f0e5358a5e6a33d1a65d6741dd9d39ea6f4982c7eeb49ce7f38721a1fee17b67`
  - `translator-arm64-noaccessibility-0.9.0.apk`, SHA-256 `7d18088af8223b8ea271d0367edd1839a6428f7ed7485739bdf905b1f95a093b`
  - `translator-armv7-0.9.0.apk`, SHA-256 `e8c5a11efc6e12f3f0b14dce5320361df05e8695a001eee432d99a5d885f0077`
- SOURCE_CONFIRMED: upstream v0.9.0 release README states complete on-device/offline translation and that the API is in `ITranslationService.aidl`; it supports Hungarian and exposes TTS separately.
- SOURCE_CONFIRMED: upstream app manifest exports TTS as `TranslatorTtsService`, so TTS must remain opt-in and must not be started as part of caption translation.
- TESTED: no local Blood TV build/test was run because Java/JAVA_HOME is unavailable in this session.
- UNKNOWN: Sony XR-55A83J actual ABI and Android userspace, installed package/signature, AIDL bind, model pack, en→hu accuracy, and Hungarian TTS voice.
- UNKNOWN: no live YouTube gear/caption/translation/audio-track UI evidence exists in this checkout.

## Release/flavor/ABI checklist

1. Use the upstream v0.9.0 manifest as binding evidence only; do not install or infer runtime support from source alone.
2. Detect Sony ABI with `ro.product.cpu.abi` and `ro.product.cpu.abilist`.
3. Prefer ARM64 no-accessibility if Sony is 64-bit and accessibility is not required by the caption fallback.
4. Use ARMv7 full only for an actually 32-bit Sony userspace, and verify native library availability before binding.
5. Record exact package, signing certificate SHA-256, version name/code, ABI, and release flavor; the upstream README signing certificate SHA-256 is `2B:38:06:E7:45:D8:09:01:8A:51:BE:58:D0:63:5F:FC:74:CC:97:33:43:94:07:AB:1E:FB`.
6. Do not select a flavor or ABI from APK filename alone; verify installed package and native libraries.

## Minimal AIDL integration checklist

- Add source-owned AIDL interfaces identical to upstream v0.9.0 only after coordinator approval.
- Expose no online fallback or hidden endpoint.
- Bind explicitly to package `dev.davidv.translator` and action `dev.davidv.translator.ITranslationService`.
- Require an exact package/signing identity or reject the bind; record mismatch as a blocker.
- Call `translateHtml` for WebVTT/HTML-like cue text only, with `fromLanguage="en"` and `toLanguage="hu"`; fixed pair first.
- Keep plain `translate` only for already stripped cue text.
- On no result/error, stop without a network fallback.
- No logging of cue text, model data, package metadata beyond the task evidence needed for diagnosis, or translated content.
- Keep TTS binding and locale selection entirely separate and opt-in.
- Separate translation-panel state from the cue adapter; do not rewrite YouTube controls or replace the official player.

## Bounded queue/cancellation checklist

- Coalesce cue text into bounded batches; preserve cue timestamps and order.
- Maximum queue size: small and explicitly bounded; reject/drop overflow before allocating more memory.
- Deduplicate identical cue text and cache the latest bounded translated result only.
- Cancel pending work on seek, pause, tab switch, player exit, or binding loss.
- Discard stale callbacks whose cue/page/generation token no longer matches.
- Never translate after the request is canceled or the page is hidden.
- Use one result callback queue with a strict timeout and service-disconnect cleanup.

## Tests

1. **JVM correctness:** reuse `PageVideoReportsTest`, `PageVideoReports` subtitle de-duplication, `PageSubtitle.mimeType`, `SerialWriteQueueTest`, and `PlayerTracksTest` before any UI integration.
2. **JVM fake-AIDL adapter:** synthetic plain text and HTML, fixed en→hu arguments, result/error callback, timeout, disconnect, stale callback, seek/pause cancellation, overflow, de-duplication, and no online call.
3. **AIDL instrumented bind:** explicit package/action bind, exact signer check, service connect/disconnect, 10-second connect timeout, 30-second result timeout, and a Hungarian model availability result.
4. **Caption correctness:** preserve markup and `translate=no` spans, fixed source/target codes, cue identity/timing, and no source text mutation.
5. **D-pad UI:** only after runtime: native gear, captions, Hungarian Auto-translate, and audio-track controls remain reachable; translation fallback never steals remote focus or page fullscreen.
6. **TTS:** opt-in only; no TTS call in subtitle/translation tests; verify Hungarian locale and fallback behavior only on an installed TTS engine.

## Blockers

- No existing adapter or AIDL source in this repository.
- No JDK/Gradle environment here, so no build/test execution.
- Sony ABI and Android userspace are unknown.
- Installed package, signature, bind, language-pack state, and actual en→hu/TTS behavior are unknown.
- YouTube runtime UI is untested and the owner observation in E04 is not evidence of a browser reproduction.

## Handoff

- No code, APK, package install, push, or hidden YouTube endpoint operation was performed.
- Next proof: package/signature/ABI and explicit AIDL bind on the Sony or a matching arm64/armv7 Android TV image.
