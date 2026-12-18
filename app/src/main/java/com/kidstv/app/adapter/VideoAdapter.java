package com.kidstv.app.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.DataSource;
import com.bumptech.glide.load.engine.GlideException;
import com.bumptech.glide.request.RequestListener;
import com.bumptech.glide.request.target.Target;
import com.kidstv.app.R;
import com.kidstv.app.model.VideoItem;

import java.util.List;

public class VideoAdapter extends RecyclerView.Adapter<VideoAdapter.ViewHolder> {
    private List<VideoItem> videoList;
    private OnVideoClickListener listener;

    public interface OnVideoClickListener {
        void onVideoClick(VideoItem item);
    }

    public VideoAdapter(List<VideoItem> videoList, OnVideoClickListener listener) {
        this.videoList = videoList;
        this.listener = listener;
    }

    public void updateData(List<VideoItem> list) {
        this.videoList = list;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_video, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        VideoItem item = videoList.get(position);
        holder.tvTitle.setText(item.getTitle());
        holder.tvCount.setText(item.getVideoCount() + "个视频");

        String picUrl = item.getPicUrl();
        if (picUrl != null && !picUrl.isEmpty()) {
            String cleanUrl = cleanImageUrl(picUrl);
            android.util.Log.d("VideoAdapter", "load image: " + cleanUrl);
            Glide.with(holder.itemView.getContext())
                    .load(cleanUrl)
                    .placeholder(R.drawable.ic_launcher_foreground)
                    .error(R.drawable.ic_launcher_foreground)
                    .listener(new RequestListener<android.graphics.drawable.Drawable>() {
                        @Override
                        public boolean onLoadFailed(GlideException e, Object model, Target<android.graphics.drawable.Drawable> target, boolean isFirstResource) {
                            android.util.Log.e("VideoAdapter", "load failed: " + cleanUrl + " error=" + (e != null ? e.getMessage() : "unknown"));
                            return false;
                        }
                        @Override
                        public boolean onResourceReady(android.graphics.drawable.Drawable resource, Object model, Target<android.graphics.drawable.Drawable> target, DataSource dataSource, boolean isFirstResource) {
                            android.util.Log.d("VideoAdapter", "load success: " + cleanUrl);
                            return false;
                        }
                    })
                    .into(holder.ivCover);
        } else {
            holder.ivCover.setImageResource(R.drawable.ic_launcher_foreground);
        }

        holder.itemView.setOnClickListener(v -> {
            if (listener != null) {
                listener.onVideoClick(item);
            }
        });

        holder.llItem.setOnClickListener(v -> {
            if (listener != null) {
                listener.onVideoClick(item);
            }
        });
    }

    private String cleanImageUrl(String url) {
        if (url == null) return null;
        int jpgIndex = url.indexOf(".jpg");
        if (jpgIndex >= 0) {
            return url.substring(0, jpgIndex + 4);
        }
        int pngIndex = url.indexOf(".png");
        if (pngIndex >= 0) {
            return url.substring(0, pngIndex + 4);
        }
        return url;
    }

    @Override
    public int getItemCount() {
        return videoList == null ? 0 : videoList.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        ImageView ivCover;
        TextView tvTitle;
        TextView tvCount;
        View llItem;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            ivCover = itemView.findViewById(R.id.ivCover);
            tvTitle = itemView.findViewById(R.id.tvTitle);
            tvCount = itemView.findViewById(R.id.tvCount);
            llItem = itemView.findViewById(R.id.llItem);
        }
    }
}
