# Blood TV (YouTube TV + Offline Hungarian Auto-Dub)

Lightweight Android TV wrapper built on the TV Bro WebView engine, narrowed specifically to **YouTube** with D-pad remote control and **offline Hungarian Auto-Dub** powered by crawled visible Hungarian captions and local Piper TTS (`com.k2fsa.sherpa.onnx.tts.engine`).

## Scope & Features
- **YouTube-focused playback:** Opens directly to YouTube (`youtube.com` / `youtu.be` / Google sign-in & media CDNs); uses Android's built-in WebView engine (`geckoExcluded`).
- **TV remote control:** D-pad/OK/Back navigation, fullscreen, and single-action **Refresh** (no multi-tab clutter).
- **Voice search:** Available inside YouTube.
- **User-agent compatibility:** Keeps YouTube playback and Google sign-in working smoothly on TV WebView.
- **Offline Hungarian Auto-Dub (opt-in, default off):**
  - Reads visible Hungarian auto-translated captions directly from the YouTube player (no second translation service or media downloads).
  - Synthesizes Hungarian speech locally via Sherpa-ONNX Piper **Anna** (`hu-HU`).
  - Reactively cancels/skips stale speech on pause, seek, and video navigation; deduplicates repeated captions; safely ducks/restores audio without overriding manual volume changes.

## Intentionally Out of Scope
- Multi-tab browsing & bookmarks (refresh only)
- Built-in download manager
- Browsing history
- General browser keyboard shortcuts

## Based On
Forked from **TV Bro** (discussion: https://forum.xda-developers.com/android/apps-games/tv-bro-browser-android-based-tvs-t3545295).

## License

The source code is licensed under the [BSD 3-Clause License](LICENSE.md). The name "TV Bro", the app icon and
the application id are not covered by it: forks need a name, an icon and an application id of their own. See the
[trademark policy](TRADEMARKS.md).
