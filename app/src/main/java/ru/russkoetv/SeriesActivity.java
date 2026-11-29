package ru.russkoetv;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.ImageView;
import android.widget.GridView;
import android.widget.TextView;
import java.util.Random;

public class SeriesActivity extends Activity {
    private GridView grid;
    private TextView section;
    // Ноль — выбираем сезон. Иначе выбираем серию в этом сезоне.
    private int season;
    private int position;
    private final Random random = new Random();

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_series);
        section = findViewById(R.id.section);
        grid = findViewById(R.id.choices);
        findViewById(R.id.source).setOnClickListener(v -> EpisodeSource.choose(this, this::showSource, null));
        if (state != null) {
            season = state.getInt("season");
            position = state.getInt("position");
        }
        grid.setOnItemClickListener((parent, view, index, id) -> {
            if (season == 0) {
                season = index + 1;
                showChoices(0);
            } else {
                openEpisode(index);
            }
        });
        findViewById(R.id.random_episode).setOnClickListener(v -> {
            season = 1 + random.nextInt(PapinyDochki.seasonCount());
            int index = random.nextInt(PapinyDochki.episodeCount(season));
            showChoices(index);
            openEpisode(index);
        });
        showChoices(position);
    }

    @Override
    protected void onResume() {
        super.onResume();
        showSource();
    }

    private void showSource() {
        ((TextView) findViewById(R.id.source)).setText(getString(R.string.source_label, EpisodeSource.preferred(this).label));
    }

    private void openEpisode(int index) {
        position = index;
        startActivity(new Intent(this, EpisodeActivity.class)
                .putExtra("season", season).putExtra("episode", index + 1));
    }

    private void showChoices(int selected) {
        position = selected;
        boolean seasons = season == 0;
        section.setText(seasons ? getString(R.string.series_seasons)
                : getString(R.string.series_episodes, season));
        int count = seasons ? PapinyDochki.seasonCount() : PapinyDochki.episodeCount(season);
        String[] labels = new String[count];
        int[] artwork = new int[count];
        for (int i = 0; i < count; i++) {
            labels[i] = getString(seasons ? R.string.season_number : R.string.episode_number, i + 1);
            String name = seasons ? "daughters_s" + (i + 1) : "daughters_s" + season + "_e" + (i + 1);
            artwork[i] = getResources().getIdentifier(name, "drawable", getPackageName());
        }
        grid.setAdapter(new ArrayAdapter<String>(this, R.layout.series_choice, R.id.choice_name, labels) {
            @Override
            public View getView(int index, View recycled, ViewGroup parent) {
                View card = super.getView(index, recycled, parent);
                ImageView image = card.findViewById(R.id.artwork);
                image.setImageResource(artwork[index]);
                return card;
            }
        });
        grid.requestFocus();
        grid.setSelection(selected);
    }

    @Override
    public void onBackPressed() {
        if (season == 0) {
            super.onBackPressed();
        } else {
            int selected = season - 1;
            season = 0;
            showChoices(selected);
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt("season", season);
        int selected = grid.getSelectedItemPosition();
        out.putInt("position", selected >= 0 ? selected : position);
    }
}
