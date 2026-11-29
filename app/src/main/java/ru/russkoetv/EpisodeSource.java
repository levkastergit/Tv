package ru.russkoetv;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;

enum EpisodeSource {
    CTC("СТС"), WINK("Wink"), IVI("Иви");

    final String label;

    EpisodeSource(String label) {
        this.label = label;
    }

    private static final int[] WINK_YEARS = {
        2007, 2007, 2008, 2008, 2008, 2008, 2008, 2009, 2009, 2009,
        2009, 2010, 2010, 2010, 2011, 2011, 2011, 2011, 2012, 2012
    };
    // Идентификаторы из каталога Иви в порядке серий внутри сезона.
    private static final int[][] IVI_IDS = {
        {57081, 56968, 56996, 57116, 56970, 56973, 56974, 57051, 57088, 56963, 56977, 56999, 57102, 57117, 57075, 57100, 56943, 57404, 57092, 57050},
        {57055, 57064, 56962, 57106, 56997, 57079, 57132, 57053, 57068, 57090, 57072, 56955, 56956, 56976, 56958, 56965, 57101, 57060, 56967, 57105},
        {56949, 56981, 56946, 57082, 56948, 56984, 56951, 57099, 56953, 57126, 57111, 57091, 57065, 57084, 57097, 56987, 57124, 57134, 56992, 56961},
        {56964, 56960, 57112, 57057, 57073, 57110, 56988, 57078, 57131, 57122, 57093, 57108, 57114, 57070, 57125, 57054, 57120, 56995, 57098, 56991},
        {57069, 57074, 56989, 57133, 57096, 57130, 57136, 57062, 56993, 57052, 57067, 57077, 57128, 57103, 57059, 57089, 57135, 57063, 57083, 57085},
        {56972, 56969, 57123, 56971, 57113, 57086, 57107, 57115, 57071, 56942, 56978, 57061, 56998, 57000, 57001, 56979, 56944, 56980, 56945, 57080},
        {57095, 56994, 57056, 57121, 57087, 57118, 57076, 57129, 57104, 57127, 56959, 56986, 56957, 56940, 56975, 56990, 56966, 57109, 57058, 57066, 56950, 56982, 56947, 56941, 56983},
        {56985, 56952, 56954, 57094, 57119, 57259, 57255, 57257, 57224, 57258, 57152, 57154, 57212, 57214, 57202, 57249, 57220, 57167, 57247, 57197},
        {57153, 57252, 57253, 57254, 57276, 57183, 57182, 57186, 57179, 57180, 57149, 57181, 57217, 57280, 57151, 57148, 57262, 57199, 57211, 57150},
        {57266, 57406, 57200, 57228, 57240, 57450, 57205, 57172, 57155, 57206, 57241, 57242, 57210, 57243, 57234, 57428, 57159, 57190, 57209, 57233},
        {57236, 57237, 57238, 57430, 57198, 57166, 57229, 57271, 57416, 57414, 57432, 57405, 57415, 57413, 57433, 57230, 57187, 57177, 57178, 57407, 57278, 57185, 57218, 57215, 57193},
        {57161, 57192, 57188, 57145, 57204, 57231, 57142, 57191, 57232, 57171, 57170, 57157, 57143, 57208, 57194, 57144, 74633, 57189, 57160, 57225},
        {57195, 57256, 57173, 57164, 57174, 57260, 57213, 57261, 57263, 57203, 57250, 57245, 57246, 57175, 57248, 57251, 57196, 57223, 57222, 57270},
        {57274, 57273, 57277, 57184, 57147, 57268, 57272, 57275, 57279, 57201, 57227, 57264, 57226, 57176, 57265, 57267, 57163, 57216, 57269, 57207},
        {57156, 57168, 57431, 57239, 57169, 57146, 57162, 57221, 57244, 74572, 145723, 145720, 145722, 145725, 145721, 145727, 145731, 145730, 145728, 145729},
        {145738, 145737, 145736, 145747, 145746, 145744, 145743, 145766, 145756, 145754, 145760, 145761, 145757, 145758, 145759, 145762, 145764, 145765, 145767, 145763},
        {51338, 51337, 51375, 51392, 51454, 51490, 51585, 51584, 51656, 51695, 51802, 51803, 51920, 51974, 51990, 52092, 52120, 52182, 52241, 52269},
        {55061, 55062, 55079, 55717, 55976, 55977, 56047, 56298, 56286, 56300, 56303, 56307, 56339, 56559, 57010, 56780, 57140, 57361, 57412, 57427},
        {97980, 97979, 97978, 97977, 97976, 97975, 97974, 97973, 97837, 97836, 97835, 97834, 97833, 97832, 97831, 97830, 97829, 97828, 97827, 97826},
        {142794, 142793, 142792, 142791, 142790, 142789, 142788, 142787, 142786, 142785, 142784, 142783, 142782, 142781, 142780, 142779, 142778, 142777, 142776, 142775}
    };

    String url(int season, int episode) {
        switch (this) {
            case WINK:
                return "https://wink.ru/episodes/papiny-dochki-sezon-" + season + "-seriya-" + episode
                        + "-year-" + WINK_YEARS[season - 1] + "/player";
            case IVI:
                return "https://www.ivi.ru/watch/papiny_dochki/" + IVI_IDS[season - 1][episode - 1];
            default:
                return PapinyDochki.episodeUrl(season, episode);
        }
    }

    static EpisodeSource preferred(Context context) {
        String saved = context.getSharedPreferences("series", Context.MODE_PRIVATE).getString("source", "");
        for (EpisodeSource source : values()) {
            if (source.name().equals(saved)) return source;
        }
        return CTC;
    }

    static void choose(Activity activity, Runnable changed, Runnable toggleLayout) {
        choose(activity, changed, toggleLayout, null);
    }

    static void choose(Activity activity, Runnable changed, Runnable toggleLayout, Runnable sound) {
        EpisodeSource current = preferred(activity);
        EpisodeSource[] sources = values();
        String[] labels = new String[sources.length];
        for (int i = 0; i < sources.length; i++) labels[i] = sources[i].label;
        AlertDialog.Builder dialog = new AlertDialog.Builder(activity)
                .setTitle(R.string.source_title)
                .setSingleChoiceItems(labels, current.ordinal(), (choice, index) -> {
                    choice.dismiss();
                    EpisodeSource selected = sources[index];
                    if (selected != current) {
                        activity.getSharedPreferences("series", Context.MODE_PRIVATE).edit()
                                .putString("source", selected.name()).apply();
                        changed.run();
                    }
                });
        if (toggleLayout != null) dialog.setNeutralButton(R.string.page_layout, (d, i) -> toggleLayout.run());
        if (sound != null) dialog.setPositiveButton(R.string.enable_sound, (d, i) -> sound.run());
        dialog.show();
    }
}
