package com.kidstv.app.model;

import java.util.List;
import java.util.Map;

public class VideoData {
    private List<String> classNameList;
    private Map<String, List<VideoItem>> VideoClassInfoList;

    public List<String> getClassNameList() {
        return classNameList;
    }

    public void setClassNameList(List<String> classNameList) {
        this.classNameList = classNameList;
    }

    public Map<String, List<VideoItem>> getVideoClassInfoList() {
        return VideoClassInfoList;
    }

    public void setVideoClassInfoList(Map<String, List<VideoItem>> videoClassInfoList) {
        VideoClassInfoList = videoClassInfoList;
    }
}
