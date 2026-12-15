package com.tv.live;

import android.app.Activity;
import android.app.Dialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class MainActivity extends Activity {

    private static final int REQ_FILE = 1001;

    private RecyclerView groupList;
    private RecyclerView channelGrid;
    private TextView statusText;
    private View emptyView, loadingView;
    private TextView emptyTitle, emptyDesc;

    private GroupAdapter groupAdapter;
    private ChannelAdapter channelAdapter;
    private SourceStore store;

    private final List<Channel> allChannels = new ArrayList<>();
    private final List<Channel> shownChannels = new ArrayList<>();
    private final List<String> groups = new ArrayList<>();
    private String currentGroup = "全部";
    private boolean loading = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN,
                WindowManager.LayoutParams.FLAG_FULLSCREEN);

        store = new SourceStore(this);

        groupList = findViewById(R.id.groupList);
        channelGrid = findViewById(R.id.channelGrid);
        statusText = findViewById(R.id.statusText);
        emptyView = findViewById(R.id.emptyView);
        loadingView = findViewById(R.id.loadingView);
        emptyTitle = findViewById(R.id.emptyTitle);
        emptyDesc = findViewById(R.id.emptyDesc);

        groupList.setLayoutManager(new LinearLayoutManager(this));
        groupAdapter = new GroupAdapter(new GroupAdapter.OnGroupFocus() {
            @Override
            public void onFocus(int position, String group) {
                selectGroup(group, position);
            }
        });
        groupList.setAdapter(groupAdapter);

        channelGrid.setLayoutManager(new GridLayoutManager(this, 5));
        channelAdapter = new ChannelAdapter(new ChannelAdapter.OnChannelClick() {
            @Override
            public void onClick(int position, Channel channel) {
                openPlayer(position);
            }
        });
        channelGrid.setAdapter(channelAdapter);

        findViewById(R.id.btnAdd).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showAddDialog();
            }
        });
        findViewById(R.id.btnAdd).setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                showManageDialog();
                return true;
            }
        });
        findViewById(R.id.btnRefresh).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                reload();
            }
        });
        findViewById(R.id.btnRefresh).setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                showSettingsDialog();
                return true;
            }
        });
        findViewById(R.id.emptyAdd).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showAddDialog();
            }
        });

        reload();
    }

    // ---------------- 加载 ----------------

    private void reload() {
        if (loading) return;
        final List<SourceStore.Source> sources = store.list();
        if (sources.isEmpty()) {
            allChannels.clear();
            shownChannels.clear();
            groups.clear();
            groupAdapter.setData(groups);
            channelAdapter.setData(shownChannels);
            statusText.setText("未添加直播源");
            showEmpty("还没有直播源",
                    "支持 M3U / M3U8 / TXT 格式的直播源。\n添加一个源地址，频道就会自动出现在这里。");
            return;
        }

        loading = true;
        loadingView.setVisibility(View.VISIBLE);
        statusText.setText("正在加载…");

        new Thread(new Runnable() {
            @Override
            public void run() {
                final List<Channel> parsed = new ArrayList<>();
                final StringBuilder failed = new StringBuilder();
                for (SourceStore.Source s : sources) {
                    List<Channel> list = null;
                    String url = s.value == null ? "" : s.value.trim();
                    try {
                        if ("text".equals(s.type)) {
                            list = M3UParser.parse(s.value, s.name);
                            if (list.isEmpty() && (url.startsWith("http://") || url.startsWith("https://"))) {
                                list = oneChannel(url);
                            }
                        } else if (M3UParser.looksLikeDirectMedia(url)) {
                            list = oneChannel(url);
                        } else {
                            String content = Net.fetch(url);
                            if (M3UParser.isSingleStream(content)) {
                                list = oneChannel(url);
                            } else {
                                list = M3UParser.parse(content, s.name);
                                if (list.isEmpty()) list = oneChannel(url);
                            }
                        }
                    } catch (Exception e) {
                        // 列表拉不到时也先建一个单条流频道，让用户能进播放页看到具体错误
                        list = oneChannel(url);
                        failed.append(s.name).append("（列表拉取失败，按单条流播放）; ");
                    }
                    if (list == null || list.isEmpty()) {
                        failed.append(s.name).append("（没有解析到频道）; ");
                    } else {
                        parsed.addAll(list);
                    }
                }
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        loading = false;
                        loadingView.setVisibility(View.GONE);
                        applyChannels(parsed, failed.toString());
                    }
                });
            }
        }, "source-loader").start();
    }

    private void applyChannels(List<Channel> channels, String failedMsg) {
        allChannels.clear();
        allChannels.addAll(channels);

        Set<String> set = new LinkedHashSet<>();
        set.add("全部");
        for (Channel c : allChannels) set.add(c.group);
        groups.clear();
        groups.addAll(set);
        groupAdapter.setData(groups);

        if (allChannels.isEmpty()) {
            statusText.setText("加载失败");
            showEmpty("没有加载到频道",
                    failedMsg.isEmpty()
                            ? "检查一下源地址是否可访问，或换一个源试试。"
                            : "部分源加载失败：\n" + failedMsg);
            return;
        }

        emptyView.setVisibility(View.GONE);
        statusText.setText("共 " + allChannels.size() + " 个频道 · " + (groups.size() - 1) + " 个分组");
        if (!failedMsg.isEmpty()) {
            Toast.makeText(this, "部分源加载失败", Toast.LENGTH_SHORT).show();
        }
        selectGroup("全部", 0);
        channelGrid.requestFocus();
        int last = store.getLastIndex();
        if (last > 0 && last < shownChannels.size()) {
            channelGrid.scrollToPosition(last);
        }
    }

    private List<Channel> oneChannel(String url) {
        List<Channel> l = new ArrayList<>();
        l.add(new Channel(prettyName(url), url, "我的源", ""));
        return l;
    }

    private String prettyName(String url) {
        String u = url;
        int q = u.indexOf('?');
        if (q > 0) u = u.substring(0, q);
        while (u.endsWith("/")) u = u.substring(0, u.length() - 1);
        int slash = u.lastIndexOf('/');
        String name = slash >= 0 ? u.substring(slash + 1) : u;
        if (name.isEmpty()) {
            String host = Uri.parse(url).getHost();
            name = host == null ? "直播频道" : host;
        }
        return name;
    }

    private void showEmpty(String title, String desc) {
        emptyTitle.setText(title);
        emptyDesc.setText(desc);
        emptyView.setVisibility(View.VISIBLE);
        findViewById(R.id.emptyAdd).requestFocus();
    }

    private void selectGroup(String group, int position) {
        currentGroup = group;
        groupAdapter.setSelected(position);
        shownChannels.clear();
        if ("全部".equals(group)) {
            shownChannels.addAll(allChannels);
        } else {
            for (Channel c : allChannels) {
                if (group.equals(c.group)) shownChannels.add(c);
            }
        }
        channelAdapter.setData(shownChannels);
        channelGrid.scrollToPosition(0);
        if (shownChannels.isEmpty()) {
            showEmpty("这个分组还没有频道", "换一个分组看看。");
        } else {
            emptyView.setVisibility(View.GONE);
        }
    }

    private void openPlayer(int positionInShown) {
        if (shownChannels.isEmpty()) return;
        Channel ch = shownChannels.get(positionInShown);
        int globalIndex = allChannels.indexOf(ch);
        if (globalIndex < 0) globalIndex = 0;
        store.setLastIndex(globalIndex);

        PlaybackActivity.CHANNELS = new ArrayList<>(allChannels);
        Intent i = new Intent(this, PlaybackActivity.class);
        i.putExtra("index", globalIndex);
        startActivity(i);
    }

    // ---------------- 添加源 ----------------

    private void showAddDialog() {
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(30);
        box.setPadding(pad, pad, pad, dp(22));
        box.setBackgroundResource(R.drawable.bg_dialog);

        TextView title = new TextView(this);
        title.setText("添加直播源");
        title.setTextSize(20);
        title.setTypeface(null, Typeface.BOLD);
        title.setTextColor(0xFFF2F4F8);
        box.addView(title);

        TextView tip = new TextView(this);
        tip.setText("粘贴 M3U / TXT 直播源地址；也可以直接粘贴以 #EXTM3U 开头的源内容。");
        tip.setTextSize(13);
        tip.setTextColor(0xFF98A1B3);
        tip.setLineSpacing(dp(4), 1f);
        LinearLayout.LayoutParams tipLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tipLp.topMargin = dp(10);
        box.addView(tip, tipLp);

        final EditText input = new EditText(this);
        input.setHint("http://example.com/live.m3u");
        input.setHintTextColor(0xFF6B7385);
        input.setTextColor(0xFFF2F4F8);
        input.setTextSize(15);
        input.setBackgroundResource(R.drawable.bg_input);
        input.setPadding(dp(14), dp(12), dp(14), dp(12));
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        input.setMinLines(3);
        input.setGravity(Gravity.TOP | Gravity.START);
        LinearLayout.LayoutParams inputLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        inputLp.topMargin = dp(16);
        box.addView(input, inputLp);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.END);
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rowLp.topMargin = dp(20);
        box.addView(row, rowLp);

        TextView cancel = mkBtn("取消", false);
        TextView file = mkBtn("从文件导入", false);
        TextView ok = mkBtn("确定", true);
        for (TextView b : new TextView[]{cancel, file, ok}) {
            LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            bLp.leftMargin = dp(12);
            row.addView(b, bLp);
        }

        cancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });
        file.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
                pickFile();
            }
        });
        ok.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String text = input.getText().toString().trim();
                if (text.isEmpty()) {
                    Toast.makeText(MainActivity.this, "先粘贴一个源地址", Toast.LENGTH_SHORT).show();
                    return;
                }
                boolean isUrl = text.startsWith("http://") || text.startsWith("https://");
                if (!isUrl && !text.contains("#EXTM3U") && !text.contains("#EXTINF") && !text.contains(",")) {
                    Toast.makeText(MainActivity.this, "看起来不是有效的源地址或源内容", Toast.LENGTH_SHORT).show();
                    return;
                }
                SourceStore.Source src = isUrl
                        ? new SourceStore.Source(hostName(text), "url", text)
                        : new SourceStore.Source("粘贴的源 " + (store.list().size() + 1), "text", text);
                store.add(src);
                dialog.dismiss();
                Toast.makeText(MainActivity.this, "已添加，开始加载", Toast.LENGTH_SHORT).show();
                reload();
            }
        });

        dialog.setContentView(box);
        dialog.show();
        Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setLayout((int) (getResources().getDisplayMetrics().widthPixels * 0.62),
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setGravity(Gravity.CENTER);
        }
        input.requestFocus();
    }

    private void showSettingsDialog() {
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(30);
        box.setPadding(pad, pad, pad, dp(22));
        box.setBackgroundResource(R.drawable.bg_dialog);

        TextView title = new TextView(this);
        title.setText("设置");
        title.setTextSize(20);
        title.setTypeface(null, Typeface.BOLD);
        title.setTextColor(0xFFF2F4F8);
        box.addView(title);

        final boolean[] on = {Compat.isEnabled(this)};

        TextView tip = new TextView(this);
        tip.setText("兼容模式：跳过 https 证书校验。\n老电视 / 盒子的系统证书库很旧，握手会被拒绝，"
                + "表现为「网络连接失败」。国内源大多是 http，一般不影响；开启后兼容性最好。");
        tip.setTextSize(13);
        tip.setTextColor(0xFF98A1B3);
        tip.setLineSpacing(dp(5), 1f);
        LinearLayout.LayoutParams tipLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tipLp.topMargin = dp(10);
        box.addView(tip, tipLp);

        final TextView toggle = mkBtn("", false);
        LinearLayout.LayoutParams tlLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlLp.topMargin = dp(18);
        box.addView(toggle, tlLp);

        final String[] label = new String[1];
        label[0] = "兼容模式：" + (on[0] ? "已开启" : "已关闭");
        toggle.setText(label[0]);
        toggle.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                on[0] = !on[0];
                Compat.setEnabled(MainActivity.this, on[0]);
                if (on[0]) Compat.apply();
                toggle.setText("兼容模式：" + (on[0] ? "已开启" : "已关闭"));
            }
        });

        LinearLayout footer = new LinearLayout(this);
        footer.setGravity(Gravity.END);
        TextView close = mkBtn("完成", true);
        footer.addView(close);
        LinearLayout.LayoutParams fLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        fLp.topMargin = dp(18);
        box.addView(footer, fLp);
        close.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });

        dialog.setContentView(box);
        dialog.show();
        Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setLayout((int) (getResources().getDisplayMetrics().widthPixels * 0.6),
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setGravity(Gravity.CENTER);
        }
    }

    private void showManageDialog() {
        final List<SourceStore.Source> sources = store.list();
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(30);
        box.setPadding(pad, pad, pad, dp(22));
        box.setBackgroundResource(R.drawable.bg_dialog);

        TextView title = new TextView(this);
        title.setText("管理直播源");
        title.setTextSize(20);
        title.setTypeface(null, Typeface.BOLD);
        title.setTextColor(0xFFF2F4F8);
        box.addView(title);

        TextView tip = new TextView(this);
        tip.setText(sources.isEmpty() ? "还没有添加任何直播源。" : "选中条目可按确定键删除。");
        tip.setTextSize(13);
        tip.setTextColor(0xFF98A1B3);
        LinearLayout.LayoutParams tipLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tipLp.topMargin = dp(8);
        box.addView(tip, tipLp);

        for (int i = 0; i < sources.size(); i++) {
            final SourceStore.Source s = sources.get(i);
            final int idx = i;
            TextView item = mkBtn((i + 1) + ". " + s.name + "   [" + ("url".equals(s.type) ? "地址" : "内容") + "]", false);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.topMargin = dp(10);
            item.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            box.addView(item, lp);
            item.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    store.removeAt(idx);
                    dialog.dismiss();
                    Toast.makeText(MainActivity.this, "已删除，重新加载中", Toast.LENGTH_SHORT).show();
                    reload();
                }
            });
        }

        TextView close = mkBtn("关闭", true);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.topMargin = dp(20);
        clp.leftMargin = 0;
        LinearLayout footer = new LinearLayout(this);
        footer.setGravity(Gravity.END);
        footer.addView(close);
        box.addView(footer, clp);
        close.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });

        dialog.setContentView(box);
        dialog.show();
        Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setLayout((int) (getResources().getDisplayMetrics().widthPixels * 0.55),
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setGravity(Gravity.CENTER);
        }
    }

    private void pickFile() {
        try {
            Intent i = new Intent(Intent.ACTION_GET_CONTENT);
            i.setType("*/*");
            i.addCategory(Intent.CATEGORY_OPENABLE);
            startActivityForResult(Intent.createChooser(i, "选择直播源文件"), REQ_FILE);
        } catch (Exception e) {
            Toast.makeText(this, "这台设备没有可用的文件选择器，请改用粘贴地址", Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_FILE && resultCode == RESULT_OK && data != null && data.getData() != null) {
            Uri uri = data.getData();
            try {
                InputStream in = getContentResolver().openInputStream(uri);
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                int n;
                while (in != null && (n = in.read(buf)) > 0) out.write(buf, 0, n);
                if (in != null) in.close();
                String content = new String(out.toByteArray(), "UTF-8");
                if (content.trim().isEmpty()) {
                    Toast.makeText(this, "这个文件是空的", Toast.LENGTH_SHORT).show();
                    return;
                }
                store.add(new SourceStore.Source("本地文件 " + (store.list().size() + 1), "text", content));
                Toast.makeText(this, "已导入，开始加载", Toast.LENGTH_SHORT).show();
                reload();
            } catch (Exception e) {
                Toast.makeText(this, "读取文件失败：" + e.getMessage(), Toast.LENGTH_LONG).show();
            }
        }
    }

    // ---------------- 工具 ----------------

    private TextView mkBtn(String text, boolean primary) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(15);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(dp(22), dp(12), dp(22), dp(12));
        tv.setFocusable(true);
        tv.setClickable(true);
        if (primary) {
            tv.setTextColor(0xFF16181D);
            tv.setBackgroundResource(R.drawable.bg_button_primary);
        } else {
            tv.setTextColor(0xFFF2F4F8);
            tv.setBackgroundResource(R.drawable.bg_button);
        }
        return tv;
    }

    private String hostName(String url) {
        try {
            String h = Uri.parse(url).getHost();
            return h == null ? "直播源" : h;
        } catch (Exception e) {
            return "直播源";
        }
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }
}
