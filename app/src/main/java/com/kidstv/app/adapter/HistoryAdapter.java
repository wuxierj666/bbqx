package com.kidstv.app.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.kidstv.app.R;
import com.kidstv.app.data.WatchHistoryManager;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class HistoryAdapter extends RecyclerView.Adapter<HistoryAdapter.ViewHolder> {
    private List<WatchHistoryManager.WatchHistoryItem> items;
    private OnHistoryClickListener listener;

    public interface OnHistoryClickListener {
        void onHistoryClick(WatchHistoryManager.WatchHistoryItem item);
    }

    public HistoryAdapter(List<WatchHistoryManager.WatchHistoryItem> items, OnHistoryClickListener listener) {
        this.items = items;
        this.listener = listener;
    }

    public void updateData(List<WatchHistoryManager.WatchHistoryItem> items) {
        this.items = items;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_history, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        WatchHistoryManager.WatchHistoryItem item = items.get(position);
        holder.tvTitle.setText(item.title);

        SimpleDateFormat sdf = new SimpleDateFormat("MM-dd HH:mm", Locale.getDefault());
        holder.tvTime.setText(sdf.format(new Date(item.timestamp)));

        Glide.with(holder.itemView.getContext())
                .load(item.cover)
                .placeholder(R.drawable.bg_title_pill)
                .centerCrop()
                .into(holder.ivCover);

        holder.itemView.setOnClickListener(v -> {
            if (listener != null) {
                listener.onHistoryClick(item);
            }
        });
    }

    @Override
    public int getItemCount() {
        return items == null ? 0 : items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        ImageView ivCover;
        TextView tvTitle;
        TextView tvTime;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            ivCover = itemView.findViewById(R.id.ivCover);
            tvTitle = itemView.findViewById(R.id.tvTitle);
            tvTime = itemView.findViewById(R.id.tvTime);
        }
    }
}
