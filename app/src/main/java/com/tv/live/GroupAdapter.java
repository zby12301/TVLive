package com.tv.live;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

public class GroupAdapter extends RecyclerView.Adapter<GroupAdapter.VH> {

    public interface OnGroupFocus {
        void onFocus(int position, String group);
    }

    private final List<String> data = new ArrayList<>();
    private final OnGroupFocus listener;
    private int selected = 0;

    public GroupAdapter(OnGroupFocus listener) {
        this.listener = listener;
    }

    public void setData(List<String> list) {
        data.clear();
        if (list != null) data.addAll(list);
        selected = 0;
        notifyDataSetChanged();
    }

    public void setSelected(int index) {
        selected = index;
        notifyDataSetChanged();
    }

    @Override
    public VH onCreateViewHolder(ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_group, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(final VH h, int position) {
        final String group = data.get(position);
        h.text.setNextFocusRightId(R.id.channelGrid);
        h.text.setNextFocusLeftId(R.id.groupList);
        h.text.setText(group);
        h.text.setSelected(position == selected);
        h.text.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View v, boolean hasFocus) {
                if (hasFocus && listener != null) {
                    int p = h.getAdapterPosition();
                    if (p >= 0) listener.onFocus(p, group);
                }
            }
        });
        h.text.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                int p = h.getAdapterPosition();
                if (p >= 0 && listener != null) listener.onFocus(p, group);
            }
        });
    }

    @Override
    public int getItemCount() {
        return data.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        TextView text;

        VH(View v) {
            super(v);
            text = (TextView) v;
        }
    }
}
