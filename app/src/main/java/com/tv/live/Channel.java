package com.tv.live;

/** 一个直播频道 */
public class Channel {
    public String name;
    public String url;
    public String group;
    public String logo;

    public Channel(String name, String url, String group, String logo) {
        this.name = name == null ? "未命名频道" : name;
        this.url = url == null ? "" : url;
        this.group = (group == null || group.trim().isEmpty()) ? "未分组" : group.trim();
        this.logo = logo == null ? "" : logo;
    }
}
