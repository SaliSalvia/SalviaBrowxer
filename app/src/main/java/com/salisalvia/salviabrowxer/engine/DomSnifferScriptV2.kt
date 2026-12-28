package com.salisalvia.salviabrowxer.engine

/**
 * InShot/XDownloader-parity DOM sniffer (v2).
 *
 * Drop-in replacement for the JS returned by [MediaSnifferEngine.domSnifferScript].
 * Everything from the v1 script is preserved (HTML5 video/audio scan, JSON-LD, OpenGraph,
 * universal inline-source scan, MutationObserver, adaptive polling) and the payload gains
 * the three evidence signals the reference engine uses to pick the page's MAIN video:
 *
 *  1. `isPlaying` / `playedSeconds` / `isMuted` — the element the user is actually watching.
 *     XDownloader surfaces the playing video the moment it starts; a static heaviest-element
 *     guess is what made "main video" detection wrong on pages with previews/ads side by side.
 *  2. `intersectionRatio` — the fraction of the element currently inside the viewport
 *     (bounding-rect math, no IntersectionObserver dependency, so it also works inside
 *     scrolled containers on older WebViews).
 *  3. `viewportCenterOffsetPx` — distance from the element center to the viewport center;
 *     a hero player sits near the middle, suggested/related players sit far away.
 *  4. Direct media links (`<a href="...mp4">`) are reported too, so pages that only expose
 *     a download anchor still get full coverage ("all videos", not just <video> elements).
 *
 * The payload stays 100% backward compatible: `MediaSnifferEngine.parseDomMediaPayload`
 * reads the new keys with `opt*` calls, so an old bridge and a new page (or vice versa)
 * degrade gracefully instead of breaking detection.
 */
internal object DomSnifferScriptV2 {
    internal fun script(): String = DOM_SNIFFER_SCRIPT
}

private val DOM_SNIFFER_SCRIPT =
    """
    (function() {
        function scanMedia() {
            try {
                if (document.hidden) return;
                const list = [];
                const adRegex = /(ad[-_]?break|preroll|midroll|vast|vmap|doubleclick|imasdk|sponsored|ad-showing)/i;
                const pageTitle = document.title || '';
                const vw = window.innerWidth || (document.documentElement && document.documentElement.clientWidth) || 0;
                const vh = window.innerHeight || (document.documentElement && document.documentElement.clientHeight) || 0;

                document.querySelectorAll('video, audio').forEach((el, elementIndex) => {
                    const isAudio = el.tagName.toLowerCase() === 'audio';
                    const rect = el.getBoundingClientRect();
                    const area = Math.round(rect.width * rect.height);
                    const visible = rect.width >= 120 && rect.height >= 90 && el.offsetParent !== null;
                    const classText = (el.className || '') + ' ' + (el.id || '') + ' ' + ((el.parentElement && el.parentElement.className) || '');
                    const isAdEl = adRegex.test(classText);

                    // --- Playback-state evidence (the InShot "what is the user watching" signal) ---
                    let isPlaying = false;
                    try { isPlaying = !el.paused && !el.ended && el.readyState >= 2; } catch (e) {}
                    let playedSeconds = 0;
                    try {
                        for (var pi = 0; pi < el.played.length; pi++) {
                            playedSeconds += (el.played.end(pi) - el.played.start(pi));
                        }
                    } catch (e) {
                        try { playedSeconds = isFinite(el.currentTime) ? el.currentTime : 0; } catch (e2) {}
                    }
                    let isMuted = false;
                    try { isMuted = !!el.muted || el.volume === 0; } catch (e) {}

                    // --- Viewport evidence ---
                    const overlapW = Math.max(0, Math.min(rect.right, vw) - Math.max(rect.left, 0));
                    const overlapH = Math.max(0, Math.min(rect.bottom, vh) - Math.max(rect.top, 0));
                    const intersectionRatio = (rect.width > 0 && rect.height > 0)
                        ? Math.max(0, Math.min(1, (overlapW * overlapH) / (rect.width * rect.height)))
                        : 0;
                    const centerX = rect.left + rect.width / 2;
                    const centerY = rect.top + rect.height / 2;
                    const viewportCenterOffsetPx = (vw > 0 && vh > 0)
                        ? Math.round(Math.sqrt(Math.pow(centerX - vw / 2, 2) + Math.pow(centerY - vh / 2, 2)))
                        : 0;

                    const sources = [];
                    const dataSrc = el.getAttribute('data-src') || el.getAttribute('data-mp4') || el.getAttribute('data-hls') || '';
                    if (el.currentSrc) {
                        sources.push({ url: el.currentSrc, height: el.videoHeight || 0, label: '' });
                    }
                    if (el.src && el.src !== el.currentSrc) {
                        sources.push({ url: el.src, height: el.videoHeight || 0, label: '' });
                    }
                    if (dataSrc && dataSrc !== el.currentSrc && dataSrc !== el.src) {
                        sources.push({ url: dataSrc, height: el.videoHeight || 0, label: '' });
                    }
                    el.querySelectorAll('source').forEach(s => {
                        const sUrl = s.src || s.getAttribute('data-src') || '';
                        if (sUrl) {
                            const h = parseInt(s.getAttribute('res') || s.getAttribute('size') || '0', 10) || (el.videoHeight || 0);
                            const lbl = s.getAttribute('label') || '';
                            sources.push({ url: sUrl, height: h, label: lbl });
                        }
                    });

                    const primary = (sources[0] && sources[0].url) || '';
                    const isLive = el.duration === Infinity ||
                        (typeof MediaStream !== 'undefined' && el.srcObject instanceof MediaStream);
                    if (!primary && !isLive) return;
                    const sourceReference = primary ||
                        ('mediastream:' + window.location.origin + window.location.pathname +
                            '/__salvia_media_element_' + elementIndex);

                    list.push({
                        src: sourceReference,
                        sources: sources,
                        source: 'HTML5_ELEMENT',
                        isLive: isLive,
                        duration: isFinite(el.duration) ? el.duration : 0,
                        width: el.videoWidth || Math.round(rect.width),
                        height: el.videoHeight || Math.round(rect.height),
                        area: area,
                        visible: visible,
                        isAudio: isAudio,
                        isAdElement: isAdEl,
                        poster: el.poster || '',
                        title: pageTitle,
                        isPlaying: isPlaying,
                        playedSeconds: playedSeconds,
                        isMuted: isMuted,
                        intersectionRatio: intersectionRatio,
                        viewportCenterOffsetPx: viewportCenterOffsetPx
                    });
                });

                // Direct media links: pages that only expose <a href=".../clip.mp4"> anchors.
                // Extension matching checks the path part with indexOf lists (no regex
                // end-anchors) so the Kotlin raw string stays interpolation-free.
                var directSeen = {};
                var mediaExts = ['mp4','m4v','webm','mov','mkv','flv','mp3','m4a','aac','ogg','opus','wav','flac'];
                var audioExts = ['mp3','m4a','aac','ogg','opus','wav','flac'];
                document.querySelectorAll('a[href]').forEach(a => {
                    try {
                        if (list.length > 24) return;
                        var href = a.href || '';
                        if (!/^https?:\/\//i.test(href)) return;
                        if (adRegex.test(href) || adRegex.test((a.textContent || '').slice(0, 80))) return;
                        var cleanHref = href.split('#')[0].split('?')[0].toLowerCase();
                        var hrefExt = cleanHref.slice(cleanHref.lastIndexOf('.') + 1);
                        if (mediaExts.indexOf(hrefExt) === -1) return;
                        if (directSeen[href]) return;
                        directSeen[href] = 1;
                        list.push({
                            src: href,
                            sources: [{ url: href, height: 0, label: 'Direct Link' }],
                            source: 'HTML5_ELEMENT',
                            isLive: false,
                            duration: 0,
                            width: 0,
                            height: 0,
                            area: 240000,
                            visible: true,
                            isAudio: audioExts.indexOf(hrefExt) !== -1,
                            isAdElement: false,
                            poster: '',
                            title: (a.getAttribute('download') || a.textContent || pageTitle).trim().slice(0, 80) || pageTitle,
                            isPlaying: false,
                            playedSeconds: 0,
                            isMuted: false,
                            intersectionRatio: 0,
                            viewportCenterOffsetPx: 0
                        });
                    } catch (e) {}
                });

                // JSON-LD VideoObject extraction
                document.querySelectorAll('script[type="application/ld+json"]').forEach(sc => {
                    try {
                        const data = JSON.parse(sc.textContent || '{}');
                        const items = Array.isArray(data) ? data : [data];
                        items.forEach(item => {
                            const isAudioObject = item && item['@type'] === 'AudioObject';
                            const isVideoObject = item && item['@type'] === 'VideoObject';
                            if ((isVideoObject || isAudioObject) && item.contentUrl) {
                                list.push({
                                    src: item.contentUrl,
                                    sources: [{ url: item.contentUrl, height: isAudioObject ? 0 : 720, label: isAudioObject ? 'AudioObject' : 'VideoObject' }],
                                    source: 'JSON_LD',
                                    duration: 0,
                                    width: isAudioObject ? 0 : 1280,
                                    height: isAudioObject ? 0 : 720,
                                    area: isAudioObject ? 0 : 220000,
                                    visible: true,
                                    isAudio: isAudioObject,
                                    isAdElement: false,
                                    poster: (item.thumbnailUrl || item.image || ''),
                                    title: item.name || pageTitle,
                                    isPlaying: false,
                                    playedSeconds: 0,
                                    isMuted: false,
                                    intersectionRatio: 0,
                                    viewportCenterOffsetPx: 0
                                });
                            }
                        });
                    } catch(e) {}
                });

                // OpenGraph / Twitter video fallback
                const ogVideo = document.querySelector('meta[property="og:video"], meta[property="og:video:url"], meta[property="og:video:secure_url"], meta[name="twitter:player:stream"]');
                const ogImage = document.querySelector('meta[property="og:image"]');
                if (ogVideo && ogVideo.content && !list.some(i => i.src === ogVideo.content)) {
                    list.push({
                        src: ogVideo.content,
                        sources: [{ url: ogVideo.content, height: 720, label: 'OG Video' }],
                        source: 'OPEN_GRAPH',
                        duration: 0,
                        width: 1280,
                        height: 720,
                        area: 200000,
                        visible: true,
                        isAudio: false,
                        isAdElement: false,
                        poster: ogImage ? ogImage.content : '',
                        title: pageTitle,
                        isPlaying: false,
                        playedSeconds: 0,
                        isMuted: false,
                        intersectionRatio: 0,
                        viewportCenterOffsetPx: 0
                    });
                }

                const ogAudio = document.querySelector('meta[property="og:audio"], meta[property="og:audio:secure_url"]');
                if (ogAudio && ogAudio.content && !list.some(i => i.src === ogAudio.content)) {
                    list.push({
                        src: ogAudio.content,
                        sources: [{ url: ogAudio.content, height: 0, label: 'OG Audio' }],
                        source: 'OPEN_GRAPH',
                        duration: 0,
                        width: 0,
                        height: 0,
                        area: 0,
                        visible: true,
                        isAudio: true,
                        isAdElement: false,
                        poster: ogImage ? ogImage.content : '',
                        title: pageTitle,
                        isPlaying: false,
                        playedSeconds: 0,
                        isMuted: false,
                        intersectionRatio: 0,
                        viewportCenterOffsetPx: 0
                    });
                }

                if (list.length > 0 && mediaBridge()) {
                    mediaBridge().onMediaFound(JSON.stringify(list));
                }
                scanInlineSources(false);
            } catch (err) {}
        }

        // Universal inline-source scan: the page's own HTML — including inline player
        // configs (jwplayer/Video.js/Flowplayer) and hydration JSON (__NEXT_DATA__ and
        // friends) — frequently carries the real media URLs even when no <video> element
        // exposes them. Reported URLs flow through the same verified native probe as
        // every other hooked URL (MIME check / manifest expansion), never straight into
        // the download list.
        window.__salviaInlineSeen = window.__salviaInlineSeen || {};
        var inlineSeen = window.__salviaInlineSeen;
        var lastInlineScan = 0;
        function scanInlineSources(force) {
            try {
                var now = Date.now();
                if (!force && now - lastInlineScan < 15000) return;
                lastInlineScan = now;
                if (!mediaBridge()) return;
                var html = '';
                try { html = document.documentElement.outerHTML || ''; } catch (e) { return; }
                if (!html || html.length < 24) return;
                if (html.length > 2500000) html = html.slice(0, 2500000);
                var re = /https?:\/\/[^\s"'<>]+?\.(?:m3u8|mpd|mp4|m4v|webm)(?:\?[^\s"'<>]+)?/gi;
                var matches = html.match(re);
                if (!matches || matches.length === 0) return;
                var reported = 0;
                var adRx = /(doubleclick|googlesyndication|imasdk|vast|vmap|preroll|midroll|bumper|adserver|ad-break|sponsored)/i;
                for (var i = 0; i < matches.length && reported < 8; i++) {
                    var clean = matches[i].replace(/\\u002[fF]/g, '/').replace(/\\u0026/g, '&').replace(/\\\//g, '/');
                    if (inlineSeen[clean] || adRx.test(clean)) continue;
                    if (!/^https?:\/\//i.test(clean)) continue;
                    inlineSeen[clean] = 1;
                    try { mediaBridge().onHookedUrl(clean, document.title || ''); reported++; } catch (e) {}
                }
            } catch (e) {}
        }

        window.__salviaScanMediaNow = scanMedia;
        scanMedia();

        if (window.__navaMediaSnifferInstalled) return;
        window.__navaMediaSnifferInstalled = true;

        document.addEventListener('play', scanMedia, true);
        document.addEventListener('playing', scanMedia, true);
        document.addEventListener('loadedmetadata', scanMedia, true);
        document.addEventListener('timeupdate', function() { schedulePlayingReport(); }, true);
        document.addEventListener('play', function() { scanInlineSources(true); }, true);

        // Cheap periodic re-report of the playback state only (no full DOM scan): the
        // playing evidence must reach the ranker within a second of the user starting
        // the video, like the reference engine's instant floating-button behaviour.
        var playingReportTimer = null;
        function schedulePlayingReport() {
            clearTimeout(playingReportTimer);
            playingReportTimer = setTimeout(function() {
                try { if (!document.hidden) scanMedia(); } catch (e) {}
            }, 900);
        }

        if (window.MutationObserver && document.documentElement) {
            var timer = null;
            var mo = new MutationObserver(function(mutations) {
                for (var i = 0; i < mutations.length; i++) {
                    if (mutations[i].addedNodes && mutations[i].addedNodes.length > 0) {
                        clearTimeout(timer);
                        timer = setTimeout(scanMedia, 500);
                        break;
                    }
                }
            });
            mo.observe(document.documentElement, { childList: true, subtree: true });
        }
        // Adaptive polling instead of a fixed forever-interval: rescans back off from 4.5s
        // to 30s while nothing changes, reset on playback, and stop while the page is hidden
        // or in the back/forward cache.
        var idleDelay = 4500;
        function scheduleScan() {
            clearTimeout(window.__salviaScanTimer);
            window.__salviaScanTimer = setTimeout(function() {
                scanMedia();
                idleDelay = Math.min(Math.round(idleDelay * 1.5), 30000);
                scheduleScan();
            }, idleDelay);
        }
        document.addEventListener('play', function() { idleDelay = 4500; scheduleScan(); }, true);
        window.addEventListener('pagehide', function() { clearTimeout(window.__salviaScanTimer); });
        window.addEventListener('pageshow', function() { idleDelay = 4500; scheduleScan(); });
        scheduleScan();
    })();
    """.trimIndent()
