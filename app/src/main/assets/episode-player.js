(function () {
    if (window.toggleEpisodeLayout) return;
    var enabled = true;
    var queued = false;
    var active = null;
    var style = document.createElement('style');
    style.textContent =
        '[data-tv-ancestor]{transform:none!important;filter:none!important;perspective:none!important;' +
        'contain:none!important;clip-path:none!important;overflow:visible!important;z-index:auto!important}' +
        '[data-tv-player]{position:fixed!important;top:0!important;left:0!important;' +
        'width:100vw!important;height:100vh!important;max-width:none!important;max-height:none!important;' +
        'margin:0!important;padding:0!important;border:0!important;background:black!important;' +
        'box-sizing:border-box!important;z-index:2147483647!important}' +
        '[data-tv-player] iframe,[data-tv-player] video{width:100%!important;height:100%!important}';
    document.head.appendChild(style);

    function clear() {
        document.querySelectorAll('[data-tv-ancestor],[data-tv-player]').forEach(function (el) {
            el.removeAttribute('data-tv-ancestor');
            el.removeAttribute('data-tv-player');
        });
        active = null;
    }

    function findPlayer() {
        var best = null;
        var largest = 0;
        var nodes = document.querySelectorAll('iframe,video');
        for (var i = 0; i < nodes.length; i++) {
            var node = nodes[i];
            var rect = node.getBoundingClientRect();
            if (rect.width < 200 || rect.height < 100) continue;
            var wrapper = node.closest('[data-testid*="player" i],[class*="videoplayer" i],' +
                '[class*="video-player" i],.video-js,.plyr,[id="player"],[class~="player"]');
            if (node.tagName === 'IFRAME' && !wrapper &&
                    !/player|videomore|videoplatform|odysseus\.ctc\.ru|\/embed\/|видеоплеер/i.test(node.src + ' ' + node.title)) continue;
            if (node.tagName === 'VIDEO' && !wrapper && node.muted && node.loop) continue;
            if (rect.width * rect.height > largest) {
                best = wrapper || (node.tagName === 'VIDEO' && !node.controls ? node.parentElement : node);
                largest = rect.width * rect.height;
            }
        }
        return best;
    }

    function update() {
        queued = false;
        if (!enabled || (active && document.contains(active) && active.offsetHeight &&
                (active.matches('iframe,video') || active.querySelector('iframe,video')))) return;
        if (active) clear();
        var player = findPlayer();
        if (!player || player === document.body || player === document.documentElement) return;
        active = player;
        player.setAttribute('data-tv-player', '');
        for (var p = player.parentElement; p; p = p.parentElement) p.setAttribute('data-tv-ancestor', '');
    }
    function schedule() {
        if (enabled && !queued) {
            queued = true;
            requestAnimationFrame(update);
        }
    }
    new MutationObserver(schedule).observe(document.body, {
        childList: true, subtree: true, attributes: true, attributeFilter: ['src', 'class', 'style', 'hidden']
    });
    window.addEventListener('resize', schedule);
    document.addEventListener('load', schedule, true);
    window.toggleEpisodeLayout = function () {
        enabled = !enabled;
        if (enabled) update(); else clear();
    };
    update();
})();
