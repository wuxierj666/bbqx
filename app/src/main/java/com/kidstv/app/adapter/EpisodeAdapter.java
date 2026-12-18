package com.kidstv.app.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.kidstv.app.R;
import com.kidstv.app.network.BiliBiliParser;

import java.util.List;

public class EpisodeAdapter extends RecyclerView.Adapter<EpisodeAdapter.VH> {
    public interface OnEpisodeClickListener {
        void onEpisodeClick(int position, BiliBiliParser.VideoPage page);
    }

    private final List<BiliBiliParser.VideoPage> pages;
    private final OnEpisodeClickListener listener;
    private int selectedPosition = 0;

    public EpisodeAdapter(List<BiliBiliParser.VideoPage> pages, OnEpisodeClickListener listener) {
        this.pages = pages;
        this.listener = listener;
    }

    public void setSelectedPosition(int position) {
        int old = selectedPosition;
        selectedPosition = position;
        if (old >= 0 && old < pages.size()) {
            notifyItemChanged(old);
        }
        if (position >= 0 && position < pages.size()) {
            notifyItemChanged(position);
        }
    }

    public int getSelectedPosition() {
        return selectedPosition;
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_episode, parent, false);
        return new VH(view);
    }

    @Override
    public void onBindViewHolder(@NonNull VH holder, int position) {
        BiliBiliParser.VideoPage page = pages.get(position);
        holder.tv.setText(String.valueOf(page.page));
        holder.itemView.setSelected(position == selectedPosition);
        holder.itemView.setFocusableInTouchMode(false);
        holder.itemView.setOnClickListener(v -> {
            if (listener != null) {
                listener.onEpisodeClick(position, page);
            }
        });
    }

    @Override
    public int getItemCount() {
        return pages == null ? 0 : pages.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        TextView tv;
        VH(@NonNull View itemView) {
            super(itemView);
            tv = itemView.findViewById(R.id.tvEpisode);
        }
    }
}
