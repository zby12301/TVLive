package com.tv.live;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

public class ChannelAdapter extends RecyclerView.Adapter<ChannelAdapter.VH> {

    public interface OnChannelClick {
        void onClick(int position, Channel channel);
    }

    private final List<Channel> data = new ArrayList<>();
    private final OnChannelClick click;

    public ChannelAdapter(OnChannelClick click) {
        this.click = click;
        setHasStableIds(false);
    }

    public void setData(List<Channel> list) {
        data.clear();
        if (list != null) data.addAll(list);
        notifyDataSetChanged();
    }

    public Channel get(int position) {
        return data.get(position);
    }

    public int size() {
        return data.size();
    }

    @Override
    public VH onCreateViewHolder(ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_channel, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(final VH h, int position) {
        final Channel ch = data.get(position);
        h.itemView.setNextFocusLeftId(R.id.groupList);
        h.itemView.setNextFocusRightId(R.id.channelGrid);
        h.name.setText(ch.name);
        String initial = ch.name.isEmpty() ? "?" : ch.name.substring(0, 1);
        h.initial.setText(initial);
        h.initial.setVisibility(ch.logo.isEmpty() ? View.VISIBLE : View.INVISIBLE);
        if (ch.logo.isEmpty()) {
            h.logo.setTag(null);
            h.logo.setImageDrawable(null);
        } else {
            LogoLoader.load(h.logo, ch.logo);
        }
        h.itemView.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (click != null) click.onClick(h.getAdapterPosition(), ch);
            }
        });
    }

    @Override
    public int getItemCount() {
        return data.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        TextView name;
        TextView initial;
        ImageView logo;

        VH(View v) {
            super(v);
            name = v.findViewById(R.id.name);
            initial = v.findViewById(R.id.initial);
            logo = v.findViewById(R.id.logo);
            v.setOnFocusChangeListener(new View.OnFocusChangeListener() {
                @Override
                public void onFocusChange(View view, boolean hasFocus) {
                    float s = hasFocus ? 1.07f : 1f;
                    view.animate().scaleX(s).scaleY(s).setDuration(120).start();
                    if (android.os.Build.VERSION.SDK_INT >= 21) {
                        view.setElevation(hasFocus ? 10f : 0f);
                    }
                }
            });
        }
    }
}
