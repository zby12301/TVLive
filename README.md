# 大屏直播（TVLive）

安卓电视 / 电视盒子端的直播播放器。**本身不带任何频道**，频道来自你自己添加的直播源。

- 支持 Android 4.1（API 16）及以上，老电视盒子也能装
- ExoPlayer 内核，HLS(m3u8) / DASH / MP4 / TS 等常见格式
- 纯 Java + Gradle 工程，clone 下来即可编译

## 功能

- 添加 M3U / M3U8 / TXT 直播源，支持多个源合并
- 支持直接粘贴源内容、或从本地文件导入
- 频道按 `group-title` 自动分组，左侧分组 + 右侧频道网格
- 单条流地址（`.mp4` / `.flv` / `.m3u8` 等）可直接添加为一个频道
- 兼容模式：跳过 https 证书校验，解决老电视系统证书库过期导致的握手失败（默认开启）
- 播放失败时显示错误码、完整地址、具体原因，并提供「网络诊断」（DNS → TCP → HTTP → TLS 逐项检测）
- 记住上次播放的频道

## 遥控器操作

| 界面 | 按键 | 作用 |
|---|---|---|
| 首页 | 方向键 | 移动焦点（左列分组 / 右侧频道） |
| 首页 | 确定 | 选分组 / 打开频道 |
| 首页 | 长按「添加直播源」 | 管理、删除已添加的源 |
| 首页 | 长按「刷新」 | 进入设置（开关兼容模式） |
| 播放页 | ← → | 上一个 / 下一个频道 |
| 播放页 | ↑ ↓ / 确定 / 菜单 | 显示控制栏 |
| 播放页 | 返回 | 收起控制栏，再按退出 |

## 版本记录

### v1.2
- 最低系统从 Android 5.0 降到 **4.1**（minSdk 16），修复电视盒子安装时「解析包错误」
- 换掉 Material 主题，改用 Android 4.x 也支持的系统主题
- 安装包补齐 v1 + v2 双签名，老系统只认 v1

### v1.1
- 修：单条流地址可以直接添加为一个频道，不用再拼成列表
- 新：兼容模式（跳过 https 证书校验），默认开启
- 新：播放失败显示错误码 / 地址 / 详情，并提供「网络诊断」
- 新：长按首页「刷新」进入设置，可开关兼容模式

### v1.0
- 首版：添加 m3u/m3u8 源、分组列表、ExoPlayer 播放

## 编译

需要 JDK 17 和 Android SDK（platform 33 + build-tools）。工程没有内置 gradle wrapper，用 Gradle 7.6 直接构建：

```bash
export JAVA_HOME=<jdk17 路径>
export ANDROID_SDK_ROOT=<android sdk 路径>
echo "sdk.dir=<android sdk 路径>" > local.properties
gradle assembleDebug
```

产物：`app/build/outputs/apk/debug/app-debug.apk`

## 目录结构

```
app/src/main/java/com/tv/live/
├── MainActivity.java       首页：源管理、分组、频道网格、设置
├── PlaybackActivity.java   播放页：ExoPlayer、遥控器换台、错误诊断入口
├── M3UParser.java          M3U / M3U8 / TXT 解析，单条流识别
├── SourceStore.java        源与频道的本地持久化（SharedPreferences）
├── Net.java                拉取源、UA、超时
├── Compat.java             兼容模式（证书校验开关）
├── Diagnostics.java        DNS / TCP / HTTP / TLS 逐项诊断
├── LogoLoader.java         频道台标异步加载 + 缓存
├── Channel.java / ChannelAdapter.java / GroupAdapter.java / App.java
```

## 图标说明

仓库里的应用图标和电视端 Banner 用的是**矢量图**（`res/drawable/ic_launcher.xml`、`tv_banner.xml`），仓库里不存二进制文件，clone 下来即可编译。
想换成自己的图标：把 PNG 放进 `res/mipmap-*`，再把 `AndroidManifest.xml` 里的 `android:icon` 指回 `@mipmap/ic_launcher`。

## 说明

- 应用只做播放器，**不内置、不分发任何频道源**，请使用你有权观看的直播源。
- 直播源若用 http 明文，已开启 `usesCleartextTraffic`。
- `local.properties`、签名文件、构建产物已在 `.gitignore` 中排除。

## License

MIT