(function () {
    if (window.tvEpisodeSound) return;
    var timers = new WeakMap();
    function unmute(media) {
        if (media.loop) return;
        if (media.muted) media.muted = false;
        if (media.defaultMuted) media.defaultMuted = false;
        if (!media.volume) media.volume = 0.65;
        var tracks = media.audioTracks;
        if (tracks && tracks.length && !Array.prototype.some.call(tracks, function (t) { return t.enabled; })) {
            tracks[0].enabled = true;
        }
    }
    function startup(media) {
        if (!(media instanceof HTMLMediaElement) || media.loop || timers.has(media)) return;
        unmute(media);
        // Некоторые плееры восстанавливают mute из настроек уже после события playing.
        timers.set(media, [120, 600, 1600, 3200].map(function (ms) {
            return setTimeout(function () { if (media.isConnected) unmute(media); }, ms);
        }));
    }
    function leaveManualVolume() {
        document.querySelectorAll('audio,video').forEach(function (media) {
            (timers.get(media) || []).forEach(clearTimeout);
        });
    }
    document.addEventListener('playing', function (e) { startup(e.target); }, true);
    document.addEventListener('pointerdown', leaveManualVolume, true);
    document.addEventListener('keydown', leaveManualVolume, true);
    window.tvEpisodeSound = function () {
        document.querySelectorAll('audio,video').forEach(unmute);
        for (var i = 0; i < window.frames.length; i++) {
            window.frames[i].postMessage('tv-episode-enable-sound', '*');
        }
    };
    window.addEventListener('message', function (e) {
        if (window !== parent && e.source === parent && e.data === 'tv-episode-enable-sound') window.tvEpisodeSound();
    });

    var offer = /(?:3\s+дня\s+(?:бесплатно\s+)?без\s+рекламы|с\s+подпиской\s+любимые\s+сериалы\s+и\s+шоу\s+можно\s+смотреть\s+без\s+рекламы)/i;
    var notice = /иноагент|иностранн[а-яё]*\s+агент/i;
    var controls = 'audio,video,iframe,input,[role="slider"],[class*="controls" i]';
    function scan() {
        var walker = document.createTreeWalker(document.body, NodeFilter.SHOW_TEXT);
        var node;
        while ((node = walker.nextNode())) {
            var el = node.parentElement;
            if (!el || el.closest('script,style,[data-tv-notice]')) continue;
            if (!offer.test(node.data) && !notice.test(node.data) &&
                    !(el.closest('button,a') && offer.test(el.closest('button,a').textContent))) continue;
            var box = el;
            // Ищем общий блок текста и жёлтой кнопки, даже если у блока нет класса.
            while (box.parentElement && box.parentElement !== document.body) {
                var next = box.parentElement;
                if (next.querySelector(controls) || next.textContent.trim().length > 450 ||
                        (next.childElementCount > 1 && !offer.test(next.textContent) && !notice.test(next.textContent))) break;
                var links = next.querySelectorAll('button,a,[role="button"]');
                if (Array.prototype.some.call(links, function (link) {
                    return !/подписк|без\s+реклам|закрыть/i.test(link.textContent + ' ' + link.getAttribute('aria-label'));
                })) break;
                box = next;
            }
            if (box !== document.body && !box.querySelector(controls)) {
                box.setAttribute('data-tv-notice', '');
                box.style.setProperty('display', 'none', 'important');
            }
        }
    }
    function init() {
        var queued = false;
        new MutationObserver(function () {
            if (queued) return;
            queued = true;
            setTimeout(function () { queued = false; scan(); }, 120);
        }).observe(document.body, {subtree:true, childList:true, characterData:true});
        scan();
        document.querySelectorAll('audio,video').forEach(function (m) { if (!m.paused) startup(m); });
    }
    if (document.body) init(); else document.addEventListener('DOMContentLoaded', init);
})();
