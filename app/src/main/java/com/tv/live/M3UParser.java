package com.tv.live;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 解析 M3U / M3U8 / TXT 直播源 */
public class M3UParser {

    private static final Pattern P_LOGO = Pattern.compile("tvg-logo=\"([^\"]*)\"");
    private static final Pattern P_GROUP = Pattern.compile("group-title=\"([^\"]*)\"");
    private static final Pattern P_NAME = Pattern.compile("tvg-name=\"([^\"]*)\"");

    public static List<Channel> parse(String content, String sourceName) {
        List<Channel> result = new ArrayList<>();
        if (content == null || content.trim().isEmpty()) return result;
        String c = content.replace("\r\n", "\n").replace('\r', '\n').trim();
        String src = (sourceName == null || sourceName.trim().isEmpty()) ? "直播源" : sourceName.trim();
        String lower = c.toLowerCase(Locale.ROOT);

        if (lower.contains("#extm3u") || lower.contains("#extinf")) {
            result = parseM3u(c, src);
        } else {
            result = parseTxt(c, src);
        }

        // 去重（同名同地址只保留一条）
        LinkedHashMap<String, Channel> map = new LinkedHashMap<>();
        for (Channel ch : result) {
            if (ch.url.isEmpty()) continue;
            String key = ch.name + "\u0001" + ch.url;
            if (!map.containsKey(key)) map.put(key, ch);
        }
        return new ArrayList<>(map.values());
    }

    /** 地址本身就是一段媒体文件（不能当频道列表去解析） */
    public static boolean looksLikeDirectMedia(String url) {
        if (url == null) return false;
        String u = url.toLowerCase(Locale.ROOT);
        int q = u.indexOf('?');
        if (q > 0) u = u.substring(0, q);
        String[] exts = {".mp4", ".flv", ".ts", ".mkv", ".mov", ".m4v", ".mp3", ".aac", ".m4a", ".webm"};
        for (String e : exts) {
            if (u.endsWith(e)) return true;
        }
        return false;
    }

    /** 拉回来的内容是不是"单条流"（HLS 分片列表 / 主播放列表 / 二进制），而不是频道列表 */
    public static boolean isSingleStream(String content) {
        if (content == null) return true;
        String c = content.trim();
        if (c.isEmpty()) return true;
        if (c.indexOf('\u0000') >= 0) return true;
        String l = c.toLowerCase(Locale.ROOT);
        if (l.contains("#ext-x-stream-inf") || l.contains("#ext-x-targetduration")) return true;
        if (!l.contains("#extm3u") && !l.contains("#extinf")) {
            int hits = 0;
            for (String line : l.split("\n")) {
                if (line.contains(",") && (line.contains("http://") || line.contains("https://"))) {
                    hits++;
                    if (hits >= 2) return false;
                }
            }
            return true;
        }
        return false;
    }

    private static List<Channel> parseM3u(String c, String src) {
        List<Channel> list = new ArrayList<>();
        String[] lines = c.split("\n");
        String pendingName = null, pendingGroup = null, pendingLogo = null;

        for (String raw : lines) {
            String line = raw.trim();
            if (line.isEmpty()) continue;

            if (line.startsWith("#EXTINF")) {
                pendingLogo = attr(P_LOGO, line);
                pendingGroup = attr(P_GROUP, line);
                pendingName = attr(P_NAME, line);
                int comma = line.lastIndexOf(',');
                if (comma >= 0) {
                    String after = line.substring(comma + 1).trim();
                    if (!after.isEmpty()) pendingName = after;
                }
                if (pendingName == null || pendingName.trim().isEmpty()) pendingName = "未命名频道";
                continue;
            }
            if (line.startsWith("#")) continue;

            if (pendingName != null) {
                String group = (pendingGroup == null || pendingGroup.trim().isEmpty()) ? src : pendingGroup;
                list.add(new Channel(pendingName, line, group, pendingLogo));
                pendingName = null;
                pendingGroup = null;
                pendingLogo = null;
            } else if (isStreamUrl(line)) {
                list.add(new Channel(guessName(line), line, src, ""));
            }
        }
        return list;
    }

    private static List<Channel> parseTxt(String c, String src) {
        List<Channel> list = new ArrayList<>();
        String group = src;
        for (String raw : c.split("\n")) {
            String line = raw.trim();
            if (line.isEmpty() || line.startsWith("#") || line.startsWith("//")) continue;
            int idx = line.indexOf(',');
            if (idx <= 0) {
                if (isStreamUrl(line)) list.add(new Channel(guessName(line), line, group, ""));
                continue;
            }
            String name = line.substring(0, idx).trim();
            String value = line.substring(idx + 1).trim();
            if ("#genre#".equals(value)) {
                if (!name.isEmpty()) group = name;
                continue;
            }
            String url = firstStreamUrl(value);
            if (url != null && !name.isEmpty()) list.add(new Channel(name, url, group, ""));
        }
        return list;
    }

    private static String firstStreamUrl(String value) {
        String[] parts = value.split("[|#]");
        for (String p : parts) {
            String t = p.trim();
            if (isStreamUrl(t)) return t;
        }
        return null;
    }

    private static boolean isStreamUrl(String s) {
        if (s == null) return false;
        String t = s.trim().toLowerCase(Locale.ROOT);
        return t.startsWith("http://") || t.startsWith("https://") || t.startsWith("rtsp://")
                || t.startsWith("rtmp://") || t.startsWith("udp://") || t.startsWith("rtp://")
                || t.startsWith("igmp://") || t.startsWith("file://");
    }

    private static String guessName(String url) {
        String t = url;
        int q = t.indexOf('?');
        if (q > 0) t = t.substring(0, q);
        while (t.endsWith("/")) t = t.substring(0, t.length() - 1);
        int slash = t.lastIndexOf('/');
        if (slash >= 0 && slash + 1 < t.length()) return t.substring(slash + 1);
        return "直播频道";
    }

    private static String attr(Pattern p, String line) {
        Matcher m = p.matcher(line);
        return m.find() ? m.group(1) : null;
    }
}
