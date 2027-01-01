package com.salisalvia.salviabrowxer.engine

/**
 * InShot/XDownloader-parity DOM sniffer (v3).
 *
 * Key upgrades over v2:
 *  1. Real-time scroll / pause / ended / touchend / scrollend listeners keep viewport geometry
 *     continuously accurate so scrolling from video A to video B immediately drops video A from
 *     the floating downloader sheet.
 *  2. Post-scoped title extraction (`extractPostTitle`) reads the active tweet/post/article
 *     headline before falling back to `document.title`, so saved videos keep their real title.
 *  3. Strict audio allowlist: standalone audio/music detection runs ONLY on SoundCloud,
 *     Spotify, and Suno. Audio elements elsewhere are ignored completely.
 *  4. Multi-media carousel detection (X, Instagram, Reddit, generic article galleries) emits
 *     `carouselGroupId`, `isActiveSlide`, `isImage`, and `slideIndex` so the download sheet
 *     shows only the single active slide plus a "Download All" button for that post.
 *  5. Emits a single empty `[]` snapshot when media leaves the viewport after having been
 *     reported, clearing stale feed candidates without spamming the bridge.
 */
internal object DomSnifferScriptV2 {
    internal fun script(): String = DOM_SNIFFER_SCRIPT
}

private val DOM_SNIFFER_SCRIPT =
    """
    (function() {
        // Scans <video> and <audio> elements (audio restricted to SoundCloud/Spotify/Suno).
        function isAudioAllowedHost() {
            try {
                var h = (window.location.hostname || '').toLowerCase();
                return h === 'soundcloud.com' || h.endsWith('.soundcloud.com') ||
                    h === 'spotify.com' || h.endsWith('.spotify.com') ||
                    h === 'suno.com' || h.endsWith('.suno.com') ||
                    h === 'suno.ai' || h.endsWith('.suno.ai');
            } catch (e) { return false; }
        }

        function cleanText(raw, maxLen) {
            if (!raw) return '';
            return String(raw).replace(/\s+/g, ' ').trim().slice(0, maxLen || 96);
        }

        function extractPostTitle(el, pageTitle) {
            try {
                var metaOg = document.querySelector('meta[property="og:title"]');
                var ogTitle = metaOg && metaOg.content ? cleanText(metaOg.content, 96) : '';
                if (el && el.closest) {
                    var container = el.closest('article, [data-testid="tweet"], [role="article"], shreddit-post, [data-test-id="post-content"], figure');
                    if (container) {
                        var titleNode = container.querySelector('[data-testid="tweetText"], [slot="title"], h1, h2, h3, figcaption');
                        if (titleNode && titleNode.textContent) {
                            var t = cleanText(titleNode.textContent, 96);
                            if (t.length >= 4) return t;
                        }
                        var imgAlt = container.querySelector('img[alt]');
                        if (imgAlt) {
                            var alt = cleanText(imgAlt.getAttribute('alt') || '', 96);
                            if (alt.length >= 8 && !/^image$/i.test(alt)) return alt;
                        }
                    }
                }
                var h1 = document.querySelector('h1');
                if (h1 && h1.textContent) {
                    var h1Text = cleanText(h1.textContent, 96);
                    if (h1Text.length >= 4 && h1Text.length <= 96) return h1Text;
                }
                if (ogTitle.length >= 4) return ogTitle;
            } catch (e) {}
            return cleanText(pageTitle, 96);
        }

        function viewportMetrics(rect, vw, vh) {
            var overlapW = Math.max(0, Math.min(rect.right, vw) - Math.max(rect.left, 0));
            var overlapH = Math.max(0, Math.min(rect.bottom, vh) - Math.max(rect.top, 0));
            var intersectionRatio = (rect.width > 0 && rect.height > 0)
                ? Math.max(0, Math.min(1, (overlapW * overlapH) / (rect.width * rect.height)))
                : 0;
            var centerX = rect.left + rect.width / 2;
            var centerY = rect.top + rect.height / 2;
            var viewportCenterOffsetPx = (vw > 0 && vh > 0)
                ? Math.round(Math.sqrt(Math.pow(centerX - vw / 2, 2) + Math.pow(centerY - vh / 2, 2)))
                : 0;
            return {
                intersectionRatio: intersectionRatio,
                viewportCenterOffsetPx: viewportCenterOffsetPx
            };
        }

        function scanMedia() {
            try {
                if (document.hidden) return;
                const list = [];
                const adRegex = /(ad[-_]?break|preroll|midroll|vast|vmap|doubleclick|imasdk|sponsored|ad-showing)/i;
                const pageTitle = document.title || '';
                const allowAudio = isAudioAllowedHost();
                const vw = window.innerWidth || (document.documentElement && document.documentElement.clientWidth) || 0;
                const vh = window.innerHeight || (document.documentElement && document.documentElement.clientHeight) || 0;
                const seenSrc = {};

                document.querySelectorAll('video, audio').forEach((el, elementIndex) => {
                    const isAudio = el.tagName.toLowerCase() === 'audio';
                    if (isAudio && !allowAudio) return;

                    const rect = el.getBoundingClientRect();
                    const area = Math.round(rect.width * rect.height);
                    const visible = rect.width >= 120 && rect.height >= 90 && el.offsetParent !== null;
                    const classText = (el.className || '') + ' ' + (el.id || '') + ' ' + ((el.parentElement && el.parentElement.className) || '');
                    const isAdEl = adRegex.test(classText);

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

                    const vp = viewportMetrics(rect, vw, vh);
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
                    seenSrc[sourceReference] = 1;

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
                        title: extractPostTitle(el, pageTitle),
                        isPlaying: isPlaying,
                        playedSeconds: playedSeconds,
                        isMuted: isMuted,
                        intersectionRatio: vp.intersectionRatio,
                        viewportCenterOffsetPx: vp.viewportCenterOffsetPx,
                        carouselGroupId: '',
                        isActiveSlide: vp.intersectionRatio >= 0.25 || isPlaying,
                        isImage: false,
                        slideIndex: 0
                    });
                });

                // Multi-media post / carousel detection (Instagram, X, Reddit, generic galleries).
                // Picks the most visible post container and emits sibling slides with shared groupId.
                try {
                    var host = (window.location.hostname || '').toLowerCase();
                    var isSocial = /(x\.com|twitter\.com|instagram\.com|reddit\.com|threads\.net)$/i.test(host);
                    if (isSocial) {
                        var containers = document.querySelectorAll('article, [data-testid="tweet"], shreddit-post');
                        var bestContainer = null;
                        var bestOverlap = 0;
                        var bestContainerIndex = -1;
                        for (var ci = 0; ci < containers.length; ci++) {
                            var cRect = containers[ci].getBoundingClientRect();
                            var cVp = viewportMetrics(cRect, vw, vh);
                            if (cVp.intersectionRatio > bestOverlap && cVp.intersectionRatio >= 0.25) {
                                bestOverlap = cVp.intersectionRatio;
                                bestContainer = containers[ci];
                                bestContainerIndex = ci;
                            }
                        }
                        if (bestContainer) {
                            var postTitle = extractPostTitle(bestContainer, pageTitle);
                            var groupKey = 'post_' + bestContainerIndex + '_' + (postTitle || '').slice(0, 24);
                            var slides = [];
                            var slideSeen = {};
                            var mediaNodes = bestContainer.querySelectorAll('video, img');
                            for (var mi = 0; mi < mediaNodes.length && slides.length < 12; mi++) {
                                var node = mediaNodes[mi];
                                var tag = node.tagName.toLowerCase();
                                var nRect = node.getBoundingClientRect();
                                if (tag === 'img') {
                                    var natW = node.naturalWidth || Math.round(nRect.width);
                                    var natH = node.naturalHeight || Math.round(nRect.height);
                                    var imgSrc = node.currentSrc || node.src || '';
                                    if (!/^https?:\/\//i.test(imgSrc)) continue;
                                    if (natW < 240 || natH < 240) continue;
                                    if (/(profile_images|emoji|avatar|twemoji|abs-0\.twimg|static\.cdninstagram)/i.test(imgSrc)) continue;
                                    if (slideSeen[imgSrc]) continue;
                                    slideSeen[imgSrc] = 1;
                                    var imgVp = viewportMetrics(nRect, vw, vh);
                                    slides.push({
                                        src: imgSrc,
                                        sources: [{ url: imgSrc, height: natH, label: 'Original' }],
                                        source: 'HTML5_ELEMENT',
                                        isLive: false,
                                        duration: 0,
                                        width: natW,
                                        height: natH,
                                        area: Math.round(nRect.width * nRect.height),
                                        visible: nRect.width >= 120 && nRect.height >= 120,
                                        isAudio: false,
                                        isAdElement: false,
                                        poster: imgSrc,
                                        title: postTitle,
                                        isPlaying: false,
                                        playedSeconds: 0,
                                        isMuted: false,
                                        intersectionRatio: imgVp.intersectionRatio,
                                        viewportCenterOffsetPx: imgVp.viewportCenterOffsetPx,
                                        carouselGroupId: groupKey,
                                        isActiveSlide: false,
                                        isImage: true,
                                        slideIndex: slides.length
                                    });
                                } else if (tag === 'video') {
                                    var vSrc = node.currentSrc || node.src || '';
                                    if (!vSrc || slideSeen[vSrc]) continue;
                                    slideSeen[vSrc] = 1;
                                    var vVp = viewportMetrics(nRect, vw, vh);
                                    var existingIdx = -1;
                                    for (var li = 0; li < list.length; li++) {
                                        if (list[li].src === vSrc) { existingIdx = li; break; }
                                    }
                                    if (existingIdx >= 0) {
                                        list[existingIdx].carouselGroupId = groupKey;
                                        list[existingIdx].slideIndex = slides.length;
                                        slides.push(list[existingIdx]);
                                    }
                                }
                            }
                            if (slides.length > 1) {
                                var activeIdx = 0;
                                var bestSlideScore = -1;
                                for (var si = 0; si < slides.length; si++) {
                                    var slideScore = (slides[si].isPlaying ? 2 : 0) + slides[si].intersectionRatio - (slides[si].viewportCenterOffsetPx / 10000);
                                    if (slideScore > bestSlideScore) {
                                        bestSlideScore = slideScore;
                                        activeIdx = si;
                                    }
                                }
                                for (var si2 = 0; si2 < slides.length; si2++) {
                                    slides[si2].isActiveSlide = (si2 === activeIdx);
                                    if (slides[si2].isImage && !seenSrc[slides[si2].src]) {
                                        seenSrc[slides[si2].src] = 1;
                                        list.push(slides[si2]);
                                    }
                                }
                            } else if (slides.length === 1) {
                                slides[0].carouselGroupId = '';
                                slides[0].isActiveSlide = true;
                            }
                        }
                    }
                } catch (e) {}

                // Direct media links: <a href=".../clip.mp4"> (audio links only on allowed audio platforms).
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
                        var isAudioLink = audioExts.indexOf(hrefExt) !== -1;
                        if (isAudioLink && !allowAudio) return;
                        if (directSeen[href] || seenSrc[href]) return;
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
                            isAudio: isAudioLink,
                            isAdElement: false,
                            poster: '',
                            title: (a.getAttribute('download') || a.textContent || pageTitle).trim().slice(0, 80) || pageTitle,
                            isPlaying: false,
                            playedSeconds: 0,
                            isMuted: false,
                            intersectionRatio: 0.5,
                            viewportCenterOffsetPx: 0,
                            carouselGroupId: '',
                            isActiveSlide: true,
                            isImage: false,
                            slideIndex: 0
                        });
                    } catch (e) {}
                });

                // JSON-LD VideoObject / AudioObject extraction
                document.querySelectorAll('script[type="application/ld+json"]').forEach(sc => {
                    try {
                        const data = JSON.parse(sc.textContent || '{}');
                        const items = Array.isArray(data) ? data : [data];
                        items.forEach(item => {
                            const isAudioObject = item && item['@type'] === 'AudioObject';
                            const isVideoObject = item && item['@type'] === 'VideoObject';
                            if (isAudioObject && !allowAudio) return;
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
                                    title: cleanText(item.name || pageTitle, 96),
                                    isPlaying: false,
                                    playedSeconds: 0,
                                    isMuted: false,
                                    intersectionRatio: 0,
                                    viewportCenterOffsetPx: 0,
                                    carouselGroupId: '',
                                    isActiveSlide: true,
                                    isImage: false,
                                    slideIndex: 0
                                });
                            }
                        });
                    } catch(e) {}
                });

                // OpenGraph / Twitter video fallback
                const ogVideo = document.querySelector('meta[property="og:video"], meta[property="og:video:url"], meta[property="og:video:secure_url"], meta[name="twitter:player:stream"]');
                const ogImage = document.querySelector('meta[property="og:image"]');
                const ogTitleNode = document.querySelector('meta[property="og:title"]');
                const resolvedOgTitle = (ogTitleNode && ogTitleNode.content) ? cleanText(ogTitleNode.content, 96) : cleanText(pageTitle, 96);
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
                        title: resolvedOgTitle,
                        isPlaying: false,
                        playedSeconds: 0,
                        isMuted: false,
                        intersectionRatio: 0,
                        viewportCenterOffsetPx: 0,
                        carouselGroupId: '',
                        isActiveSlide: true,
                        isImage: false,
                        slideIndex: 0
                    });
                }

                if (allowAudio) {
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
                            title: resolvedOgTitle,
                            isPlaying: false,
                            playedSeconds: 0,
                            isMuted: false,
                            intersectionRatio: 0,
                            viewportCenterOffsetPx: 0,
                            carouselGroupId: '',
                            isActiveSlide: true,
                            isImage: false,
                            slideIndex: 0
                        });
                    }
                }

                if (mediaBridge()) {
                    if (list.length > 0) {
                        window.__salviaHadMedia = true;
                        mediaBridge().onMediaFound(JSON.stringify(list));
                    } else if (window.__salviaHadMedia) {
                        window.__salviaHadMedia = false;
                        mediaBridge().onMediaFound('[]');
                    }
                }
                scanInlineSources(false);
            } catch (err) {}
        }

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
                    try { mediaBridge().onHookedUrl(clean, extractPostTitle(null, document.title || '')); reported++; } catch (e) {}
                }
            } catch (e) {}
        }

        window.__salviaScanMediaNow = scanMedia;
        scanMedia();

        if (window.__navaMediaSnifferInstalled) return;
        window.__navaMediaSnifferInstalled = true;

        document.addEventListener('play', scanMedia, true);
        document.addEventListener('playing', scanMedia, true);
        document.addEventListener('pause', scheduleViewportReport, true);
        document.addEventListener('ended', scheduleViewportReport, true);
        document.addEventListener('loadedmetadata', scanMedia, true);
        document.addEventListener('timeupdate', function() { schedulePlayingReport(); }, true);
        document.addEventListener('play', function() { scanInlineSources(true); }, true);
        // Track scrolling and horizontal carousel swipes so the download sheet stays synced to what is on screen.
        window.addEventListener('scroll', scheduleViewportReport, { passive: true, capture: true });
        document.addEventListener('scrollend', scheduleViewportReport, { passive: true, capture: true });
        document.addEventListener('touchend', scheduleViewportReport, { passive: true, capture: true });

        var viewportReportTimer = null;
        function scheduleViewportReport() {
            clearTimeout(viewportReportTimer);
            viewportReportTimer = setTimeout(function() {
                try { if (!document.hidden) scanMedia(); } catch (e) {}
            }, 180);
        }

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
        window.addEventListener('pagehide', function() {
            clearTimeout(window.__salviaScanTimer);
            clearTimeout(viewportReportTimer);
            clearTimeout(playingReportTimer);
        });
        window.addEventListener('pageshow', function() { idleDelay = 4500; scheduleScan(); });
        scheduleScan();
    })();
    """.trimIndent()
