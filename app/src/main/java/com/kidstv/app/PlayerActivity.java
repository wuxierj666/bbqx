package com.kidstv.app;

import android.content.pm.ActivityInfo;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.exoplayer2.ExoPlayer;
import com.google.android.exoplayer2.MediaItem;
import com.google.android.exoplayer2.PlaybackException;
import com.google.android.exoplayer2.Player;
import com.google.android.exoplayer2.SimpleExoPlayer;
import com.google.android.exoplayer2.source.ProgressiveMediaSource;
import com.google.android.exoplayer2.source.hls.HlsMediaSource;
import com.google.android.exoplayer2.ui.PlayerView;
import com.google.android.exoplayer2.ext.okhttp.OkHttpDataSource;
import com.kidstv.app.adapter.EpisodeAdapter;
import com.kidstv.app.data.WatchHistoryManager;
import com.kidstv.app.network.BiliBiliParser;
import com.kidstv.app.network.OkHttpClientFactory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

public class PlayerActivity extends AppCompatActivity {
    public static final String EXTRA_BVID = "bvid";
    public static final String EXTRA_TITLE = "title";
    public static final String EXTRA_COVER = "cover";
    public static final String EXTRA_EPISODE = "episode";

    private PlayerView playerView;
    private ExoPlayer player;
    private ProgressBar progressBar;
    private TextView tvError;
    private View episodePanel;
    private View episodeHint;
    private View nextEpisodeButton;
    private RecyclerView rvEpisodes;
    private TextView tvEpisodeCount;

    private String bvid;
    private String title;
    private String cover;
    private BiliBiliParser parser;
    private List<BiliBiliParser.VideoPage> pages = new ArrayList<>();
    private EpisodeAdapter episodeAdapter;
    private int currentIndex = 0;
    private int startEpisodeIndex = 0;

    private List<String> currentUrlList = new ArrayList<>();
    private int currentUrlIndex = 0;
    private String lastErrorMsg = "";

    private final Handler uiHandler = new Handler(Looper.getMainLooper());
    private static final int BUFFER_TIMEOUT_MS = 8000;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // 全屏已由 AndroidManifest 中的 Theme.KidsTV.FullScreen 处理，不再重复设置 FLAG，避免电视闪退
        try {
            setContentView(R.layout.activity_player);
        } catch (Exception e) {
            android.util.Log.e("PlayerActivity", "setContentView failed", e);
            finish();
            return;
        }

        // 仅做最安全的设置：保持屏幕常亮 + 横屏
        // 不再调用 SystemUiVisibility/WindowInsetsController，避免 Android 6.0 等老旧电视闪退
        try {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        } catch (Exception ignore) {
        }
        try {
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);
        } catch (Exception ignore) {
        }

        try {
            initViews();
        } catch (Exception e) {
            android.util.Log.e("PlayerActivity", "initViews failed", e);
        }

        bvid = getIntent().getStringExtra(EXTRA_BVID);
        title = getIntent().getStringExtra(EXTRA_TITLE);
        cover = getIntent().getStringExtra(EXTRA_COVER);
        startEpisodeIndex = getIntent().getIntExtra(EXTRA_EPISODE, 0);

        try {
            parser = new BiliBiliParser();
            initPlayer();
            loadEpisodes();
        } catch (Exception e) {
            android.util.Log.e("PlayerActivity", "init failed", e);
            if (tvError != null) {
                tvError.setVisibility(View.VISIBLE);
                tvError.setText("播放器初始化失败: " + e.getMessage());
            }
        }
    }

    private void initViews() {
        playerView = findViewById(R.id.playerView);
        progressBar = findViewById(R.id.progressBar);
        tvError = findViewById(R.id.tvError);
        episodePanel = findViewById(R.id.episodePanel);
        episodeHint = findViewById(R.id.tvEpisodeHint);
        nextEpisodeButton = findViewById(R.id.tvNextEpisode);
        rvEpisodes = findViewById(R.id.rvEpisodes);
        tvEpisodeCount = findViewById(R.id.tvEpisodeCount);
        rvEpisodes.setLayoutManager(new LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false));
        playerView.setUseController(true);
        playerView.setControllerShowTimeoutMs(3000);
        episodeHint.setOnClickListener(v -> showEpisodePanel());
        nextEpisodeButton.setOnClickListener(v -> playNextEpisode());
        playerView.setOnClickListener(v -> toggleControlsVisibility());
    }

    private void initPlayer() {
        try {
            player = new SimpleExoPlayer.Builder(this).build();
            playerView.setPlayer(player);
        } catch (Throwable e) {
            android.util.Log.e("PlayerActivity", "ExoPlayer init failed", e);
            try {
                tvError.setVisibility(View.VISIBLE);
                tvError.setText("播放器创建失败: " + e.getMessage());
            } catch (Exception ignore) {
            }
            return;
        }

        player.addListener(new Player.Listener() {
            @Override
            public void onPlaybackStateChanged(int playbackState) {
                if (playbackState == Player.STATE_READY) {
                    uiHandler.removeCallbacks(bufferTimeoutRunnable);
                    progressBar.setVisibility(View.GONE);
                } else if (playbackState == Player.STATE_BUFFERING) {
                    progressBar.setVisibility(View.VISIBLE);
                    uiHandler.removeCallbacks(bufferTimeoutRunnable);
                    uiHandler.postDelayed(bufferTimeoutRunnable, BUFFER_TIMEOUT_MS);
                } else if (playbackState == Player.STATE_ENDED) {
                    uiHandler.removeCallbacks(bufferTimeoutRunnable);
                    playNextEpisode();
                }
                updateEpisodeButtonVisibility(playbackState);
            }

            @Override
            public void onPlayerError(PlaybackException error) {
                uiHandler.removeCallbacks(bufferTimeoutRunnable);
                android.util.Log.e("PlayerActivity", "ExoPlayerError: " + error.getMessage(), error);
                lastErrorMsg = error.getMessage();
                tryNextUrl();
            }
        });
    }

    /** 加载所有分集 */
    private void loadEpisodes() {
        progressBar.setVisibility(View.VISIBLE);
        tvError.setVisibility(View.GONE);

        parser.getVideoPages(bvid, new BiliBiliParser.PageListCallback() {
            @Override
            public void onSuccess(List<BiliBiliParser.VideoPage> result) {
                pages.clear();
                if (result != null) {
                    pages.addAll(result);
                }
                if (pages.isEmpty()) {
                    progressBar.setVisibility(View.GONE);
                    tvError.setVisibility(View.VISIBLE);
                    tvError.setText("没有可播放的分集");
                    return;
                }
                tvEpisodeCount.setText("共 " + pages.size() + " 集");
                episodeAdapter = new EpisodeAdapter(pages, (position, page) -> {
                    playEpisode(position);
                });
                rvEpisodes.setAdapter(episodeAdapter);
                // 有记录就从上次看到的集数开始，否则播放第一集
                int episodeToPlay = (startEpisodeIndex >= 0 && startEpisodeIndex < pages.size()) ? startEpisodeIndex : 0;
                playEpisode(episodeToPlay);
            }

            @Override
            public void onError(String error) {
                progressBar.setVisibility(View.GONE);
                tvError.setVisibility(View.VISIBLE);
                tvError.setText("视频解析失败: " + error);
                Toast.makeText(PlayerActivity.this, "解析失败: " + error, Toast.LENGTH_LONG).show();
            }
        });
    }

    /** 保存观看记录（包含当前集数） */
    private void saveWatchHistory() {
        try {
            if (bvid != null && title != null) {
                WatchHistoryManager manager = new WatchHistoryManager(this);
                manager.addHistory(bvid, title, cover, currentIndex);
            }
        } catch (Exception e) {
            android.util.Log.e("PlayerActivity", "saveWatchHistory failed", e);
        }
    }

    /** 播放指定分集 */
    private void playEpisode(int index) {
        if (index < 0 || index >= pages.size()) return;
        currentIndex = index;
        saveWatchHistory();
        if (episodeAdapter != null) {
            episodeAdapter.setSelectedPosition(index);
            rvEpisodes.scrollToPosition(index);
        }
        progressBar.setVisibility(View.VISIBLE);
        tvError.setVisibility(View.GONE);
        currentUrlList.clear();
        currentUrlIndex = 0;
        lastErrorMsg = "";

        BiliBiliParser.VideoPage page = pages.get(index);
        long cid = Long.parseLong(page.cid);
        android.util.Log.d("PlayerActivity", "playEpisode: bvid=" + bvid + ", cid=" + cid + ", page=" + index);
        uiHandler.removeCallbacksAndMessages(null);
        uiHandler.postDelayed(() -> {
            if (progressBar.getVisibility() == View.VISIBLE) {
                progressBar.setVisibility(View.GONE);
                tvError.setVisibility(View.VISIBLE);
                tvError.setText("视频加载超时，请检查网络或换一集试试");
            }
        }, 20000);

        parser.getPlayUrlList(bvid, cid, new BiliBiliParser.VideoUrlListCallback() {
            @Override
            public void onSuccess(List<String> urlList, String title) {
                uiHandler.removeCallbacksAndMessages(null);
                currentUrlList.clear();
                if (urlList != null) {
                    currentUrlList.addAll(urlList);
                }
                android.util.Log.d("PlayerActivity", "got " + currentUrlList.size() + " urls");
                currentUrlIndex = 0;
                if (currentUrlList.isEmpty()) {
                    progressBar.setVisibility(View.GONE);
                    tvError.setVisibility(View.VISIBLE);
                    tvError.setText("未找到可播放的视频地址");
                    return;
                }
                playCurrentUrl();
            }

            @Override
            public void onError(String error) {
                uiHandler.removeCallbacksAndMessages(null);
                android.util.Log.e("PlayerActivity", "playUrl error: " + error);
                progressBar.setVisibility(View.GONE);
                tvError.setVisibility(View.VISIBLE);
                tvError.setText("播放失败: " + error);
                Toast.makeText(PlayerActivity.this, "播放失败: " + error, Toast.LENGTH_LONG).show();
            }
        });
    }

    private final Runnable bufferTimeoutRunnable = new Runnable() {
        @Override
        public void run() {
            android.util.Log.d("PlayerActivity", "buffer timeout, trying next url");
            tryNextUrl();
        }
    };

    private void tryNextUrl() {
        currentUrlIndex++;
        if (currentUrlIndex < currentUrlList.size()) {
            android.util.Log.d("PlayerActivity", "try next url index=" + currentUrlIndex);
            progressBar.setVisibility(View.VISIBLE);
            tvError.setVisibility(View.GONE);
            playCurrentUrl();
        } else {
            progressBar.setVisibility(View.GONE);
            tvError.setVisibility(View.VISIBLE);
            String err = "所有线路均播放失败";
            if (lastErrorMsg != null && !lastErrorMsg.isEmpty()) {
                err += "\n(" + lastErrorMsg + ")";
            }
            tvError.setText(err);
            Toast.makeText(this, err, Toast.LENGTH_LONG).show();
        }
    }

    private void playCurrentUrl() {
        if (currentUrlIndex >= 0 && currentUrlIndex < currentUrlList.size()) {
            String url = currentUrlList.get(currentUrlIndex);
            android.util.Log.d("PlayerActivity", "playCurrentUrl: " + url);
            playVideo(url);
        }
    }

    private void playVideo(String url) {
        try {
            if (player == null) return;
            player.stop();
            player.clearMediaItems();

            OkHttpDataSource.Factory dataSourceFactory = new OkHttpDataSource.Factory(OkHttpClientFactory.getClient())
                    .setUserAgent("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36")
                    .setDefaultRequestProperties(new HashMap<String, String>() {{
                        put("Referer", "https://www.bilibili.com/");
                        put("Origin", "https://www.bilibili.com");
                    }});

            Uri uri = Uri.parse(url);
            MediaItem mediaItem = MediaItem.fromUri(uri);

            if (url.contains(".m3u8")) {
                HlsMediaSource mediaSource = new HlsMediaSource.Factory(dataSourceFactory)
                        .createMediaSource(mediaItem);
                player.setMediaSource(mediaSource);
            } else {
                ProgressiveMediaSource mediaSource = new ProgressiveMediaSource.Factory(dataSourceFactory)
                        .createMediaSource(mediaItem);
                player.setMediaSource(mediaSource);
            }

            player.prepare();
            player.setPlayWhenReady(true);
            hideEpisodePanel();
        } catch (Exception e) {
            android.util.Log.e("PlayerActivity", "playVideo exception: " + e.getMessage(), e);
            lastErrorMsg = e.getMessage();
            tryNextUrl();
        }
    }

    private void showEpisodePanel() {
        try {
            episodePanel.setVisibility(View.VISIBLE);
            episodeHint.setVisibility(View.GONE);
            uiHandler.removeCallbacksAndMessages(null);
            // 焦点转移到选集列表
            if (rvEpisodes != null && rvEpisodes.getAdapter() != null && rvEpisodes.getChildCount() > 0) {
                int safeIndex = Math.max(0, Math.min(currentIndex, rvEpisodes.getChildCount() - 1));
                View child = rvEpisodes.getChildAt(safeIndex);
                if (child != null) {
                    child.requestFocus();
                } else if (rvEpisodes != null) {
                    rvEpisodes.requestFocus();
                }
            } else if (rvEpisodes != null) {
                rvEpisodes.requestFocus();
            }
        } catch (Exception e) {
            android.util.Log.e("PlayerActivity", "showEpisodePanel failed", e);
        }
    }

    private boolean controlsVisible = true;

    private void toggleControlsVisibility() {
        if (controlsVisible) {
            playerView.hideController();
            controlsVisible = false;
            fadeOutTopButtons();
        } else {
            playerView.showController();
            controlsVisible = true;
            fadeInTopButtons();
        }
    }

    private void hideEpisodePanel() {
        episodePanel.setVisibility(View.GONE);
        if (player != null) {
            updateEpisodeButtonVisibility(player.getPlaybackState());
        }
    }

    private boolean isEpisodePanelVisible() {
        return episodePanel.getVisibility() == View.VISIBLE;
    }

    /** 根据播放状态控制顶部按钮显示：播放中延时隐藏，操作时显示 */
    private void updateEpisodeButtonVisibility(int playbackState) {
        if (isEpisodePanelVisible()) return;
        if (player == null) return;

        boolean isPlaying = playbackState == Player.STATE_READY && player.isPlaying();
        if (isPlaying) {
            // 播放中延时3秒隐藏按钮
            uiHandler.removeCallbacksAndMessages(null);
            uiHandler.postDelayed(this::fadeOutTopButtons, 3000);
        } else {
            // 暂停/缓冲时显示按钮
            uiHandler.removeCallbacksAndMessages(null);
            fadeInTopButtons();
        }
    }

    /** 操作时（快进/快退）显示按钮 */
    private void showButtonOnInteraction() {
        if (isEpisodePanelVisible()) return;
        uiHandler.removeCallbacksAndMessages(null);
        fadeInTopButtons();
        // 操作后3秒自动隐藏
        uiHandler.postDelayed(this::fadeOutTopButtons, 3000);
    }

    private void fadeOutTopButtons() {
        try {
            // 简化掉动画，直接隐藏，避免 Android 6.0 电视动画崩溃
            if (episodeHint != null && episodeHint.getVisibility() == View.VISIBLE) {
                episodeHint.setVisibility(View.GONE);
                episodeHint.setAlpha(1f);
            }
            if (nextEpisodeButton != null && nextEpisodeButton.getVisibility() == View.VISIBLE) {
                nextEpisodeButton.setVisibility(View.GONE);
                nextEpisodeButton.setAlpha(1f);
            }
        } catch (Exception e) {
            android.util.Log.e("PlayerActivity", "fadeOut failed", e);
        }
    }

    private void fadeInTopButtons() {
        try {
            if (episodeHint != null && episodeHint.getVisibility() != View.VISIBLE) {
                // 直接设为 VISIBLE（不加动画），避免某些设备动画崩溃
                episodeHint.setVisibility(View.VISIBLE);
                episodeHint.setAlpha(1f);
            }
            if (nextEpisodeButton != null && nextEpisodeButton.getVisibility() != View.VISIBLE) {
                nextEpisodeButton.setVisibility(View.VISIBLE);
                nextEpisodeButton.setAlpha(1f);
            }
        } catch (Exception e) {
            android.util.Log.e("PlayerActivity", "fadeIn failed", e);
        }
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        try {
            if (event.getAction() == KeyEvent.ACTION_DOWN) {
                switch (event.getKeyCode()) {
                    case KeyEvent.KEYCODE_MENU:
                    case KeyEvent.KEYCODE_INFO:
                        if (isEpisodePanelVisible()) {
                            hideEpisodePanel();
                        } else {
                            showEpisodePanel();
                        }
                        return true;
                    case KeyEvent.KEYCODE_BACK:
                        if (isEpisodePanelVisible()) {
                            hideEpisodePanel();
                            return true;
                        }
                        finish();
                        return true;
                    case KeyEvent.KEYCODE_DPAD_UP:
                        if (!isEpisodePanelVisible()) {
                            showEpisodePanel();
                            return true;
                        }
                        break;
                    case KeyEvent.KEYCODE_DPAD_DOWN:
                        if (isEpisodePanelVisible()) {
                            hideEpisodePanel();
                            return true;
                        }
                        break;
                    case KeyEvent.KEYCODE_DPAD_CENTER:
                    case KeyEvent.KEYCODE_ENTER:
                        if (!isEpisodePanelVisible()) {
                            togglePlayPause();
                            return true;
                        }
                        break;
                    case KeyEvent.KEYCODE_DPAD_LEFT:
                        if (isEpisodePanelVisible()) {
                            // 选集面板打开时，手动控制焦点，防止焦点跑出列表
                            moveEpisodeFocus(-1);
                            return true;
                        } else {
                            seekBackward();
                            return true;
                        }
                    case KeyEvent.KEYCODE_DPAD_RIGHT:
                        if (isEpisodePanelVisible()) {
                            // 选集面板打开时，手动控制焦点，防止焦点跑出列表
                            moveEpisodeFocus(1);
                            return true;
                        } else {
                            seekForward();
                            return true;
                        }
                    case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE:
                        togglePlayPause();
                        return true;
                    case KeyEvent.KEYCODE_MEDIA_NEXT:
                        playNextEpisode();
                        return true;
                    case KeyEvent.KEYCODE_MEDIA_PREVIOUS:
                        playPreviousEpisode();
                        return true;
                }
            }
        } catch (Exception e) {
            android.util.Log.e("PlayerActivity", "dispatchKeyEvent failed", e);
        }
        return super.dispatchKeyEvent(event);
    }

    /** 选集面板中手动移动焦点，防止焦点跑出列表边界 */
    private void moveEpisodeFocus(int direction) {
        try {
            if (rvEpisodes == null || episodeAdapter == null) return;
            int total = pages.size();
            if (total == 0) return;
            // 找到当前获得焦点的 position
            int focusedPos = -1;
            for (int i = 0; i < rvEpisodes.getChildCount(); i++) {
                View child = rvEpisodes.getChildAt(i);
                if (child != null && child.isFocused()) {
                    focusedPos = rvEpisodes.getChildAdapterPosition(child);
                    break;
                }
            }
            if (focusedPos < 0) {
                focusedPos = currentIndex;
            }
            int newPos = focusedPos + direction;
            if (newPos < 0) newPos = 0;
            if (newPos >= total) newPos = total - 1;
            // 滚动到目标位置，然后设置焦点
            rvEpisodes.scrollToPosition(newPos);
            final int finalPos = newPos;
            rvEpisodes.post(() -> {
                try {
                    RecyclerView.ViewHolder vh = rvEpisodes.findViewHolderForAdapterPosition(finalPos);
                    if (vh != null && vh.itemView != null) {
                        vh.itemView.requestFocus();
                    }
                } catch (Exception ignore) {
                }
            });
        } catch (Exception e) {
            android.util.Log.e("PlayerActivity", "moveEpisodeFocus failed", e);
        }
    }

    private void togglePlayPause() {
        try {
            if (player != null) {
                if (player.isPlaying()) {
                    player.pause();
                } else {
                    player.play();
                }
            }
        } catch (Exception e) {
            android.util.Log.e("PlayerActivity", "togglePlayPause failed", e);
        }
        // 暂停/播放时更新选集按钮显示状态（延迟到主线程，避免并发修改）
        try {
            uiHandler.post(() -> {
                try {
                    if (player != null) {
                        updateEpisodeButtonVisibility(player.getPlaybackState());
                    }
                } catch (Exception ignore) {
                }
            });
        } catch (Exception ignore) {
        }
    }

    /** 播放下一集，已到末集则提示 */
    private void playNextEpisode() {
        if (currentIndex + 1 < pages.size()) {
            playEpisode(currentIndex + 1);
        } else {
            Toast.makeText(this, "已经是最后一集啦", Toast.LENGTH_SHORT).show();
        }
    }

    /** 播放上一集 */
    private void playPreviousEpisode() {
        if (currentIndex - 1 >= 0) {
            playEpisode(currentIndex - 1);
        } else {
            Toast.makeText(this, "已经是第一集啦", Toast.LENGTH_SHORT).show();
        }
    }

    private void seekForward() {
        try {
            if (player != null) {
                long position = player.getCurrentPosition() + 10000;
                long duration = player.getDuration();
                if (duration > 0 && position > duration) {
                    position = duration;
                }
                player.seekTo(position);
            }
        } catch (Exception e) {
            android.util.Log.e("PlayerActivity", "seekForward failed", e);
        }
        showButtonOnInteraction();
    }

    private void seekBackward() {
        try {
            if (player != null) {
                long pos = player.getCurrentPosition() - 10000;
                if (pos < 0) pos = 0;
                player.seekTo(pos);
            }
        } catch (Exception e) {
            android.util.Log.e("PlayerActivity", "seekBackward failed", e);
        }
        showButtonOnInteraction();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        uiHandler.removeCallbacksAndMessages(null);
        if (player != null) {
            player.release();
            player = null;
        }
    }
}
