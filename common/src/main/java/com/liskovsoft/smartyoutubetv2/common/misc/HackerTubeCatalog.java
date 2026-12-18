package com.liskovsoft.smartyoutubetv2.common.misc;

import android.content.Context;

import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.BrowseSection;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.service.VideoStateService;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Bundled HackerTube catalog (hackertube.org dataset, ODC-By 1.0).
 * Videos app shows only these videos; playback runs through the
 * RootTube/SmartTube InnerTube core in-app (ad blocking, SponsorBlock).
 */
public class HackerTubeCatalog {
    public static final int SECTION_CATEGORIES = 29;

    private static List<Entry> sEntries;

    private static class Entry {
        String vid, title, channel, area, category, type, level, why, tags;
        double score;
        int recommenders;
    }

    private static synchronized List<Entry> entries(Context context) {
        if (sEntries != null) {
            return sEntries;
        }
        List<Entry> list = new ArrayList<>();
        try (InputStream in = context.getAssets().open("hackertube_videos.json")) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
            }
            JSONArray arr = new JSONArray(out.toString("UTF-8"));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                Entry e = new Entry();
                e.vid = o.optString("v");
                e.title = o.optString("t");
                e.channel = o.optString("c");
                e.score = o.optDouble("s");
                e.recommenders = o.optInt("r");
                e.area = o.optString("a");
                e.category = o.optString("g");
                e.type = o.optString("y");
                e.level = o.optString("l");
                e.why = o.optString("w");
                e.tags = o.optString("tags");
                if (!e.vid.isEmpty() && !e.title.isEmpty()) {
                    list.add(e);
                }
            }
        } catch (Exception ignored) {
        }
        sEntries = list;
        return list;
    }

    private static Video toVideo(Entry e) {
        Video v = new Video();
        v.videoId = e.vid;
        v.title = e.title;
        v.author = e.channel;
        v.secondTitle = e.channel + "  ·  HN score " + (e.score == Math.floor(e.score)
                ? String.valueOf((int) e.score) : String.valueOf(e.score));
        String thumb = "https://i.ytimg.com/vi/" + e.vid + "/hqdefault.jpg";
        v.cardImageUrl = thumb;
        v.bgImageUrl = thumb;
        v.percentWatched = -1;
        return v;
    }

    private static VideoGroup group(BrowseSection section, String title, int position, List<Entry> entries, int limit) {
        VideoGroup g = VideoGroup.from(section);
        g.setTitle(title);
        g.setPosition(position);
        int count = 0;
        for (Entry e : entries) {
            if (count++ >= limit) {
                break;
            }
            g.add(toVideo(e));
        }
        return g;
    }

    /** Home: Continue watching, Best on HackerTube, then one row per area. */
    public static List<VideoGroup> homeRows(Context context, BrowseSection section) {
        List<VideoGroup> rows = new ArrayList<>();
        int pos = 0;

        List<Video> continueWatching = continueWatching(context);
        if (!continueWatching.isEmpty()) {
            VideoGroup g = VideoGroup.from(section);
            g.setTitle("Continue watching");
            g.setPosition(pos++);
            for (Video v : continueWatching) {
                g.add(v);
            }
            rows.add(g);
        }

        List<Entry> all = entries(context);
        rows.add(group(section, "Best videos", pos++, all, 60));

        Map<String, List<Entry>> byArea = new LinkedHashMap<>();
        for (Entry e : all) {
            List<Entry> areaList = byArea.get(e.area);
            if (areaList == null) {
                areaList = new ArrayList<>();
                byArea.put(e.area, areaList);
            }
            areaList.add(e);
        }
        for (Map.Entry<String, List<Entry>> area : byArea.entrySet()) {
            rows.add(group(section, area.getKey(), pos++, area.getValue(), 40));
        }
        return rows;
    }

    /** Categories: one row per area, deeper than home. */
    public static List<VideoGroup> categoryRows(Context context, BrowseSection section) {
        Map<String, List<Entry>> byArea = new LinkedHashMap<>();
        for (Entry e : entries(context)) {
            List<Entry> areaList = byArea.get(e.area);
            if (areaList == null) {
                areaList = new ArrayList<>();
                byArea.put(e.area, areaList);
            }
            areaList.add(e);
        }
        List<VideoGroup> rows = new ArrayList<>();
        int pos = 0;
        for (Map.Entry<String, List<Entry>> area : byArea.entrySet()) {
            rows.add(group(section, area.getKey(), pos++, area.getValue(), 100));
        }
        return rows;
    }

    public static List<Video> search(Context context, String query) {
        List<Video> results = new ArrayList<>();
        if (query == null) {
            return results;
        }
        String q = query.toLowerCase(Locale.US).trim();
        if (q.isEmpty()) {
            return results;
        }
        String[] terms = q.split("\\s+");
        for (Entry e : entries(context)) {
            String hay = (e.title + " " + e.channel + " " + e.area + " " + e.category + " "
                    + e.type + " " + e.tags).toLowerCase(Locale.US);
            boolean match = true;
            for (String term : terms) {
                if (!hay.contains(term)) {
                    match = false;
                    break;
                }
            }
            if (match) {
                results.add(toVideo(e));
                if (results.size() >= 200) {
                    break;
                }
            }
        }
        return results;
    }

    public static List<Video> continueWatching(Context context) {
        List<Video> result = new ArrayList<>();
        List<VideoStateService.State> states = VideoStateService.instance(context).getStates();
        for (int i = states.size() - 1; i >= 0; i--) {
            VideoStateService.State s = states.get(i);
            if (s.video != null && s.positionMs > 30000 && s.durationMs > 0
                    && s.positionMs < s.durationMs * 0.95) {
                result.add(Video.from(s.video));
            }
        }
        return result;
    }

    public static List<Video> history(Context context) {
        List<Video> result = new ArrayList<>();
        List<VideoStateService.State> states = VideoStateService.instance(context).getStates();
        for (int i = states.size() - 1; i >= 0; i--) {
            if (states.get(i).video != null) {
                result.add(Video.from(states.get(i).video));
            }
        }
        return result;
    }
}
