package com.kidstv.app.network;

import android.os.Handler;
import android.os.Looper;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

public class BiliBiliParser {
    private static final String BILI_API = "https://api.bilibili.com/x/web-interface/view?bvid=";
    private static final String PLAY_API = "https://api.bilibili.com/x/player/playurl?bvid=%s&cid=%d&qn=64&fnver=0&fnval=0";
    private static final String PLAY_API_FLV = "https://api.bilibili.com/x/player/playurl?bvid=%s&cid=%d&qn=32&fnver=0&fnval=0";
    private static final String PLAY_API_LOW = "https://api.bilibili.com/x/player/playurl?bvid=%s&cid=%d&qn=16&fnver=0&fnval=0";
    private static final String[] BILI_HEADERS = {
            "User-Agent: Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36",
            "Referer: https://www.bilibili.com/",
            "Origin: https://www.bilibili.com",
            "Accept: application/json, text/plain, */*",
            "Accept-Language: zh-CN,zh;q=0.9"
    };
    private final OkHttpClient client;
    private final Handler mainHandler;

    public BiliBiliParser() {
        client = OkHttpClientFactory.getClient();
        mainHandler = new Handler(Looper.getMainLooper());
    }

    public interface VideoInfoCallback {
        void onSuccess(String videoUrl, String title);
        void onError(String error);
    }

    public interface VideoUrlListCallback {
        void onSuccess(List<String> urlList, String title);
        void onError(String error);
    }

    public static class VideoPage {
        public String cid;
        public String part;
        public int page;

        public VideoPage(String cid, String part, int page) {
            this.cid = cid;
            this.part = part;
            this.page = page;
        }
    }

    public interface PageListCallback {
        void onSuccess(List<VideoPage> pages);
        void onError(String error);
    }

    /** 获取视频的所有分集列表 */
    public void getVideoPages(String bvid, PageListCallback callback) {
        Request.Builder builder = new Request.Builder()
                .url(BILI_API + bvid)
                .get();
        for (String header : BILI_HEADERS) {
            String[] parts = header.split(": ", 2);
            builder.addHeader(parts[0], parts[1]);
        }
        Request request = builder.build();

        client.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                mainHandler.post(() -> callback.onError(e.getMessage()));
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                if (response.isSuccessful() && response.body() != null) {
                    String json = response.body().string();
                    try {
                        JsonObject root = JsonParser.parseString(json).getAsJsonObject();
                        int code = root.get("code").getAsInt();
                        if (code == 0) {
                            JsonObject data = root.getAsJsonObject("data");
                            JsonArray pages = data.getAsJsonArray("pages");
                            List<VideoPage> pageList = new ArrayList<>();
                            for (int i = 0; i < pages.size(); i++) {
                                JsonObject page = pages.get(i).getAsJsonObject();
                                VideoPage vp = new VideoPage(
                                        page.get("cid").getAsString(),
                                        page.get("part").getAsString(),
                                        page.get("page").getAsInt()
                                );
                                pageList.add(vp);
                            }
                            mainHandler.post(() -> callback.onSuccess(pageList));
                        } else {
                            String msg = root.has("message") ? root.get("message").getAsString() : "未知错误";
                            mainHandler.post(() -> callback.onError(msg));
                        }
                    } catch (Exception e) {
                        mainHandler.post(() -> callback.onError("解析失败: " + e.getMessage()));
                    }
                } else {
                    mainHandler.post(() -> callback.onError("请求失败: " + response.code()));
                }
            }
        });
    }

    /** 获取指定分集的播放地址（兼容旧调用，只返回第一个 URL） */
    public void getPlayUrl(String bvid, long cid, VideoInfoCallback callback) {
        getPlayUrlList(bvid, cid, new VideoUrlListCallback() {
            @Override
            public void onSuccess(List<String> urlList, String title) {
                if (urlList != null && !urlList.isEmpty()) {
                    callback.onSuccess(urlList.get(0), title);
                } else {
                    callback.onError("未找到视频地址");
                }
            }

            @Override
            public void onError(String error) {
                callback.onError(error);
            }
        });
    }

    /** 获取指定分集的所有备用播放地址列表 */
    public void getPlayUrlList(String bvid, long cid, VideoUrlListCallback callback) {
        requestPlayUrlList(PLAY_API, bvid, cid, new VideoUrlListCallback() {
            @Override
            public void onSuccess(List<String> urlList, String title) {
                callback.onSuccess(urlList, title);
            }

            @Override
            public void onError(String error) {
                requestPlayUrlList(PLAY_API_FLV, bvid, cid, new VideoUrlListCallback() {
                    @Override
                    public void onSuccess(List<String> urlList, String title) {
                        callback.onSuccess(urlList, title);
                    }

                    @Override
                    public void onError(String error2) {
                        requestPlayUrlList(PLAY_API_LOW, bvid, cid, callback);
                    }
                });
            }
        });
    }

    private void requestPlayUrlList(String apiFormat, String bvid, long cid, VideoUrlListCallback callback) {
        String url = String.format(apiFormat, bvid, cid);
        Request.Builder builder = new Request.Builder()
                .url(url)
                .get();
        for (String header : BILI_HEADERS) {
            String[] parts = header.split(": ", 2);
            builder.addHeader(parts[0], parts[1]);
        }
        Request request = builder.build();

        client.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                mainHandler.post(() -> callback.onError(e.getMessage()));
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                if (response.isSuccessful() && response.body() != null) {
                    String json = response.body().string();
                    try {
                        JsonObject root = JsonParser.parseString(json).getAsJsonObject();
                        int code = root.get("code").getAsInt();
                        if (code == 0) {
                            JsonObject data = root.getAsJsonObject("data");
                            List<String> urlList = new ArrayList<>();
                            JsonArray durl = data.getAsJsonArray("durl");
                            if (durl != null && durl.size() > 0) {
                                for (int i = 0; i < durl.size(); i++) {
                                    JsonObject d = durl.get(i).getAsJsonObject();
                                    if (d.has("url")) {
                                        String u = d.get("url").getAsString();
                                        if (u != null && !u.isEmpty()) {
                                            urlList.add(u);
                                        }
                                    }
                                    if (d.has("backup_url")) {
                                        JsonArray backups = d.getAsJsonArray("backup_url");
                                        if (backups != null) {
                                            for (int j = 0; j < backups.size(); j++) {
                                                String bu = backups.get(j).getAsString();
                                                if (bu != null && !bu.isEmpty()) {
                                                    urlList.add(bu);
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            if (!urlList.isEmpty()) {
                                mainHandler.post(() -> callback.onSuccess(urlList, ""));
                            } else {
                                mainHandler.post(() -> callback.onError("未找到视频地址"));
                            }
                        } else {
                            String msg = root.has("message") ? root.get("message").getAsString() : "未知错误";
                            mainHandler.post(() -> callback.onError(msg));
                        }
                    } catch (Exception e) {
                        mainHandler.post(() -> callback.onError("解析失败: " + e.getMessage()));
                    }
                } else {
                    mainHandler.post(() -> callback.onError("请求失败: " + response.code()));
                }
            }
        });
    }

    /** 获取第一个分集的播放地址（兼容旧调用） */
    public void getFirstVideoUrl(String bvid, VideoInfoCallback callback) {
        getVideoPages(bvid, new PageListCallback() {
            @Override
            public void onSuccess(List<VideoPage> pages) {
                if (pages != null && pages.size() > 0) {
                    long cid = Long.parseLong(pages.get(0).cid);
                    String title = pages.get(0).part;
                    getPlayUrl(bvid, cid, new VideoInfoCallback() {
                        @Override
                        public void onSuccess(String videoUrl, String t) {
                            callback.onSuccess(videoUrl, title);
                        }

                        @Override
                        public void onError(String error) {
                            callback.onError(error);
                        }
                    });
                } else {
                    callback.onError("视频列表为空");
                }
            }

            @Override
            public void onError(String error) {
                callback.onError(error);
            }
        });
    }
}
