(function () {
    var allowed = /(^|\.)youtube\.com$/.test(location.hostname) ||
        /(^|\.)youtu\.be$/.test(location.hostname);
    if (!allowed || window !== window.top || window.TVBroCaptions) return;
    var port = window.TVBroCaptionPort;
    if (!port) return;
    var connected = false;
    var nodesSeen = 0;
    var verified = false;
    var navigating = false;
    function send(kind, a, b, c) {
        if (!connected && kind !== "hello") return false;
        try {
            port.postMessage(JSON.stringify([documentId, navigationGeneration, kind, a, b, c, nodesSeen]));
            return true;
        } catch (_) { return false; }
    }

    // Precompiled regexes avoid per-mutation allocation overhead on TV WebView.
    var TAG_RE = /<[^>]*>/g;
    var ENTITY_NBSP_RE = /&nbsp;|&#160;/g;
    var ENTITY_AMP_RE = /&amp;/g;
    var ENTITY_LT_RE = /&lt;/g;
    var ENTITY_GT_RE = /&gt;/g;
    var CTRL_RE = /[\u0000-\u001F\u007F]+/g;
    var SPACE_RE = /\s+/g;

    function normalize(text) {
        var s = String(text || "");
        if (!s) return "";
        return s.replace(TAG_RE, " ")
            .replace(ENTITY_NBSP_RE, " ").replace(ENTITY_AMP_RE, "&")
            .replace(ENTITY_LT_RE, "<").replace(ENTITY_GT_RE, ">")
            .replace(CTRL_RE, " ")
            .replace(SPACE_RE, " ").trim();
    }

    var lastRaw = null;
    var normalizedRaw = null;
    var lastText = null;
    var lastResetUrl = location.href;
    var navigationGeneration = 0;
    var observer = null;
    var rafScheduled = false;

    // Cached DOM references eliminate repeated querySelector calls on every tick/mutation.
    var cachedVideo = null;
    var cachedContainer = null;
    var captionSelectionInProgress = false;
    var captionSelectionAttemptGeneration = -1;
    var captionSelectionAttemptUrl = null;

    // Lightweight runtime metrics for verifying CPU/polling improvements on TV hardware.
    var stats = {
        reports: 0,
        skippedDuplicates: 0,
        mutations: 0,
        fallbackTicks: 0,
        totalReportMs: 0
    };

    function reportStatus(status, detail) {
        if (!verified) send("status", status, detail || "");
        window.TVBroCaptionsStatus = {
            status: status,
            detail: detail || "",
            navigationGeneration: navigationGeneration
        };
    }

    function getVideo() {
        if (cachedVideo && cachedVideo.isConnected && !cachedVideo.paused && !cachedVideo.ended &&
            cachedVideo.getClientRects().length) return cachedVideo;
        var videos = Array.from(document.querySelectorAll("video")).filter(function (v) {
            return v.getClientRects().length && !v.closest('[aria-hidden="true"]');
        });
        var next = videos.find(function (v) { return !v.paused && !v.ended; }) || videos[0];
        if (next !== cachedVideo) cachedContainer = null;
        cachedVideo = next;
        return cachedVideo;
    }

    function playerRoot() {
        var v = getVideo();
        return v && v.closest(".html5-video-player, #movie_player, ytm-player") || document;
    }

    function getCaptionContainer() {
        var root = playerRoot();
        if (!cachedContainer || !cachedContainer.isConnected || !root.contains(cachedContainer)) {
            cachedContainer = root.querySelector(".ytp-caption-window-container, .caption-window, .ytp-caption-window, .captions-text");
        }
        return cachedContainer;
    }

    var huEvidence = null;
    var retryAfter = 0;
    var failures = 0;
    var observedTracks = null;
    function invalidateTrack() {
        huEvidence = null;
        if (verified) {
            verified = false;
            lastText = null;
            lastRaw = null;
            send("reset");
            send("status", "unverified", "Track changed");
        }
    }

    function playerTrackLanguage(player) {
        try {
            if (player && typeof player.getOption === "function") {
                var track = player.getOption("captions", "track");
                if (track && typeof track === "object") {
                    if (track.translationLanguage && track.translationLanguage.languageCode) {
                        return String(track.translationLanguage.languageCode);
                    }
                    if (track.languageCode) return String(track.languageCode);
                }
            }
        } catch (_) {}
        return "";
    }

    function hungarianTrack(checkMenu, sampleText) {
        var video = getVideo();
        if (!video) return false;
        var player = playerRoot();
        var tracks = video.textTracks;
        if (observedTracks !== tracks) {
            if (observedTracks && observedTracks.removeEventListener)
                observedTracks.removeEventListener("change", invalidateTrack);
            observedTracks = tracks;
            if (tracks && tracks.addEventListener) {
                tracks.addEventListener("change", function () {
                    for (var t = 0; tracks && t < tracks.length; t++) {
                        var track = tracks[t];
                        if (track.mode === "showing" && track.language &&
                            (!track.kind || /^(captions|subtitles)$/.test(track.kind)) &&
                            !/^hu(?:n)?(?:-|$)/i.test(track.language)) {
                            invalidateTrack();
                            return;
                        }
                    }
                });
            }
        }
        if (huEvidence && (huEvidence.video !== video || huEvidence.src !== video.currentSrc ||
            huEvidence.url !== location.href || huEvidence.generation !== navigationGeneration ||
            huEvidence.doc !== documentId)) invalidateTrack();
        function remember(yes) {
            var hadEvidence = !!huEvidence;
            huEvidence = yes ? {video:video, src:video.currentSrc, url:location.href,
                generation:navigationGeneration, doc:documentId} : null;
            if (!yes && hadEvidence) {
                verified = false;
                lastText = null;
                lastRaw = null;
                send("reset");
            }
            return yes;
        }
        var apiLang = playerTrackLanguage(player);
        if (apiLang) {
            return remember(/^hu(?:n)?(?:-|$)/i.test(apiLang));
        }
        for (var i = 0; tracks && i < tracks.length; i++) {
            if (tracks[i].mode === "showing" && tracks[i].language &&
                (!tracks[i].kind || /^(captions|subtitles)$/.test(tracks[i].kind)))
                return remember(/^hu(?:n)?(?:-|$)/i.test(tracks[i].language));
        }
        var label = player.querySelector(".ytp-subtitles-button[aria-pressed], button[aria-pressed][aria-label*=Captions i]");
        if (checkMenu || captionSelectionInProgress) {
            var rows = menuItems();
            for (var r = 0; r < rows.length; r++) {
                var row = rows[r];
                var value = visibleTextOf(row);
                if (/^(?:Hungarian|Magyar)(?:$|\s|\(|\/)/i.test(value) ||
                    /(?:^|\s)(?:Hungarian|Magyar)(?:$|\s|\()/i.test(value)) {
                    if (isSelectedControl(row)) return remember(true);
                }
            }
        }
        if (label) {
            var labelText = label.getAttribute("aria-label") || "";
            if (/(?:^|[:\s>)])(?:Hungarian|Magyar)(?:$|\s|\()/i.test(labelText) &&
                label.getAttribute("aria-pressed") === "true") return remember(true);
        }
        return !!huEvidence;
    }

    var fullTranscriptAttempt = null;
    function hungarianTranscriptUrl() {
        var response = window.ytInitialPlayerResponse;
        if (!response && window.ytplayer && window.ytplayer.config &&
            window.ytplayer.config.args && window.ytplayer.config.args.raw_player_response) {
            try { response = JSON.parse(window.ytplayer.config.args.raw_player_response); } catch (_) {}
        }
        var tracks = response && response.captions &&
            response.captions.playerCaptionsTracklistRenderer &&
            response.captions.playerCaptionsTracklistRenderer.captionTracks;
        if (!tracks || !tracks.length) return null;
        for (var i = 0; i < tracks.length; i++) {
            var track = tracks[i];
            var languageCode = String(track.languageCode || "");
            if (/^hu(?:n)?(?:-|$)/i.test(languageCode) && track.baseUrl) return track.baseUrl;
        }
        for (var j = 0; j < tracks.length; j++) {
            var candidate = tracks[j];
            var translations = candidate.translationLanguages || [];
            for (var k = 0; k < translations.length; k++) {
                if (/^hu(?:n)?(?:-|$)/i.test(String(translations[k].languageCode || "")) && candidate.baseUrl) {
                    var sep = candidate.baseUrl.indexOf("?") >= 0 ? "&" : "?";
                    return candidate.baseUrl + sep + "tlang=hu&fmt=vtt";
                }
            }
        }
        return null;
    }

    function parseVttTime(value) {
        var parts = String(value || "").trim().split(":");
        var seconds = 0;
        for (var i = 0; i < parts.length; i++) seconds = seconds * 60 + parseFloat(parts[i].replace(",", "."));
        return isFinite(seconds) ? Math.round(seconds * 1000) : 0;
    }

    function fetchFullHungarianTranscript() {
        if (!connected || navigating || !playing()) return;
        var key = location.href + "|" + navigationGeneration;
        if (fullTranscriptAttempt === key) return;
        fullTranscriptAttempt = key;
        var url = hungarianTranscriptUrl();
        if (!url) return;
        fetch(url, {credentials:"include"}).then(function (response) {
            if (!response.ok) throw new Error("caption track fetch failed");
            return response.text();
        }).then(function (text) {
            if (location.href + "|" + navigationGeneration !== key) return;
            var cues = [];
            var blocks = String(text || "").replace(/\r/g, "").split(/\n\n+/);
            for (var i = 0; i < blocks.length && cues.length < 5000; i++) {
                var lines = blocks[i].split("\n");
                var timing = lines.find(function (line) { return line.indexOf(" --> ") >= 0; });
                if (!timing) continue;
                var parts = timing.split(" --> ");
                var start = parseVttTime(parts[0].split(" ")[0]);
                var end = parseVttTime(parts[1].split(" ")[0]);
                var textLines = lines.slice(lines.indexOf(timing) + 1);
                var cueText = normalize(textLines.join(" "));
                if (cueText) cues.push([start, end, cueText]);
            }
            if (!cues.length) return;
            if (!send("status", "hu_verified", "Hungarian full transcript")) return;
            send("batch", JSON.stringify(cues));
        }).catch(function () {
            fullTranscriptAttempt = null;
        });
    }

    function visibleText() {
        var container = getCaptionContainer();
        if (!container) return "";
        // Avoid offsetParent (forces synchronous layout reflow); skip explicitly hidden containers.
        if (container.style && container.style.display === "none") return "";
        var nodes = container.querySelectorAll(".ytp-caption-segment");
        if (!nodes.length) nodes = container.matches(".captions-text") ? [container] : container.querySelectorAll(".captions-text");
        nodesSeen = nodes.length;
        var len = nodes.length;
        if (len === 0) return "";
        var rawParts = [];
        for (var i = 0; i < len; i++) {
            var node = nodes[i];
            if (!node.getClientRects().length || node.closest('[aria-hidden="true"]') ||
                window.getComputedStyle(node).visibility === "hidden") continue;
            var raw = node.textContent || "";
            if (raw && rawParts.indexOf(raw) < 0) rawParts.push(raw);
        }
        if (rawParts.length === 0) return "";
        var joined = rawParts.join(" ");
        // Fast-path: skip regex normalization when raw DOM text is unchanged.
        if (joined === lastRaw) return normalizedRaw;
        lastRaw = joined;
        normalizedRaw = normalize(joined);
        return normalizedRaw;
    }

    function position() {
        var video = getVideo();
        return video ? video.currentTime : 0;
    }

    function playing() {
        var video = getVideo();
        return !!video && !document.hidden && !stalled && !video.seeking &&
            !video.paused && !video.ended && video.readyState >= 2;
    }

    function reset(event) {
        if (event && event.target && event.target.tagName === "VIDEO" && event.target !== cachedVideo) return;
        cancelSelection();
        mixOriginal(null);
        verified = false;
        lastRaw = null;
        lastText = null;
        send("reset");
        send("status", "unknown", "Playback reset");
    }

    function report() {
        var t0 = performance.now ? performance.now() : 0;
        if (!connected || navigating || !playing()) return;
        nodesSeen = 0;
        var text = visibleText();
        var hu = hungarianTrack(false, text);
        if (hu !== verified) {
            if (!send("status", hu ? "hu_verified" : "unverified", hu ? "Hungarian" : "Unknown track")) return;
            window.TVBroCaptionsStatus = {status: hu ? "hu_verified" : "unverified", navigationGeneration: navigationGeneration};
            verified = hu;
            lastText = null;
        }
        if (!hu) { lastText = ""; lastRaw = null; return; }
        if (text === lastText) {
            stats.skippedDuplicates++;
            return;
        }
        if (!send("cue", text.slice(0, 512), position(), true)) return;
        lastText = text;
        stats.reports++;
        if (performance.now) {
            stats.totalReportMs += (performance.now() - t0);
        }
    }

    // Coalesce bursts of YouTube caption segment mutations into at most one report per animation frame.
    function scheduleReport() {
        stats.mutations++;
        if (rafScheduled) return;
        rafScheduled = true;
        var run = function () {
            rafScheduled = false;
            report();
        };
        if (typeof requestAnimationFrame === "function") {
            requestAnimationFrame(run);
        } else {
            setTimeout(run, 16);
        }
    }

    function observeCaptions() {
        if (observer) observer.disconnect();
        var container = getCaptionContainer();
        if (!container) return;
        // subtree: true is required because YouTube updates text inside child .ytp-caption-segment nodes;
        // scoping strictly to the caption container avoids whole-document mutation storms.
        observer = new MutationObserver(scheduleReport);
        observer.observe(container, {
            childList: true,
            characterData: true,
            subtree: true
        });
    }

    function visibleTextOf(element) {
        if (!element) return "";
        return normalize(element.getAttribute("aria-label") || element.textContent || "");
    }

    function isSelectedControl(element) {
        if (!element) return false;
        var pressed = element.getAttribute("aria-pressed");
        var checked = element.getAttribute("aria-checked");
        var selected = element.getAttribute("aria-selected");
        if (pressed === "true" || checked === "true" || selected === "true") return true;
        if (element.classList &&
            (element.classList.contains("selected") || element.classList.contains("active") ||
             element.classList.contains("ytp-menuitem-selected"))) return true;
        var icon = element.querySelector("[aria-label*=Selected i], [aria-label*=Kiv\u00e1lasztva i], " +
            ".ytp-menuitem-toggle-checkbox, .ytp-menuitem-checkmark");
        return !!icon;
    }

    function visibleControl(el) {
        return !!el && !el.disabled && !el.hidden && el.getClientRects().length > 0 &&
            !el.closest('[aria-hidden="true"], [aria-disabled="true"]') &&
            window.getComputedStyle(el).visibility !== "hidden";
    }

    function menuItems() {
        var root = playerRoot();
        if (root === document) return [];
        var items = Array.from(root.querySelectorAll(
            ".ytp-menuitem, [role=menuitem], [role=menuitemradio], [role=option], [role=radio], button"
        ));
        // Mobile sheets may be mounted outside the player. Only inspect the active visible sheet.
        var sheets = document.querySelectorAll(
            "ytm-bottom-sheet-renderer, ytm-menu-service-item-renderer[role=dialog], ytm-player-settings, " +
            "ytm-menu-popup-renderer, [role=dialog][aria-modal=true], .player-settings-menu"
        );
        var sheet = Array.from(sheets).filter(visibleControl).pop();
        if (sheet) items = Array.from(sheet.querySelectorAll(
            "button, [role=button], [role=menuitem], [role=menuitemradio], [role=radio], [role=option], " +
            "ytm-menu-service-item-renderer, ytm-list-item-renderer"
        )).concat(items);
        return items.filter(visibleControl);
    }

    function findClickableByText(labels) {
        return menuItems().find(function (candidate) {
            var text = visibleTextOf(candidate).toLowerCase();
            return labels.some(function (value) {
                var label = value.toLowerCase();
                return text === label || text.indexOf(label + ":") === 0 || text.indexOf(label + " ") === 0 || text.indexOf(label + "(") === 0;
            });
        });
    }

    function clickElement(element) {
        if (!element) return false;
        element.click();
        return true;
    }

    function openCaptionSettings() {
        var root = playerRoot();
        if (root === document) return false;
        var direct = root.querySelectorAll(
            '.ytp-subtitles-button, .ytp-caption-button, [data-tooltip-target-id*="caption" i], ' +
            'button[aria-label*="Captions" i], [role=button][aria-label*="Captions" i], ' +
            'button[aria-label*="Felirat" i], [role=button][aria-label*="Felirat" i]'
        );
        var captionControl = Array.from(direct).find(visibleControl);
        if (captionControl) {
            if (captionControl.getAttribute("aria-expanded") === "true") return true;
            return clickElement(captionControl);
        }
        var settings = root.querySelectorAll(
            '.ytp-settings-button, .player-settings-icon, .player-settings-button, ' +
            'button[aria-label*="Settings" i], [role=button][aria-label*="Settings" i], ' +
            'button[aria-label*="Be\u00e1ll\u00edt\u00e1s" i], [role=button][aria-label*="Be\u00e1ll\u00edt\u00e1s" i]'
        );
        var control = Array.from(settings).find(visibleControl);
        return !!control && (control.getAttribute("aria-expanded") === "true" || clickElement(control));
    }

    var selectionTimer = null;
    var selectionVideo = null;
    var selectionSource = null;
    var stalled = false;

    function cancelSelection() {
        clearTimeout(selectionTimer);
        selectionTimer = null;
        if (captionSelectionInProgress) captionSelectionAttemptGeneration = -1;
        captionSelectionInProgress = false;
    }

    function selectHungarianTranslation() {
        var video = getVideo();
        if (!connected || navigating || !playing() || captionSelectionInProgress) return;
        var generation = navigationGeneration;
        var url = location.href;
        var same = captionSelectionAttemptGeneration === generation && captionSelectionAttemptUrl === url &&
            selectionVideo === video && selectionSource === video.currentSrc;
        if (same && (!retryAfter || failures >= 3 || Date.now() < retryAfter)) return;
        if (!same) failures = 0;
        retryAfter = 0;
        selectionVideo = video;
        selectionSource = video.currentSrc;
        captionSelectionAttemptGeneration = generation;
        captionSelectionAttemptUrl = url;
        if (hungarianTrack(true)) {
            scheduleReport();
            return;
        }
        captionSelectionInProgress = true;
        reportStatus("selecting", "Selecting Hungarian translation");

        function unavailable(reason) {
            captionSelectionInProgress = false;
            failures++;
            retryAfter = Date.now() + failures * 4000;
            reportStatus("translation_unavailable", reason);
        }

        function step(index, retries) {
            if (!captionSelectionInProgress || navigating || generation !== navigationGeneration ||
                location.href !== url || getVideo() !== video || !playing()) {
                cancelSelection();
                return;
            }
            if (hungarianTrack(true)) {
                captionSelectionInProgress = false;
                scheduleReport();
                return;
            }
            var options = [
                ["Subtitles/CC", "Subtitles", "Captions", "Feliratok", "Felirat"],
                ["Auto-translate", "Automatikus ford\u00edt\u00e1s"],
                ["Hungarian", "Magyar"]
            ];
            var option = index < options.length && findClickableByText(options[index]);
            if (option) {
                clickElement(option);
                index++;
                retries = 0;
            } else if (++retries >= 6) {
                unavailable(["Captions unavailable", "Auto-translate unavailable",
                    "Hungarian unavailable", "Hungarian selection unconfirmed"][index]);
                return;
            }
            selectionTimer = setTimeout(function () { step(index, retries); }, 350);
        }

        var attempts = 0;
        function open() {
            if (!captionSelectionInProgress || navigating || generation !== navigationGeneration ||
                location.href !== url || getVideo() !== video || !playing()) {
                cancelSelection();
                return;
            }
            if (!findClickableByText(["Subtitles/CC", "Subtitles", "Captions", "Feliratok", "Felirat"]) &&
                !openCaptionSettings()) {
                if (++attempts < 6) selectionTimer = setTimeout(open, 450);
                else unavailable("YouTube caption settings unavailable");
                return;
            }
            selectionTimer = setTimeout(function () { step(0, 0); }, 200);
        }
        open();
    }

    port.onmessage = function (event) {
        if (String(event.data) !== String(documentId)) return;
        connected = true;
        verified = false;
        if (navigationGeneration) send("nav");
        scheduleReport();
        setTimeout(selectHungarianTranslation, 900);
        setTimeout(fetchFullHungarianTranscript, 1800);
    };
    send("hello");
    observeCaptions();

    document.addEventListener("pause", reset, true);
    document.addEventListener("ended", reset, true);
    document.addEventListener("waiting", function (event) {
        if (event.target !== getVideo()) return;
        stalled = true;
        reset();
    }, true);
    document.addEventListener("playing", function (event) {
        if (event.target !== getVideo()) return;
        stalled = false;
        scheduleReport();
        selectHungarianTranslation();
    }, true);
    window.addEventListener("pagehide", function () { stalled = true; reset(); }, true);
    window.addEventListener("pageshow", function () { stalled = false; }, true);
    document.addEventListener("visibilitychange", function () {
        if (document.hidden) reset();
    }, true);
    document.addEventListener("seeked", function (event) {
        if (event.target !== getVideo()) return;
        reset();
        send("seek", position());
    }, true);
    document.addEventListener("seeking", reset, true);
    document.addEventListener("loadeddata", function (event) {
        if (event.target !== getVideo()) return;
        huEvidence = null;
        cachedVideo = null;
        cachedContainer = null;
        captionSelectionAttemptGeneration = -1;
        reset();
        observeCaptions();
        setTimeout(selectHungarianTranslation, 900);
    }, true);
    document.addEventListener("yt-navigate-start", function () {
        huEvidence = null;
        navigationGeneration++;
        cachedVideo = null;
        cachedContainer = null;
        navigating = true;
        verified = false;
        send("nav");
        reset();
        if (observer) observer.disconnect();
    }, true);
    document.addEventListener("yt-navigate-finish", function () {
        huEvidence = null;
        navigationGeneration++;
        cachedVideo = null;
        cachedContainer = null;
        navigating = false;
        stalled = false;
        verified = false;
        send("nav");
        reset();
        observeCaptions();
        scheduleReport();
        setTimeout(selectHungarianTranslation, 900);
    }, true);
    window.addEventListener("popstate", function () {
        captionSelectionAttemptGeneration = -1;
        reset();
    }, true);
    window.addEventListener("hashchange", reset, true);

    // Bounded fallback polling reduced from 250 ms -> 1000 ms (75% fewer idle ticks);
    // skips work while tab is hidden or video is paused, and re-attaches observer if YouTube recreated DOM.
    setInterval(function () {
        if (document.hidden) return;
        stats.fallbackTicks++;
        if (!connected) { if (stats.fallbackTicks <= 5) send("hello"); return; }
        if (location.href !== lastResetUrl) {
            huEvidence = null;
            lastResetUrl = location.href;
            cachedVideo = null;
            cachedContainer = null;
            reset();
            observeCaptions();
        } else if (!cachedContainer || !cachedContainer.isConnected) {
            observeCaptions();
        }
        if (playing() && !navigating) {
            if (huEvidence) hungarianTrack(true);
            report();
            selectHungarianTranslation();
        }
    }, 1000);

    var mixedVideo = null;
    var baselineVolume = 1;
    var appliedVolume = null;
    function mixOriginal(percent) {
        var video = percent == null ? null : getVideo();
        if (mixedVideo && mixedVideo !== video) {
            if (Math.abs(mixedVideo.volume - appliedVolume) < 0.001) mixedVideo.volume = baselineVolume;
            mixedVideo = null;
        }
        if (!video || !playing()) return;
        if (mixedVideo !== video) {
            mixedVideo = video;
            baselineVolume = video.volume;
        } else if (Math.abs(video.volume - appliedVolume) >= 0.001) return;
        appliedVolume = baselineVolume * Math.max(0, Math.min(100, percent)) / 100;
        video.volume = appliedVolume;
    }

    window.TVBroCaptions = Object.freeze({
        mixOriginal: mixOriginal,
        normalize: normalize,
        visibleText: visibleText,
        position: position,
        reset: reset,
        stats: function () {
            return {
                reports: stats.reports,
                skippedDuplicates: stats.skippedDuplicates,
                mutations: stats.mutations,
                fallbackTicks: stats.fallbackTicks,
                avgReportMs: stats.reports > 0 ? (stats.totalReportMs / stats.reports) : 0
            };
        }
    });
})();
