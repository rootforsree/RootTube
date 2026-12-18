package com.liskovsoft.smartyoutubetv2.common.misc;

import android.content.Context;
import android.content.SharedPreferences;

import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.BrowseSection;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.service.VideoStateService;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Bundled HackerTube catalog (hackertube.org dataset, ODC-By 1.0).
 * Videos app shows only these videos; playback runs through the
 * RootTube/SmartTube InnerTube core in-app (ad blocking, SponsorBlock).
 *
 * Sort/filter state persists in SharedPreferences "videos_catalog" and is
 * applied by homeRows, categoryRows and search. Continue watching and
 * history always stay unfiltered. An empty filter string means "all".
 */
public class HackerTubeCatalog {
    public static final int SECTION_CATEGORIES = 29;

    public static final String PREFS_NAME = "videos_catalog";

    /** Sort by HN score, highest first. Default. */
    public static final int SORT_BEST = 0;
    /** Sort by last HN recommendation year, newest first, then score. */
    public static final int SORT_LATEST = 1;

    private static final String KEY_SORT_MODE = "sort_mode";
    private static final String KEY_FILTER_LEVEL = "filter_level";
    private static final String KEY_FILTER_TYPE = "filter_type";
    private static final String KEY_FILTER_SHELF = "filter_shelf";
    private static final String KEY_FILTER_AREA = "filter_area";

    private static List<Entry> sEntries;

    private static class Entry {
        String vid, title, channel, area, category, type, level, shelf, why, tags;
        double score;
        int recommenders;
        int lastYear;
        int firstYear;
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
                e.lastYear = o.optInt("ly");
                e.firstYear = o.optInt("fy");
                e.shelf = o.optString("sl");
                if (!e.vid.isEmpty() && !e.title.isEmpty()) {
                    list.add(e);
                }
            }
        } catch (Exception ignored) {
        }
        sEntries = list;
        return list;
    }

    // ---- sort / filter preferences ----

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    /** Current sort mode: {@link #SORT_BEST} or {@link #SORT_LATEST}. */
    public static int getSortMode(Context context) {
        return prefs(context).getInt(KEY_SORT_MODE, SORT_BEST) == SORT_LATEST
                ? SORT_LATEST : SORT_BEST;
    }

    public static void setSortMode(Context context, int sortMode) {
        prefs(context).edit()
                .putInt(KEY_SORT_MODE, sortMode == SORT_LATEST ? SORT_LATEST : SORT_BEST)
                .apply();
    }

    /** Toggle BEST/LATEST, persist, and return the new sort mode. */
    public static int cycleSort(Context context) {
        int next = getSortMode(context) == SORT_LATEST ? SORT_BEST : SORT_LATEST;
        setSortMode(context, next);
        return next;
    }

    /** "Best" or "Latest", for the current sort mode. */
    public static String sortLabel(Context context) {
        return getSortMode(context) == SORT_LATEST ? "Latest" : "Best";
    }

    private static String getFilter(Context context, String key) {
        String value = prefs(context).getString(key, "");
        return value == null ? "" : value;
    }

    private static void setFilter(Context context, String key, String value) {
        prefs(context).edit()
                .putString(key, value == null ? "" : value.trim())
                .apply();
    }

    /** Advance a filter: "" (all) -> each distinct value in order -> "" again. */
    private static String cycleFilter(Context context, String key, List<String> values) {
        String current = getFilter(context, key);
        int next = values.indexOf(current) + 1;
        String value = next < values.size() ? values.get(next) : "";
        setFilter(context, key, value);
        return value;
    }

    /** Level filter, e.g. "intro"; "" means all levels. */
    public static String getLevelFilter(Context context) {
        return getFilter(context, KEY_FILTER_LEVEL);
    }

    public static void setLevelFilter(Context context, String level) {
        setFilter(context, KEY_FILTER_LEVEL, level);
    }

    /** Cycle the level filter and return the new value ("" = all). */
    public static String cycleLevelFilter(Context context) {
        return cycleFilter(context, KEY_FILTER_LEVEL, distinctLevels(context));
    }

    /** Content type filter, e.g. "talk"; "" means all types. */
    public static String getTypeFilter(Context context) {
        return getFilter(context, KEY_FILTER_TYPE);
    }

    public static void setTypeFilter(Context context, String type) {
        setFilter(context, KEY_FILTER_TYPE, type);
    }

    /** Cycle the type filter and return the new value ("" = all). */
    public static String cycleTypeFilter(Context context) {
        return cycleFilter(context, KEY_FILTER_TYPE, distinctTypes(context));
    }

    /** Shelf-life filter, e.g. "evergreen"; "" means all shelf lives. */
    public static String getShelfFilter(Context context) {
        return getFilter(context, KEY_FILTER_SHELF);
    }

    public static void setShelfFilter(Context context, String shelf) {
        setFilter(context, KEY_FILTER_SHELF, shelf);
    }

    /** Cycle the shelf-life filter and return the new value ("" = all). */
    public static String cycleShelfFilter(Context context) {
        return cycleFilter(context, KEY_FILTER_SHELF, distinctShelves(context));
    }

    /** Area filter, e.g. "Mathematics & Theoretical CS"; "" means all areas. */
    public static String getAreaFilter(Context context) {
        return getFilter(context, KEY_FILTER_AREA);
    }

    public static void setAreaFilter(Context context, String area) {
        setFilter(context, KEY_FILTER_AREA, area);
    }

    /** Cycle the area filter and return the new value ("" = all). */
    public static String cycleAreaFilter(Context context) {
        return cycleFilter(context, KEY_FILTER_AREA, distinctAreas(context));
    }

    /** Reset all four filters to "" (all). Sort mode is left unchanged. */
    public static void clearFilters(Context context) {
        prefs(context).edit()
                .putString(KEY_FILTER_LEVEL, "")
                .putString(KEY_FILTER_TYPE, "")
                .putString(KEY_FILTER_SHELF, "")
                .putString(KEY_FILTER_AREA, "")
                .apply();
    }

    public static boolean hasActiveFilters(Context context) {
        return !getLevelFilter(context).isEmpty()
                || !getTypeFilter(context).isEmpty()
                || !getShelfFilter(context).isEmpty()
                || !getAreaFilter(context).isEmpty();
    }

    /**
     * Active filter values joined with " · " in level/type/shelf/area order,
     * e.g. "intro · talk · evergreen". "All" when no filter is active.
     */
    public static String filterSummary(Context context) {
        List<String> parts = new ArrayList<>();
        for (String value : Arrays.asList(getLevelFilter(context), getTypeFilter(context),
                getShelfFilter(context), getAreaFilter(context))) {
            if (!value.isEmpty()) {
                parts.add(value);
            }
        }
        if (parts.isEmpty()) {
            return "All";
        }
        StringBuilder sb = new StringBuilder();
        for (String part : parts) {
            if (sb.length() > 0) {
                sb.append(" · ");
            }
            sb.append(part);
        }
        return sb.toString();
    }

    // ---- distinct filter values (from the full, unfiltered catalog) ----

    /** Distinct levels in difficulty order: intro, intermediate, advanced, general. */
    public static List<String> distinctLevels(Context context) {
        return orderedDistinct(context, new String[]{"intro", "intermediate", "advanced", "general"},
                e -> e.level);
    }

    /** Distinct content types, alphabetical. */
    public static List<String> distinctTypes(Context context) {
        return orderedDistinct(context, null, e -> e.type);
    }

    /** Distinct shelf lives: evergreen, dated (news is excluded from the catalog). */
    public static List<String> distinctShelves(Context context) {
        return orderedDistinct(context, new String[]{"evergreen", "dated", "news"},
                e -> e.shelf);
    }

    /** Distinct areas, alphabetical. */
    public static List<String> distinctAreas(Context context) {
        return orderedDistinct(context, null, e -> e.area);
    }

    private interface EntryField {
        String get(Entry e);
    }

    private static List<String> orderedDistinct(Context context, String[] preferredOrder,
                                                EntryField field) {
        Set<String> present = new LinkedHashSet<>();
        for (Entry e : entries(context)) {
            String value = field.get(e);
            if (value != null && !value.isEmpty()) {
                present.add(value);
            }
        }
        List<String> result = new ArrayList<>();
        if (preferredOrder != null) {
            for (String value : preferredOrder) {
                if (present.remove(value)) {
                    result.add(value);
                }
            }
        }
        List<String> rest = new ArrayList<>(present);
        Collections.sort(rest);
        result.addAll(rest);
        return result;
    }

    // ---- filtering + sorting ----

    private static boolean matchesFilter(String filter, String value) {
        return filter.isEmpty() || filter.equalsIgnoreCase(value);
    }

    /** Catalog entries passing the active filters, in the active sort order. */
    private static List<Entry> filteredSorted(Context context) {
        String level = getLevelFilter(context);
        String type = getTypeFilter(context);
        String shelf = getShelfFilter(context);
        String area = getAreaFilter(context);
        List<Entry> result = new ArrayList<>();
        for (Entry e : entries(context)) {
            if (matchesFilter(level, e.level)
                    && matchesFilter(type, e.type)
                    && matchesFilter(shelf, e.shelf)
                    && matchesFilter(area, e.area)) {
                result.add(e);
            }
        }
        if (getSortMode(context) == SORT_LATEST) {
            Collections.sort(result, (a, b) -> {
                int byYear = Integer.compare(b.lastYear, a.lastYear);
                return byYear != 0 ? byYear : Double.compare(b.score, a.score);
            });
        } else {
            Collections.sort(result, (a, b) -> Double.compare(b.score, a.score));
        }
        return result;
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

    private static Map<String, List<Entry>> byArea(List<Entry> entries) {
        Map<String, List<Entry>> byArea = new LinkedHashMap<>();
        for (Entry e : entries) {
            List<Entry> areaList = byArea.get(e.area);
            if (areaList == null) {
                areaList = new ArrayList<>();
                byArea.put(e.area, areaList);
            }
            areaList.add(e);
        }
        return byArea;
    }

    /**
     * Home: Continue watching (unfiltered), Best/Latest videos, then one row
     * per area. Sort and filters apply to every row except Continue watching.
     * Rows left empty by the filters are skipped.
     */

    public static final String ACTION_PREFIX = "videos-action:";

    private static Video actionCard(String action, String title, String subtitle) {
        Video v = new Video();
        v.videoId = ACTION_PREFIX + action;
        v.title = title;
        v.author = subtitle;
        v.secondTitle = subtitle;
        v.percentWatched = -1;
        return v;
    }

    /** D-pad reachable sort/filter controls as the first Home row. */
    private static VideoGroup sortFilterRow(Context context, BrowseSection section, int position) {
        VideoGroup g = VideoGroup.from(section);
        g.setTitle("Sort & filters");
        g.setPosition(position);
        String sort = getSortMode(context) == SORT_LATEST ? "Latest on HN" : "Best score";
        g.add(actionCard("sort", "Sort: " + sort, "OK to switch Best / Latest on HN"));
        g.add(actionCard("level", "Level: " + orAll(getLevelFilter(context)), "OK to change level filter"));
        g.add(actionCard("type", "Type: " + orAll(getTypeFilter(context)), "OK to change type filter"));
        g.add(actionCard("shelf", "Shelf: " + orAll(getShelfFilter(context)), "OK to change shelf filter"));
        g.add(actionCard("area", "Area: " + orAll(getAreaFilter(context)), "OK to change area filter"));
        g.add(actionCard("clear", "Clear filters", filterSummary(context)));
        return g;
    }

    private static String orAll(String value) {
        return value == null || value.isEmpty() ? "All" : value;
    }

    public static List<VideoGroup> homeRows(Context context, BrowseSection section) {
        List<VideoGroup> rows = new ArrayList<>();
        int pos = 0;
        rows.add(sortFilterRow(context, section, pos++));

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

        List<Entry> all = filteredSorted(context);
        if (!all.isEmpty()) {
            String title = getSortMode(context) == SORT_LATEST ? "Latest videos" : "Best videos";
            rows.add(group(section, title, pos++, all, 60));
        }

        for (Map.Entry<String, List<Entry>> area : byArea(all).entrySet()) {
            rows.add(group(section, area.getKey(), pos++, area.getValue(), 40));
        }
        return rows;
    }

    /** Categories: one row per area, deeper than home. Sort/filters applied. */
    public static List<VideoGroup> categoryRows(Context context, BrowseSection section) {
        List<VideoGroup> rows = new ArrayList<>();
        int pos = 0;
        for (Map.Entry<String, List<Entry>> area : byArea(filteredSorted(context)).entrySet()) {
            rows.add(group(section, area.getKey(), pos++, area.getValue(), 100));
        }
        return rows;
    }

    /** Search within the active filters, returned in the active sort order. */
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
        for (Entry e : filteredSorted(context)) {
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
