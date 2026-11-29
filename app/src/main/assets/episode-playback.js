(function () {
    // Веб-плееры HLS читают мастер-плейлист через fetch или XMLHttpRequest.
    // Оставляем варианты наилучшего поддерживаемого разрешения вместе с аудио и субтитрами.
    function topResolution(text) {
        if (typeof text !== 'string' || text.indexOf('#EXTM3U') !== 0 ||
                text.indexOf('#EXT-X-STREAM-INF:') < 0) return text;
        var lines = text.split(/\r?\n/), variants = [], highest = 0;
        for (var i = 0; i < lines.length; i++) {
            if (lines[i].indexOf('#EXT-X-STREAM-INF:') !== 0) continue;
            var resolution = /[:,]RESOLUTION=\d+x(\d+)/i.exec(lines[i]);
            var codecs = /[:,]CODECS="([^"]+)"/i.exec(lines[i]);
            // Без сведений о звуке не отбрасываем другие варианты: у старших разрешений
            // может быть только картинка, а рабочая стереодорожка — у младшего.
            if (!/[:,]AUDIO="/i.test(lines[i]) &&
                    !(codecs && /mp4a|ac-3|ec-3|opus|flac|aac/i.test(codecs[1]))) return text;
            if (!resolution || !lines[i + 1] || lines[i + 1][0] === '#') return text;
            var supported = !codecs || !window.MediaSource ||
                    MediaSource.isTypeSupported('video/mp4; codecs="' + codecs[1] + '"');
            var pixels = Number(resolution[1]);
            variants.push({line:i, height:pixels, supported:supported});
            if (supported) highest = Math.max(highest, pixels);
        }
        if (!highest || variants.length < 2) return text;
        variants.forEach(function (v) {
            if (!v.supported || v.height < highest) {
                lines[v.line] = null; lines[v.line + 1] = null;
            }
        });
        return lines.filter(function (line) { return line !== null; }).join('\n');
    }
    function playerResponse(value) {
        if (typeof value === 'string') {
            if (value.indexOf('#EXTM3U') === 0) return topResolution(value);
            if (!/^\s*(?:<\?xml[^?]*\?>\s*)?<(?:VAST|(?:[\w.-]+:)?VMAP)(?:\s|>)/i.test(value)) return value;
            var xml = new DOMParser().parseFromString(value, 'application/xml');
            var filtered = playerResponse(xml);
            return filtered === xml ? value : new XMLSerializer().serializeToString(filtered);
        }
        // VAST и VMAP без рекламных вставок — обычный ответ при отсутствии рекламы.
        if (value && value.documentElement && /^(VAST|VMAP)$/i.test(value.documentElement.localName)
                && value.documentElement.firstElementChild) {
            var empty = value.cloneNode(false);
            empty.appendChild(empty.importNode(value.documentElement, false));
            return empty;
        }
        return value;
    }
    if (window.Response) {
        var readText = Response.prototype.text;
        Response.prototype.text = function () { return readText.call(this).then(playerResponse); };
    }
    ['response', 'responseText', 'responseXML'].forEach(function (key) {
        var proto = XMLHttpRequest.prototype, original = Object.getOwnPropertyDescriptor(proto, key);
        if (!original || !original.configurable || !original.get) return;
        Object.defineProperty(proto, key, {
            configurable:true, enumerable:original.enumerable,
            get:function () { return playerResponse(original.get.call(this)); }
        });
    });
    // Выбираем дорожку после загрузки списка качеств, до или во время старта серии.
    function height(label) {
        var match = String(label || '').match(/(?:^|[^0-9])(2160|1440|1080|720|576|540|480|360|240|144)(?:p|р|i|$|[^0-9])/i);
        if (match) return Number(match[1]);
        return /\b4k\b|ultra hd/i.test(label) ? 2160 : 0;
    }
    function bestIndex(levels) {
        var best = -1, bestHeight = 0, bitrate = 0;
        levels.forEach(function (level, i) {
            var h = Number(level.height) || height(level.label);
            var rate = Number(level.bitrate) || 0;
            if (h > bestHeight || (h && h === bestHeight && rate > bitrate)) {
                best = i; bestHeight = h; bitrate = rate;
            }
        });
        return best;
    }
    function apply(video) {
        if (window.hls && window.hls.media === video && Array.isArray(window.hls.levels)) {
            var levels = window.hls.levels;
            var hlsIndex = bestIndex(levels.map(function (level) {
                return level.audioCodec || (level.attrs && level.attrs.AUDIO) ? level : {};
            }));
            if (hlsIndex >= 0) {
                if (window.hls.manualLevel !== hlsIndex) window.hls.currentLevel = hlsIndex;
                return true;
            }
        }
        var root = video.closest('.jwplayer');
        if (root && root.id && typeof window.jwplayer === 'function') {
            var jw = window.jwplayer(root.id);
            var index = bestIndex(jw.getQualityLevels());
            if (index >= 0) {
                if (jw.getCurrentQuality() !== index) jw.setCurrentQuality(index);
                return true;
            }
        }
        var scope = video.closest('.plyr,.video-js,[class*="player" i],[id="player"]');
        if (!scope) return false;
        var choices = scope.querySelectorAll('[data-plyr="quality"][value], [data-quality], ' +
                '[role="menuitemradio"], [class*="quality" i] button, [class*="quality" i] option');
        var best, max = 0;
        for (var i = 0; i < choices.length; i++) {
            var node = choices[i];
            var h = height(node.getAttribute('data-quality') || node.value || node.textContent);
            if (h > max && !node.disabled && node.getAttribute('aria-disabled') !== 'true') {
                max = h; best = node;
            }
        }
        if (!best) return false;
        if (best.tagName === 'OPTION') {
            best.selected = true;
            best.parentElement.dispatchEvent(new Event('change', {bubbles:true}));
        } else if (best.getAttribute('aria-checked') !== 'true') { best.click(); }
        return true;
    }
    var timer;
    function choose() {
        clearTimeout(timer);
        var video = document.querySelector('video');
        if (!video) return;
        try {
            if (apply(video)) return;
        } catch (_) { /* Плеер ещё инициализируется. */ }
        // Некоторые плееры добавляют меню только после получения манифеста.
        if (remaining-- > 0) timer = setTimeout(choose, 500);
    }
    var remaining = 20;
    function start() { remaining = 20; choose(); }
    document.addEventListener('loadedmetadata', start, true);
    document.addEventListener('playing', function () {
        if (remaining === 20) choose();
    }, true);
    if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', start);
    else start();
})();
