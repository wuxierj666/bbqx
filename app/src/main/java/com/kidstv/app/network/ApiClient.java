package com.kidstv.app.network;

import android.os.Handler;
import android.os.Looper;

import com.google.gson.Gson;
import com.kidstv.app.model.VideoData;

import java.io.IOException;
import java.util.concurrent.TimeUnit;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

public class ApiClient {
    private static final String BASE_URL = "https://gh-proxy.com/https://raw.githubusercontent.com/wxrjck/etqm/main/bb.json";
    private static ApiClient instance;
    private final OkHttpClient client;
    private final Gson gson;
    private final Handler mainHandler;

    private ApiClient() {
        client = OkHttpClientFactory.getClient();
        gson = new Gson();
        mainHandler = new Handler(Looper.getMainLooper());
    }

    public static synchronized ApiClient getInstance() {
        if (instance == null) {
            instance = new ApiClient();
        }
        return instance;
    }

    public interface DataCallback {
        void onSuccess(VideoData data);
        void onError(String error);
    }

    public void loadVideoData(DataCallback callback) {
        Request request = new Request.Builder()
                .url(BASE_URL)
                .get()
                .build();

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
                        VideoData data = gson.fromJson(json, VideoData.class);
                        mainHandler.post(() -> callback.onSuccess(data));
                    } catch (Exception e) {
                        mainHandler.post(() -> callback.onError("数据解析失败: " + e.getMessage()));
                    }
                } else {
                    mainHandler.post(() -> callback.onError("请求失败: " + response.code()));
                }
            }
        });
    }
}
