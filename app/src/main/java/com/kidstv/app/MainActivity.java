package com.kidstv.app;

import android.app.Dialog;
import android.content.Intent;
import android.content.res.Configuration;
import android.os.Bundle;
import android.view.View;
import android.view.Window;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.kidstv.app.adapter.CategoryAdapter;
import com.kidstv.app.adapter.HistoryAdapter;
import com.kidstv.app.adapter.VideoAdapter;
import com.kidstv.app.data.WatchHistoryManager;
import com.kidstv.app.model.VideoData;
import com.kidstv.app.model.VideoItem;
import com.kidstv.app.network.ApiClient;

import java.util.List;

public class MainActivity extends AppCompatActivity {
    private RecyclerView rvCategory;
    private RecyclerView rvVideoList;
    private TextView tvCategoryTitle;
    private ProgressBar progressBar;
    private View llError;
    private TextView tvError;
    private View btnHistory;

    private CategoryAdapter categoryAdapter;
    private VideoAdapter videoAdapter;
    private VideoData videoData;
    private String currentCategory;
    private GridLayoutManager videoLayoutManager;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setFlags(android.view.WindowManager.LayoutParams.FLAG_FULLSCREEN,
                android.view.WindowManager.LayoutParams.FLAG_FULLSCREEN);
        setContentView(R.layout.activity_main);

        initViews();
        loadData();
    }

    private void initViews() {
        rvCategory = findViewById(R.id.rvCategory);
        rvVideoList = findViewById(R.id.rvVideoList);
        tvCategoryTitle = findViewById(R.id.tvCategoryTitle);
        progressBar = findViewById(R.id.progressBar);
        llError = findViewById(R.id.llError);
        tvError = findViewById(R.id.tvError);
        findViewById(R.id.btnRetry).setOnClickListener(v -> loadData());

        btnHistory = findViewById(R.id.btnHistory);
        btnHistory.setOnClickListener(v -> showHistoryDialog());

        rvCategory.setLayoutManager(new LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false));
        int spanCount = getResources().getConfiguration().screenWidthDp / 180;
        spanCount = Math.max(2, Math.min(6, spanCount));
        videoLayoutManager = new GridLayoutManager(this, spanCount);
        rvVideoList.setLayoutManager(videoLayoutManager);
    }

    private void loadData() {
        progressBar.setVisibility(View.VISIBLE);
        llError.setVisibility(View.GONE);
        rvCategory.setVisibility(View.GONE);
        rvVideoList.setVisibility(View.GONE);

        ApiClient.getInstance().loadVideoData(new ApiClient.DataCallback() {
            @Override
            public void onSuccess(VideoData data) {
                videoData = data;
                progressBar.setVisibility(View.GONE);
                rvCategory.setVisibility(View.VISIBLE);
                rvVideoList.setVisibility(View.VISIBLE);
                setupCategoryList();
                if (data.getClassNameList() != null && !data.getClassNameList().isEmpty()) {
                    selectCategory(0, data.getClassNameList().get(0));
                }
            }

            @Override
            public void onError(String error) {
                progressBar.setVisibility(View.GONE);
                llError.setVisibility(View.VISIBLE);
                tvError.setText(getString(R.string.error_load_failed) + "\n" + error);
            }
        });
    }

    private void setupCategoryList() {
        categoryAdapter = new CategoryAdapter(videoData.getClassNameList(), (position, category) -> {
            selectCategory(position, category);
        });
        rvCategory.setAdapter(categoryAdapter);
    }

    private void selectCategory(int position, String category) {
        currentCategory = category;
        tvCategoryTitle.setText(category);
        categoryAdapter.setSelectedPosition(position);
        rvCategory.scrollToPosition(position);
        rvCategory.post(() -> {
            try {
                RecyclerView.ViewHolder vh = rvCategory.findViewHolderForAdapterPosition(position);
                if (vh != null && vh.itemView != null) {
                    vh.itemView.requestFocus();
                }
            } catch (Exception ignore) {
            }
        });

        List<VideoItem> videoList = videoData.getVideoClassInfoList().get(category);
        if (videoAdapter == null) {
            videoAdapter = new VideoAdapter(videoList, item -> {
                openPlayer(item);
            });
            rvVideoList.setAdapter(videoAdapter);
        } else {
            videoAdapter.updateData(videoList);
        }
    }

    private void openPlayer(VideoItem item) {
        try {
            Intent intent = new Intent(this, PlayerActivity.class);
            intent.putExtra(PlayerActivity.EXTRA_BVID, item.getBvid());
            intent.putExtra(PlayerActivity.EXTRA_TITLE, item.getTitle());
            intent.putExtra(PlayerActivity.EXTRA_COVER, item.getPicUrl());
            startActivity(intent);
        } catch (Exception e) {
            android.util.Log.e("MainActivity", "openPlayer failed", e);
        }
    }

    /** 让焦点回到当前选中的分类项 */
    private void focusCurrentCategory() {
        try {
            if (rvCategory == null || categoryAdapter == null) return;
            int pos = categoryAdapter.getSelectedPosition();
            rvCategory.scrollToPosition(pos);
            rvCategory.post(() -> {
                try {
                    RecyclerView.ViewHolder vh = rvCategory.findViewHolderForAdapterPosition(pos);
                    if (vh != null && vh.itemView != null) {
                        vh.itemView.requestFocus();
                    } else {
                        rvCategory.requestFocus();
                    }
                } catch (Exception ignore) {
                }
            });
        } catch (Exception e) {
            android.util.Log.e("MainActivity", "focusCurrentCategory failed", e);
        }
    }

    /** 判断当前焦点是否在视频列表第一行 */
    private boolean isOnFirstRow() {
        try {
            if (rvVideoList == null || videoLayoutManager == null) return false;
            int spanCount = videoLayoutManager.getSpanCount();
            int focusedPos = getFocusedVideoPosition();
            if (focusedPos < 0) return false;
            return focusedPos < spanCount;
        } catch (Exception e) {
            return false;
        }
    }

    /** 获取视频列表中当前获得焦点的 item position */
    private int getFocusedVideoPosition() {
        try {
            if (rvVideoList == null) return -1;
            View focused = rvVideoList.findFocus();
            if (focused == null) return -1;
            View itemView = focused;
            while (itemView != null && itemView.getParent() != rvVideoList) {
                if (itemView.getParent() instanceof View) {
                    itemView = (View) itemView.getParent();
                } else {
                    break;
                }
            }
            if (itemView == null || itemView.getParent() != rvVideoList) return -1;
            return rvVideoList.getChildAdapterPosition(itemView);
        } catch (Exception e) {
            return -1;
        }
    }

    /** 视频网格中移动焦点：direction 为正向下/右，负向上/左；isHorizontal 为 true 是水平移动 */
    private void moveVideoFocus(int direction, boolean isHorizontal) {
        try {
            if (rvVideoList == null || videoLayoutManager == null || videoAdapter == null) return;
            int total = videoAdapter.getItemCount();
            if (total == 0) return;
            int spanCount = videoLayoutManager.getSpanCount();
            int focusedPos = getFocusedVideoPosition();
            if (focusedPos < 0) focusedPos = 0;

            int newPos;
            if (isHorizontal) {
                newPos = focusedPos + direction;
                int currentRow = focusedPos / spanCount;
                int newRow = newPos / spanCount;
                // 水平移动不能跨行
                if (newRow != currentRow) {
                    return;
                }
                if (newPos < 0 || newPos >= total) return;
            } else {
                newPos = focusedPos + direction * spanCount;
                if (newPos < 0 || newPos >= total) return;
            }

            final int finalPos = newPos;
            rvVideoList.scrollToPosition(finalPos);
            rvVideoList.post(() -> {
                try {
                    RecyclerView.ViewHolder vh = rvVideoList.findViewHolderForAdapterPosition(finalPos);
                    if (vh != null && vh.itemView != null) {
                        View focusTarget = vh.itemView.findViewById(R.id.llItem);
                        if (focusTarget != null) {
                            focusTarget.setFocusable(true);
                            focusTarget.requestFocus();
                        } else {
                            vh.itemView.setFocusable(true);
                            vh.itemView.requestFocus();
                        }
                    }
                } catch (Exception ignore) {}
            });
        } catch (Exception e) {
            android.util.Log.e("MainActivity", "moveVideoFocus failed", e);
        }
    }

    /** 弹出退出确认对话框（可爱风格） */
    private void showExitConfirmDialog() {
        try {
            Dialog dialog = new Dialog(this);
            dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
            dialog.setContentView(R.layout.dialog_exit);
            dialog.setCancelable(true);

            if (dialog.getWindow() != null) {
                dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
                android.view.WindowManager.LayoutParams params = dialog.getWindow().getAttributes();
                params.width = (int) (getResources().getDisplayMetrics().widthPixels * 0.55);
                dialog.getWindow().setAttributes(params);
            }

            View btnStay = dialog.findViewById(R.id.btnStay);
            View btnExit = dialog.findViewById(R.id.btnExit);

            btnStay.setOnClickListener(v -> dialog.dismiss());
            btnExit.setOnClickListener(v -> {
                dialog.dismiss();
                finish();
            });

            dialog.show();
            // 默认焦点放在"拜拜"按钮，按返回直接退出
            btnExit.post(() -> btnExit.requestFocus());
        } catch (Exception e) {
            android.util.Log.e("MainActivity", "showExitConfirmDialog failed", e);
            finish();
        }
    }

    /** 弹出观看记录对话框 */
    private void showHistoryDialog() {
        try {
            Dialog dialog = new Dialog(this);
            dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
            dialog.setContentView(R.layout.dialog_history);
            dialog.setCancelable(true);

            if (dialog.getWindow() != null) {
                dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
                android.view.WindowManager.LayoutParams params = dialog.getWindow().getAttributes();
                params.width = (int) (getResources().getDisplayMetrics().widthPixels * 0.85);
                dialog.getWindow().setAttributes(params);
            }

            RecyclerView rvHistory = dialog.findViewById(R.id.rvHistory);
            TextView tvEmpty = dialog.findViewById(R.id.tvEmpty);
            View btnClose = dialog.findViewById(R.id.btnClose);
            View btnClear = dialog.findViewById(R.id.btnClear);

            WatchHistoryManager manager = new WatchHistoryManager(this);
            List<WatchHistoryManager.WatchHistoryItem> historyList = manager.getHistory();

            int spanCount = 4;
            int screenWidth = getResources().getDisplayMetrics().widthPixels;
            float density = getResources().getDisplayMetrics().density;
            int dialogWidth = (int) (screenWidth * 0.85);
            int itemWidth = (int) (172 * density); // 160dp + margins
            if (itemWidth > 0) {
                spanCount = Math.max(2, dialogWidth / itemWidth);
            }
            rvHistory.setLayoutManager(new GridLayoutManager(this, spanCount));
            HistoryAdapter adapter = new HistoryAdapter(historyList, item -> {
                dialog.dismiss();
                Intent intent = new Intent(this, PlayerActivity.class);
                intent.putExtra(PlayerActivity.EXTRA_BVID, item.bvid);
                intent.putExtra(PlayerActivity.EXTRA_TITLE, item.title);
                intent.putExtra(PlayerActivity.EXTRA_EPISODE, item.episodeIndex);
                startActivity(intent);
            });
            rvHistory.setAdapter(adapter);

            if (historyList.isEmpty()) {
                rvHistory.setVisibility(View.GONE);
                tvEmpty.setVisibility(View.VISIBLE);
            } else {
                rvHistory.setVisibility(View.VISIBLE);
                tvEmpty.setVisibility(View.GONE);
            }

            btnClose.setOnClickListener(v -> dialog.dismiss());
            btnClear.setOnClickListener(v -> {
                manager.clearHistory();
                adapter.updateData(new java.util.ArrayList<>());
                rvHistory.setVisibility(View.GONE);
                tvEmpty.setVisibility(View.VISIBLE);
            });

            // 电视焦点链：关闭按钮按上键回到网格
            btnClose.setNextFocusUpId(R.id.rvHistory);

            dialog.setOnShowListener(d -> {
                // 非空时初始焦点放在第一个记录，方便电视直接操作；空记录时焦点给关闭按钮
                if (!historyList.isEmpty()) {
                    rvHistory.post(() -> {
                        try {
                            View first = rvHistory.getLayoutManager().findViewByPosition(0);
                            if (first != null) {
                                first.requestFocus();
                            } else {
                                rvHistory.scrollToPosition(0);
                                rvHistory.post(() -> {
                                    View retry = rvHistory.getLayoutManager().findViewByPosition(0);
                                    if (retry != null) retry.requestFocus();
                                    else btnClose.requestFocus();
                                });
                            }
                        } catch (Exception e) {
                            btnClose.requestFocus();
                        }
                    });
                } else {
                    btnClose.requestFocus();
                }
            });

            dialog.show();
        } catch (Exception e) {
            android.util.Log.e("MainActivity", "showHistoryDialog failed", e);
        }
    }

    @Override
    public boolean dispatchKeyEvent(android.view.KeyEvent event) {
        try {
            // BACK 键最优先：弹出确认对话框，不让任何子 view 拦截
            if (event.getAction() == android.view.KeyEvent.ACTION_DOWN
                    && event.getKeyCode() == android.view.KeyEvent.KEYCODE_BACK) {
                showExitConfirmDialog();
                return true;
            }
            if (event.getAction() == android.view.KeyEvent.ACTION_DOWN) {
                switch (event.getKeyCode()) {
                    case android.view.KeyEvent.KEYCODE_DPAD_UP:
                        // 视频列表按上键 → 第一行才跳转到分类导航栏，否则手动上移一行
                        if (rvVideoList != null && rvVideoList.hasFocus()) {
                            if (isOnFirstRow()) {
                                focusCurrentCategory();
                            } else {
                                moveVideoFocus(-1, false);
                            }
                            return true;
                        }
                        // 分类导航栏按上键 → 跳到观看记录按钮
                        if (rvCategory != null && rvCategory.hasFocus()) {
                            if (btnHistory != null) {
                                btnHistory.requestFocus();
                            }
                            return true;
                        }
                        break;
                    case android.view.KeyEvent.KEYCODE_DPAD_DOWN:
                        // 观看记录按钮按下键 → 跳到分类导航栏
                        if (btnHistory != null && btnHistory.hasFocus()) {
                            if (rvCategory != null) {
                                focusCurrentCategory();
                            }
                            return true;
                        }
                        // 分类导航栏按下键 → 跳转到视频列表第一行第一个
                        if (rvCategory != null && rvCategory.hasFocus()) {
                            if (rvVideoList != null) {
                                rvVideoList.setFocusable(true);
                                rvVideoList.setFocusableInTouchMode(true);
                                rvVideoList.post(() -> {
                                    try {
                                        rvVideoList.scrollToPosition(0);
                                        rvVideoList.post(() -> {
                                            try {
                                                if (rvVideoList.getChildCount() > 0) {
                                                    View firstChild = rvVideoList.getChildAt(0);
                                                    if (firstChild != null) {
                                                        View focusTarget = firstChild.findViewById(R.id.llItem);
                                                        if (focusTarget != null) {
                                                            focusTarget.setFocusable(true);
                                                            focusTarget.requestFocus();
                                                        } else {
                                                            firstChild.setFocusable(true);
                                                            firstChild.requestFocus();
                                                        }
                                                    }
                                                } else {
                                                    rvVideoList.requestFocus();
                                                }
                                            } catch (Exception ignore) {
                                            }
                                        });
                                    } catch (Exception ignore) {
                                    }
                                });
                            }
                            return true;
                        }
                        // 视频列表按下键 → 手动下移一行
                        if (rvVideoList != null && rvVideoList.hasFocus()) {
                            moveVideoFocus(1, false);
                            return true;
                        }
                        break;
                    case android.view.KeyEvent.KEYCODE_DPAD_LEFT:
                        // 焦点在分类导航栏 → 手动切换分类
                        if (rvCategory != null && rvCategory.hasFocus() && videoData != null) {
                            List<String> categories = videoData.getClassNameList();
                            if (categories != null && !categories.isEmpty()) {
                                int currentPos = categories.indexOf(currentCategory);
                                if (currentPos > 0) {
                                    selectCategory(currentPos - 1, categories.get(currentPos - 1));
                                } else {
                                    int last = categories.size() - 1;
                                    selectCategory(last, categories.get(last));
                                }
                                return true;
                            }
                        }
                        // 焦点在视频列表 → 手动左移一列（防止焦点跑出列表）
                        if (rvVideoList != null && rvVideoList.hasFocus()) {
                            moveVideoFocus(-1, true);
                            return true;
                        }
                        break;
                    case android.view.KeyEvent.KEYCODE_DPAD_RIGHT:
                        // 焦点在分类导航栏 → 手动切换分类
                        if (rvCategory != null && rvCategory.hasFocus() && videoData != null) {
                            List<String> categories = videoData.getClassNameList();
                            if (categories != null && !categories.isEmpty()) {
                                int currentPos = categories.indexOf(currentCategory);
                                if (currentPos < categories.size() - 1) {
                                    selectCategory(currentPos + 1, categories.get(currentPos + 1));
                                } else {
                                    selectCategory(0, categories.get(0));
                                }
                                return true;
                            }
                        }
                        // 焦点在视频列表 → 手动右移一列（防止焦点跑出列表）
                        if (rvVideoList != null && rvVideoList.hasFocus()) {
                            moveVideoFocus(1, true);
                            return true;
                        }
                        break;
                    case android.view.KeyEvent.KEYCODE_BACK:
                        finish();
                        return true;
                    case android.view.KeyEvent.KEYCODE_DPAD_CENTER:
                    case android.view.KeyEvent.KEYCODE_ENTER:
                        // 分类导航栏按确认键 → 跳转到视频列表
                        if (rvCategory != null && rvCategory.hasFocus()) {
                            if (rvVideoList != null) {
                                rvVideoList.setFocusable(true);
                                rvVideoList.setFocusableInTouchMode(true);
                                rvVideoList.post(() -> {
                                    try {
                                        if (rvVideoList.getChildCount() > 0) {
                                            View firstChild = rvVideoList.getChildAt(0);
                                            if (firstChild != null) {
                                                firstChild.setFocusable(true);
                                                firstChild.requestFocus();
                                                return;
                                            }
                                        }
                                        rvVideoList.requestFocus();
                                    } catch (Exception ignore) {
                                    }
                                });
                            }
                            return true;
                        }
                        break;
                }
            }
        } catch (Exception e) {
            android.util.Log.e("MainActivity", "dispatchKeyEvent failed", e);
            return true;
        }
        return super.dispatchKeyEvent(event);
    }
}
