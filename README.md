# 宝宝趣学 (bbqx)

一款面向儿童的视频聚合播放器，同时适配 **Android TV 遥控器** 与 **手机/平板触屏**，横屏沉浸式界面。

> 本项目仅用于学习与技术交流，所有视频内容均来自哔哩哔哩（Bilibili）公开接口，本应用不存储、不转码、不分发任何视频文件。

## 功能特性

- **双端适配**：电视遥控器方向键 + OK 键全手动焦点控制，手机端触屏操作
- **分类浏览**：从远程 JSON 配置加载分类与视频列表，支持多分类横向导航
- **视频解析**：通过 B 站公开接口获取分集列表与播放地址，三级码率回退（qn 64 / 32 / 16）
- **多线路容错**：自动切换 `backup_url` 备用地址，失败自动重试
- **选集面板**：横滑选集，自动定位当前集；播放结束自动连播下一集
- **观看记录**：记住看到第几集，下次进入自动续播，最多保留 20 条
- **全屏沉浸**：隐藏状态栏与导航栏，适配 Android 5.0 及老旧电视盒子
- **可爱风弹窗**：退出确认、观看记录等弹窗均为圆角童趣样式

## 兼容性

| 项目 | 说明 |
| --- | --- |
| 最低版本 | Android 5.0 (API 21) |
| 目标版本 | Android 14 (API 34) |
| 屏幕方向 | 强制横屏 |
| 设备类型 | Android TV / 电视盒子 / 手机 / 平板 |

## 技术栈

- **播放器**：ExoPlayer 2.18.7（`ProgressiveMediaSource` + `HlsMediaSource`）
- **网络**：OkHttp 4.11 + `extension-okhttp`（自定义 `OkHttpDataSource` 携带 Referer / Origin）
- **JSON**：Gson 2.10
- **图片**：Glide 4.15（OkHttp 集成）
- **UI**：AppCompat + Material + RecyclerView + 自定义焦点状态 drawable

## 项目结构

```
app/src/main/java/com/kidstv/app/
├── MainActivity.java          # 主页：分类导航、视频网格、观看记录、退出弹窗
├── PlayerActivity.java        # 播放页：分集列表、播放地址回退、观看记录写入
├── adapter/                   # 分类 / 视频 / 选集 / 观看记录 适配器
├── data/WatchHistoryManager   # SharedPreferences + Gson 观看记录持久化
├── model/                     # VideoData / VideoItem 数据模型
└── network/
    ├── ApiClient.java         # 分类与视频列表数据源
    ├── BiliBiliParser.java    # 分集列表与播放地址解析
    ├── OkHttpClientFactory    # 全局 OkHttp 单例
    └── SslCompat.java         # 低版本 TLS 兼容
```

## 数据源

视频分类与列表来自远程 JSON 配置，结构如下：

```json
{
  "classNameList": ["同步课堂", "幼儿专区"],
  "VideoClassInfoList": {
    "同步课堂": [
      { "title": "语文一年级上册", "picUrl": "https://...", "videoCount": 113, "bvid": "BV1X54y1y74c" }
    ]
  }
}
```

修改 [ApiClient.java](app/src/main/java/com/kidstv/app/network/ApiClient.java) 中的 `BASE_URL` 即可接入自己的配置。

## 构建

环境要求：**JDK 17**、**Android SDK Platform 34**、**Build-Tools 34.0.0**

```bash
git clone https://github.com/<your-name>/bbqx.git
cd bbqx

# 指定 SDK 路径（或配置 ANDROID_HOME 环境变量）
echo "sdk.dir=/path/to/android-sdk" > local.properties

# 构建 Debug 包
./gradlew assembleDebug -x lint

# 产物：app/build/outputs/apk/debug/app-debug.apk
```

安装到电视/手机：

```bash
adb connect <设备IP>:5555
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## 下载安装包

前往 [Releases](../../releases) 页面下载最新 APK。

## 免责声明

1. 本项目仅供 **个人学习、技术研究与交流** 使用，不得用于任何商业用途。
2. 所有视频内容版权归 **哔哩哔哩** 及 **原始内容创作者** 所有，本应用仅做播放地址的转发与呈现。
3. 本项目不提供、不存储、不缓存任何视频文件，接口失效或内容变更与本项目无关。
4. 因使用本项目产生的任何法律责任由使用者自行承担。

## 开源协议

[MIT](LICENSE) © 2026 bbqx
