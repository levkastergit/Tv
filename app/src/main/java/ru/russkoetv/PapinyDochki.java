package ru.russkoetv;

/** Оригинальный сериал СТС (2007–2013). В адресах серий у СТС сквозная нумерация. */
final class PapinyDochki {
    private static final String VIDEO = "https://ctc.ru/projects/serials/papiny-dochki/video/";
    private static final int[] SEASON_LENGTHS = {
            20, 20, 20, 20, 20, 20, 25, 20, 20, 20,
            25, 20, 20, 20, 20, 20, 20, 20, 20, 20
    };

    static int seasonCount() {
        return SEASON_LENGTHS.length;
    }

    static int episodeCount(int season) {
        return SEASON_LENGTHS[season - 1];
    }

    static String episodeUrl(int season, int episode) {
        int number = episode;
        for (int previous = 1; previous < season; previous++) {
            number += episodeCount(previous);
        }
        return VIDEO + season + "-sezon/" + number + "-serija/";
    }
}
