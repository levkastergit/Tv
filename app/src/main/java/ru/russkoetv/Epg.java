package ru.russkoetv;

import android.util.Xml;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.zip.GZIPInputStream;

/** Телепрограмма из epg.json: для каждого канала — передачи { начало, конец, название }. */
final class Epg {
    static final Epg EMPTY = new Epg();

    private final Map<String, long[]> starts = new HashMap<>();
    private final Map<String, long[]> stops = new HashMap<>();
    private final Map<String, String[]> titles = new HashMap<>();

    private static final long BEHIND_MS = 3 * 60 * 60 * 1000;
    private static final long AHEAD_MS = 24 * 60 * 60 * 1000;

    private Epg() {
    }

    static Epg parse(String json) throws JSONException {
        Epg epg = new Epg();
        JSONObject channels = new JSONObject(json).getJSONObject("channels");
        Iterator<String> keys = channels.keys();
        while (keys.hasNext()) {
            String key = keys.next();
            JSONArray items = channels.getJSONArray(key);
            long[] start = new long[items.length()];
            long[] stop = new long[items.length()];
            String[] title = new String[items.length()];
            for (int i = 0; i < items.length(); i++) {
                JSONArray item = items.getJSONArray(i);
                start[i] = item.getLong(0);
                stop[i] = item.getLong(1);
                title[i] = item.getString(2);
            }
            epg.starts.put(key, start);
            epg.stops.put(key, stop);
            epg.titles.put(key, title);
        }
        return epg;
    }

    static Epg parseXml(InputStream in, Set<String> wanted, long now)
            throws IOException, XmlPullParserException {
        long startWindow = now - BEHIND_MS;
        long endWindow = now + AHEAD_MS;
        Map<String, List<Programme>> programmes = new HashMap<>();
        XmlPullParser parser = Xml.newPullParser();
        BufferedInputStream data = new BufferedInputStream(in);
        data.mark(2);
        boolean gzip = data.read() == 0x1f && data.read() == 0x8b;
        data.reset();
        parser.setInput(gzip ? new GZIPInputStream(data, 32768) : data, null);

        int event = parser.getEventType();
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG && "programme".equals(parser.getName())) {
                String channel = parser.getAttributeValue(null, "channel");
                String startValue = parser.getAttributeValue(null, "start");
                String stopValue = parser.getAttributeValue(null, "stop");
                if (wanted.contains(channel) && startValue != null && stopValue != null) {
                    try {
                        long start = parseTime(startValue);
                        long stop = parseTime(stopValue);
                        if (stop > start && stop > startWindow && start < endWindow) {
                            String title = readProgrammeTitle(parser);
                            if (title.isEmpty()) {
                                continue;
                            }
                            List<Programme> items = programmes.get(channel);
                            if (items == null) {
                                items = new ArrayList<>();
                                programmes.put(channel, items);
                            }
                            items.add(new Programme(start, stop, title));
                        }
                    } catch (ParseException ignored) {
                        // Пропускаем только передачу с непонятным временем, остальную программу читаем дальше
                    }
                }
            }
            event = parser.next();
        }

        Epg epg = new Epg();
        for (Map.Entry<String, List<Programme>> entry : programmes.entrySet()) {
            List<Programme> items = entry.getValue();
            Collections.sort(items, (left, right) -> Long.compare(left.start, right.start));
            long[] start = new long[items.size()];
            long[] stop = new long[items.size()];
            String[] title = new String[items.size()];
            for (int i = 0; i < items.size(); i++) {
                Programme item = items.get(i);
                start[i] = item.start;
                stop[i] = item.stop;
                title[i] = item.title;
            }
            epg.starts.put(entry.getKey(), start);
            epg.stops.put(entry.getKey(), stop);
            epg.titles.put(entry.getKey(), title);
        }
        return epg;
    }

    private static String readProgrammeTitle(XmlPullParser parser) throws IOException, XmlPullParserException {
        String title = null;
        while (true) {
            int event = parser.next();
            if (event == XmlPullParser.END_TAG && "programme".equals(parser.getName())) {
                return title == null ? "" : title;
            }
            if (title == null && event == XmlPullParser.START_TAG && "title".equals(parser.getName())) {
                title = parser.nextText().trim();
            }
        }
    }

    private static long parseTime(String value) throws ParseException {
        SimpleDateFormat format = new SimpleDateFormat("yyyyMMddHHmmss Z", Locale.US);
        format.setLenient(false);
        return format.parse(value.trim()).getTime();
    }

    boolean hasCurrent(Set<String> wanted, long now) {
        for (String id : wanted) {
            if (nowPlaying(id, now) != null) {
                return true;
            }
        }
        return false;
    }

    String toJson() throws JSONException {
        JSONObject result = new JSONObject();
        JSONObject channels = new JSONObject();
        for (Map.Entry<String, long[]> entry : starts.entrySet()) {
            long[] start = entry.getValue();
            long[] stop = stops.get(entry.getKey());
            String[] title = titles.get(entry.getKey());
            JSONArray items = new JSONArray();
            for (int i = 0; i < start.length; i++) {
                items.put(new JSONArray().put(start[i]).put(stop[i]).put(title[i]));
            }
            channels.put(entry.getKey(), items);
        }
        result.put("updated", System.currentTimeMillis());
        result.put("channels", channels);
        return result.toString();
    }

    /** «Сейчас: Новости · до 21:30» или null, если о канале ничего не известно. */
    String nowPlaying(String channel, long now) {
        if (channel == null || !starts.containsKey(channel)) {
            return null;
        }
        long[] start = starts.get(channel);
        long[] stop = stops.get(channel);
        for (int i = 0; i < start.length; i++) {
            if (start[i] <= now && now < stop[i]) {
                String until = new SimpleDateFormat("HH:mm", Locale.getDefault()).format(new Date(stop[i]));
                return titles.get(channel)[i] + " · до " + until;
            }
        }
        return null;
    }

    private static final class Programme {
        final long start;
        final long stop;
        final String title;

        Programme(long start, long stop, String title) {
            this.start = start;
            this.stop = stop;
            this.title = title;
        }
    }
}
