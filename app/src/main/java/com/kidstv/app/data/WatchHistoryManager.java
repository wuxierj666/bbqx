package com.kidstv.app.data;

import android.content.Context;
import android.content.SharedPreferences;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.List;

public class WatchHistoryManager {
    private static final String PREF_NAME = "watch_history";
    private static final String KEY_HISTORY = "history_list";
    private static final int MAX_COUNT = 20;

    private final SharedPreferences prefs;
    private final Gson gson;

    public WatchHistoryManager(Context context) {
        prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        gson = new Gson();
    }

    public void addHistory(String bvid, String title, String cover, int episodeIndex) {
        List<WatchHistoryItem> list = getHistory();
        // 移除已存在的相同记录（不用 removeIf，兼容 Android 6）
        for (int i = list.size() - 1; i >= 0; i--) {
            if (list.get(i).bvid.equals(bvid)) {
                list.remove(i);
            }
        }
        // 新记录插入到最前面
        list.add(0, new WatchHistoryItem(bvid, title, cover, System.currentTimeMillis(), episodeIndex));
        // 限制最大数量
        if (list.size() > MAX_COUNT) {
            list = list.subList(0, MAX_COUNT);
        }
        saveHistory(list);
    }

    public List<WatchHistoryItem> getHistory() {
        String json = prefs.getString(KEY_HISTORY, "[]");
        Type type = new TypeToken<List<WatchHistoryItem>>(){}.getType();
        try {
            List<WatchHistoryItem> list = gson.fromJson(json, type);
            return list != null ? list : new ArrayList<>();
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }

    public void clearHistory() {
        prefs.edit().remove(KEY_HISTORY).apply();
    }

    private void saveHistory(List<WatchHistoryItem> list) {
        prefs.edit().putString(KEY_HISTORY, gson.toJson(list)).apply();
    }

    public static class WatchHistoryItem {
        public String bvid;
        public String title;
        public String cover;
        public long timestamp;
        public int episodeIndex;

        public WatchHistoryItem(String bvid, String title, String cover, long timestamp, int episodeIndex) {
            this.bvid = bvid;
            this.title = title;
            this.cover = cover;
            this.timestamp = timestamp;
            this.episodeIndex = episodeIndex;
        }
    }
}
