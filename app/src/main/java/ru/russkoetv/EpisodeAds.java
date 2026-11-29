package ru.russkoetv;

final class EpisodeAds {
    static boolean isAd(String host, String path) {
        if (host == null || path == null) return false;
        if (host.equals("videomore.ru") || host.endsWith(".videomore.ru")) {
            if (path.startsWith("/video/adv_")) return true;
        }
        if (host.equals("an.yandex.ru") || host.equals("yandex.ru")) {
            return path.startsWith("/instream/") || path.startsWith("/meta/")
                    || path.startsWith("/ads/video/") || path.startsWith("/video/");
        }
        if (host.equals("ads.adfox.ru") || host.equals("ads.adfox.yandex.ru")) {
            return path.endsWith("/getCode") || path.endsWith("/getCodeTest");
        }
        if (host.equals("ad.mail.ru")) return path.startsWith("/video");
        if (host.equals("ad.adriver.ru")) return path.equals("/cgi-bin/erle.cgi");
        return (host.equals("pubads.g.doubleclick.net") || host.equals("securepubads.g.doubleclick.net"))
                && path.equals("/gampad/ads");
    }
}
