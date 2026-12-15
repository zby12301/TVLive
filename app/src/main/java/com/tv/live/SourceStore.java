package com.tv.live;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** 直播源持久化：type = url（地址） / text（直接粘贴的内容） */
public class SourceStore {

    public static class Source {
        public String name;
        public String type;
        public String value;

        public Source(String name, String type, String value) {
            this.name = name;
            this.type = type;
            this.value = value;
        }
    }

    private static final String PREF = "tv_live_prefs";
    private static final String KEY_SOURCES = "sources";
    private static final String KEY_LAST_INDEX = "last_index";

    private final SharedPreferences sp;

    public SourceStore(Context ctx) {
        sp = ctx.getApplicationContext().getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }

    public List<Source> list() {
        List<Source> out = new ArrayList<>();
        String raw = sp.getString(KEY_SOURCES, "[]");
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                out.add(new Source(o.optString("name"), o.optString("type", "url"), o.optString("value")));
            }
        } catch (Exception ignored) {
        }
        return out;
    }

    public void save(List<Source> sources) {
        JSONArray arr = new JSONArray();
        try {
            for (Source s : sources) {
                JSONObject o = new JSONObject();
                o.put("name", s.name);
                o.put("type", s.type);
                o.put("value", s.value);
                arr.put(o);
            }
        } catch (Exception ignored) {
        }
        sp.edit().putString(KEY_SOURCES, arr.toString()).apply();
    }

    public void add(Source s) {
        List<Source> l = list();
        l.add(s);
        save(l);
    }

    public void removeAt(int index) {
        List<Source> l = list();
        if (index >= 0 && index < l.size()) {
            l.remove(index);
            save(l);
        }
    }

    public boolean isEmpty() {
        return list().isEmpty();
    }

    public int getLastIndex() {
        return sp.getInt(KEY_LAST_INDEX, 0);
    }

    public void setLastIndex(int i) {
        sp.edit().putInt(KEY_LAST_INDEX, i).apply();
    }
}
