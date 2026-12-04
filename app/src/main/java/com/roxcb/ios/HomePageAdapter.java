package com.roxcb.ios;

import android.app.ActivityOptions;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.provider.Settings;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.PopupMenu;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import java.util.ArrayList;
import java.util.List;

public class HomePageAdapter extends RecyclerView.Adapter<HomePageAdapter.PageHolder> {

    public interface OnAppActionListener {
        void onFolderClicked(AppInfo folder, View anchor);
        void onEmptyLongPress();
    }

    private final Context context;
    private final List<List<AppInfo>> pages = new ArrayList<>();
    private final OnAppActionListener listener;

    public HomePageAdapter(Context context, OnAppActionListener listener) {
        this.context = context;
        this.listener = listener;
    }

    public void setPages(List<List<AppInfo>> newPages) {
        pages.clear();
        pages.addAll(newPages);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public PageHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        RecyclerView rv = new RecyclerView(context);
        rv.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        rv.setLayoutManager(new GridLayoutManager(context, 5));
        rv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        rv.setOnLongClickListener(v -> {
            listener.onEmptyLongPress();
            return true;
        });
        return new PageHolder(rv);
    }

    @Override
    public void onBindViewHolder(@NonNull PageHolder holder, int position) {
        GridAppAdapter adapter = new GridAppAdapter(context, pages.get(position), listener);
        holder.recyclerView.setAdapter(adapter);
    }

    @Override
    public int getItemCount() {
        return pages.size();
    }

    static class PageHolder extends RecyclerView.ViewHolder {
        final RecyclerView recyclerView;
        PageHolder(RecyclerView rv) {
            super(rv);
            this.recyclerView = rv;
        }
    }

    public static class GridAppAdapter extends RecyclerView.Adapter<GridAppAdapter.AppHolder> {
        private final Context context;
        private final List<AppInfo> items;
        private final OnAppActionListener listener;

        public GridAppAdapter(Context context, List<AppInfo> items, OnAppActionListener listener) {
            this.context = context;
            this.items = new ArrayList<>(items);
            this.listener = listener;
        }

        public void updateItems(List<AppInfo> newItems) {
            items.clear();
            items.addAll(newItems);
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public AppHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(context).inflate(R.layout.item_app, parent, false);
            return new AppHolder(v);
        }

        @Override
        public void onBindViewHolder(@NonNull AppHolder h, int position) {
            AppInfo app = items.get(position);
            h.label.setText(app.label);
            LiquidGlassHelper.applySquircleClip(h.icon, 14f);
            LiquidGlassHelper.applySquircleClip(h.badge, 10f);
            LiquidGlassHelper.attachSquish(h.itemView);

            if (app.isFolder) {
                h.icon.setImageDrawable(null);
                h.icon.setBackground(LiquidGlassHelper.createPrismaticGlassDrawable(
                        context, 14f, Color.argb(105, 255, 255, 255)));
                h.folderGlyph.setVisibility(View.VISIBLE);
                h.badge.setVisibility(View.GONE);
                h.itemView.setOnClickListener(v -> {
                    if (listener != null) listener.onFolderClicked(app, v);
                });
                h.itemView.setOnLongClickListener(v -> {
                    if (listener != null) listener.onEmptyLongPress();
                    return true;
                });
            } else {
                h.folderGlyph.setVisibility(View.GONE);
                h.icon.setBackground(null);
                h.icon.setImageDrawable(app.icon);

                if (app.badgeCount > 0) {
                    h.badge.setVisibility(View.VISIBLE);
                    h.badge.setText(String.valueOf(app.badgeCount));
                } else {
                    h.badge.setVisibility(View.GONE);
                }

                h.itemView.setOnClickListener(v -> {
                    Intent launch = context.getPackageManager().getLaunchIntentForPackage(app.packageName);
                    if (launch != null) {
                        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                        ActivityOptions opts = ActivityOptions.makeScaleUpAnimation(
                                v, 0, 0, v.getWidth(), v.getHeight());
                        context.startActivity(launch, opts.toBundle());
                    }
                });

                h.itemView.setOnLongClickListener(v -> {
                    PopupMenu menu = new PopupMenu(context, v);
                    menu.getMenu().add(0, 1, 0, "Edit Home Screen");
                    menu.getMenu().add(0, 2, 1, "App Info");
                    menu.getMenu().add(0, 3, 2, "Uninstall");
                    menu.setOnMenuItemClickListener(mi -> {
                        if (mi.getItemId() == 1 && listener != null) {
                            listener.onEmptyLongPress();
                            return true;
                        } else if (mi.getItemId() == 2) {
                            Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
                            i.setData(Uri.parse("package:" + app.packageName));
                            context.startActivity(i);
                            return true;
                        } else if (mi.getItemId() == 3) {
                            Intent i = new Intent(Intent.ACTION_DELETE);
                            i.setData(Uri.parse("package:" + app.packageName));
                            context.startActivity(i);
                            return true;
                        }
                        return false;
                    });
                    menu.show();
                    return true;
                });
            }
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        static class AppHolder extends RecyclerView.ViewHolder {
            final ImageView icon;
            final TextView label;
            final TextView badge;
            final TextView folderGlyph;
            AppHolder(@NonNull View itemView) {
                super(itemView);
                icon = itemView.findViewById(R.id.appIcon);
                label = itemView.findViewById(R.id.appLabel);
                badge = itemView.findViewById(R.id.appBadge);
                folderGlyph = itemView.findViewById(R.id.folderGlyph);
            }
        }
    }
}
