package com.tv.live;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import com.google.android.exoplayer2.ExoPlayer;
import com.google.android.exoplayer2.MediaItem;
import com.google.android.exoplayer2.PlaybackException;
import com.google.android.exoplayer2.Player;
import com.google.android.exoplayer2.source.DefaultMediaSourceFactory;
import com.google.android.exoplayer2.ui.AspectRatioFrameLayout;
import com.google.android.exoplayer2.ui.PlayerView;
import com.google.android.exoplayer2.upstream.DefaultHttpDataSource;

import java.util.ArrayList;
import java.util.List;

public class PlaybackActivity extends Activity {

    public static List<Channel> CHANNELS = new ArrayList<>();

    private PlayerView playerView;
    private ExoPlayer player;
    private ProgressBar buffering;
    private View overlay, errorView;
    private TextView channelName, channelGroup, btnPlay, osd, errorText;

    private int index = 0;
    private boolean overlayVisible = false;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Runnable hideTask;
    private Runnable osdTask;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_playback);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        int flags = View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION;
        if (android.os.Build.VERSION.SDK_INT >= 19) {
            flags |= View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_STABLE;
        }
        getWindow().getDecorView().setSystemUiVisibility(flags);

        if (CHANNELS == null || CHANNELS.isEmpty()) {
            Toast.makeText(this, "没有可播放的频道", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        playerView = findViewById(R.id.playerView);
        buffering = findViewById(R.id.buffering);
        overlay = findViewById(R.id.overlay);
        errorView = findViewById(R.id.errorView);
        channelName = findViewById(R.id.channelName);
        channelGroup = findViewById(R.id.channelGroup);
        btnPlay = findViewById(R.id.btnPlay);
        osd = findViewById(R.id.osd);
        errorText = findViewById(R.id.errorText);

        playerView.setResizeMode(AspectRatioFrameLayout.RESIZE_MODE_FIT);
        playerView.setUseController(false);

        DefaultHttpDataSource.Factory http = new DefaultHttpDataSource.Factory()
                .setUserAgent(Net.UA)
                .setConnectTimeoutMs(15000)
                .setReadTimeoutMs(20000)
                .setAllowCrossProtocolRedirects(true);

        player = new ExoPlayer.Builder(this)
                .setMediaSourceFactory(new DefaultMediaSourceFactory(http))
                .build();
        playerView.setPlayer(player);

        player.addListener(new Player.Listener() {
            @Override
            public void onPlaybackStateChanged(int state) {
                buffering.setVisibility(state == Player.STATE_BUFFERING ? View.VISIBLE : View.GONE);
                if (state == Player.STATE_READY) {
                    errorView.setVisibility(View.GONE);
                }
            }

            @Override
            public void onPlayerError(PlaybackException error) {
                buffering.setVisibility(View.GONE);
                showError(error);
            }

            @Override
            public void onIsPlayingChanged(boolean isPlaying) {
                btnPlay.setText(isPlaying ? "暂停" : "播放");
            }
        });

        findViewById(R.id.btnPrev).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                switchChannel(-1);
            }
        });
        findViewById(R.id.btnNext).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                switchChannel(1);
            }
        });
        findViewById(R.id.btnExit).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        btnPlay.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                togglePlay();
            }
        });
        findViewById(R.id.btnRetry).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                play(index);
            }
        });
        findViewById(R.id.btnNextOnError).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                switchChannel(1);
            }
        });
        findViewById(R.id.btnCompat).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Compat.setEnabled(PlaybackActivity.this, true);
                Compat.apply();
                Toast.makeText(PlaybackActivity.this, "已开启兼容模式，正在重试", Toast.LENGTH_SHORT).show();
                play(index);
            }
        });
        findViewById(R.id.btnDiag).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                runDiagnostics();
            }
        });

        View[] buttons = new View[]{findViewById(R.id.btnPrev), btnPlay,
                findViewById(R.id.btnNext), findViewById(R.id.btnExit)};
        for (View b : buttons) {
            b.setOnFocusChangeListener(new View.OnFocusChangeListener() {
                @Override
                public void onFocusChange(View v, boolean hasFocus) {
                    if (hasFocus) {
                        cancelHide();
                    } else {
                        scheduleHide();
                    }
                }
            });
        }

        index = getIntent().getIntExtra("index", 0);
        play(index);
    }

    private void play(int i) {
        if (CHANNELS.isEmpty()) return;
        index = (i % CHANNELS.size() + CHANNELS.size()) % CHANNELS.size();
        Channel ch = CHANNELS.get(index);

        channelName.setText(ch.name);
        channelGroup.setText(ch.group + "  ·  " + (index + 1) + " / " + CHANNELS.size());
        errorView.setVisibility(View.GONE);

        try {
            player.setMediaItem(MediaItem.fromUri(ch.url));
            player.prepare();
            player.setPlayWhenReady(true);
        } catch (Exception e) {
            errorText.setText("地址无效：" + ch.url + "\n" + e.getClass().getSimpleName() + "：" + e.getMessage());
            showErrorButtons(true);
            errorView.setVisibility(View.VISIBLE);
            focusRetry();
        }
        showOsd(ch.name);
    }

    private void switchChannel(int delta) {
        overlay.setVisibility(View.GONE);
        overlayVisible = false;
        cancelHide();
        play(index + delta);
    }

    private void togglePlay() {
        if (player.isPlaying()) {
            player.pause();
        } else {
            player.play();
        }
        btnPlay.setText(player.isPlaying() ? "暂停" : "播放");
    }

    private void showError(PlaybackException error) {
        Channel ch = CHANNELS.get(index);
        String code = error == null ? "" : error.getErrorCodeName();
        StringBuilder sb = new StringBuilder();
        sb.append("错误码：").append(code).append("\n");
        sb.append("地址：").append(ch.url).append("\n");
        if (error != null && error.getCause() != null) {
            Throwable c = error.getCause();
            sb.append("原因：").append(c.getClass().getSimpleName());
            if (c.getMessage() != null) sb.append("：").append(c.getMessage());
            sb.append("\n");
        }
        if (code != null && code.contains("NETWORK")) {
            sb.append("提示：连不上这个地址。若是老电视，先试「开兼容模式重试」；\n"
                    + "还不行就点「网络诊断」看卡在哪一步。");
        } else if (code != null && (code.contains("PARSING") || code.contains("DECODING"))) {
            sb.append("提示：地址能连上，但内容解不开，可能是源格式不支持或编码方式（如 H.265）设备解不了。");
        } else if (code != null && code.contains("404")) {
            sb.append("提示：服务器返回 404，这个源已经失效了。");
        } else {
            sb.append("提示：可能是直播源失效、网络不通，或频道当前没有开播。");
        }
        errorText.setText(sb.toString());
        showErrorButtons(Compat.isEnabled(this));
        errorView.setVisibility(View.VISIBLE);
        focusRetry();
        hideOverlay();
    }

    private void showErrorButtons(boolean hideCompat) {
        View compat = findViewById(R.id.btnCompat);
        if (compat != null) compat.setVisibility(hideCompat ? View.GONE : View.VISIBLE);
    }

    private void focusRetry() {
        final View retry = findViewById(R.id.btnRetry);
        errorView.post(new Runnable() {
            @Override
            public void run() {
                retry.requestFocus();
            }
        });
    }

    private void runDiagnostics() {
        if (CHANNELS.isEmpty()) return;
        final String url = CHANNELS.get(index).url;
        Toast.makeText(this, "正在诊断…", Toast.LENGTH_SHORT).show();
        new Thread(new Runnable() {
            @Override
            public void run() {
                final String result = Diagnostics.run(url);
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (isFinishing()) return;
                        new AlertDialog.Builder(PlaybackActivity.this)
                                .setTitle("网络诊断")
                                .setMessage(result)
                                .setPositiveButton("知道了", null)
                                .show();
                    }
                });
            }
        }, "diag").start();
    }

    // ---------------- 遥控器 ----------------

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (event.getAction() == KeyEvent.ACTION_DOWN) {
            int code = event.getKeyCode();
            if (code == KeyEvent.KEYCODE_BACK) {
                if (overlayVisible) {
                    hideOverlay();
                    return true;
                }
                return super.dispatchKeyEvent(event);
            }
            if (code == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) {
                togglePlay();
                return true;
            }
            if (code == KeyEvent.KEYCODE_MEDIA_NEXT) {
                switchChannel(1);
                return true;
            }
            if (code == KeyEvent.KEYCODE_MEDIA_PREVIOUS) {
                switchChannel(-1);
                return true;
            }
            if (overlayVisible) {
                return super.dispatchKeyEvent(event);
            }
            switch (code) {
                case KeyEvent.KEYCODE_DPAD_LEFT:
                    switchChannel(-1);
                    return true;
                case KeyEvent.KEYCODE_DPAD_RIGHT:
                    switchChannel(1);
                    return true;
                case KeyEvent.KEYCODE_DPAD_DOWN:
                case KeyEvent.KEYCODE_DPAD_UP:
                case KeyEvent.KEYCODE_DPAD_CENTER:
                case KeyEvent.KEYCODE_ENTER:
                case KeyEvent.KEYCODE_MENU:
                    showOverlay();
                    return true;
                default:
                    break;
            }
        }
        return super.dispatchKeyEvent(event);
    }

    private void showOverlay() {
        overlay.setVisibility(View.VISIBLE);
        overlayVisible = true;
        overlay.post(new Runnable() {
            @Override
            public void run() {
                btnPlay.requestFocus();
            }
        });
        scheduleHide();
    }

    private void hideOverlay() {
        overlay.setVisibility(View.GONE);
        overlayVisible = false;
        cancelHide();
    }

    private void scheduleHide() {
        cancelHide();
        hideTask = new Runnable() {
            @Override
            public void run() {
                if (overlayVisible) hideOverlay();
            }
        };
        handler.postDelayed(hideTask, 8000);
    }

    private void cancelHide() {
        if (hideTask != null) {
            handler.removeCallbacks(hideTask);
            hideTask = null;
        }
    }

    private void showOsd(String text) {
        osd.setText(text);
        osd.setVisibility(View.VISIBLE);
        if (osdTask != null) handler.removeCallbacks(osdTask);
        osdTask = new Runnable() {
            @Override
            public void run() {
                osd.setVisibility(View.GONE);
            }
        };
        handler.postDelayed(osdTask, 2500);
    }

    // ---------------- 生命周期 ----------------

    @Override
    protected void onPause() {
        super.onPause();
        if (player != null) player.setPlayWhenReady(false);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (player != null && errorView.getVisibility() != View.VISIBLE) {
            player.setPlayWhenReady(true);
        }
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (player != null) player.setPlayWhenReady(false);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        cancelHide();
        if (osdTask != null) handler.removeCallbacks(osdTask);
        if (player != null) {
            player.release();
            player = null;
        }
    }
}
