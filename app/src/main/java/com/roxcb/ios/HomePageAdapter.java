package com.roxcb.ios;

import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.app.ActivityOptions;
import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.net.Uri;
import android.provider.Settings;
import android.view.HapticFeedbackConstants;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.PopupMenu;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.dynamicanimation.animation.DynamicAnimation;
import androidx.dynamicanimation.animation.SpringAnimation;
import androidx.dynamicanimation.animation.SpringForce;
import androidx.recyclerview.widget.DefaultItemAnimator;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.RecyclerView;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class HomePageAdapter extends RecyclerView.Adapter<HomePageAdapter.PageHolder> {

    public interface OnAppActionListener {
        void onFolderClicked(AppInfo folder, View anchor);
        void onEmptyLongPress();
        void onOrderChanged(List<List<AppInfo>> updatedPages);
        void onAddToFolderRequested(AppInfo app);
        void onRemoveFromFolderRequested(AppInfo app);
    }

    private final Context context;
    private final List<List<AppInfo>> pages = new ArrayList<>();
    private final OnAppActionListener listener;
    private boolean editMode = false;

    public HomePageAdapter(Context context, OnAppActionListener listener) {
        this.context = context;
        this.listener = listener;
    }

    public void setPages(List<List<AppInfo>> newPages) {
        pages.clear();
        pages.addAll(newPages);
        notifyDataSetChanged();
    }

    public void setEditMode(boolean enabled) {
        this.editMode = enabled;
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
        rv.setClipChildren(false);
        rv.setClipToPadding(false);

        DefaultItemAnimator animator = new DefaultItemAnimator();
        animator.setMoveDuration(260);
        rv.setItemAnimator(animator);

        rv.setOnLongClickListener(v -> {
            if (listener != null) listener.onEmptyLongPress();
            return true;
        });
        return new PageHolder(rv);
    }

    @Override
    public void onBindViewHolder(@NonNull PageHolder holder, int position) {
        List<AppInfo> pageItems = pages.get(position);
        GridAppAdapter adapter = new GridAppAdapter(context, pageItems, listener, editMode, false);

        ItemTouchHelper.SimpleCallback dragCb = new ItemTouchHelper.SimpleCallback(
                ItemTouchHelper.UP | ItemTouchHelper.DOWN | ItemTouchHelper.LEFT | ItemTouchHelper.RIGHT, 0) {

            private float lastDx = 0f;
            private float currentTilt = 0f;

            @Override
            public boolean isLongPressDragEnabled() {
                return editMode;
            }

            @Override
            public boolean onMove(@NonNull RecyclerView rv,
                                  @NonNull RecyclerView.ViewHolder viewHolder,
                                  @NonNull RecyclerView.ViewHolder target) {
                int from = viewHolder.getBindingAdapterPosition();
                int to = target.getBindingAdapterPosition();
                if (from == RecyclerView.NO_POSITION || to == RecyclerView.NO_POSITION) return false;

                Collections.swap(pageItems, from, to);
                adapter.notifyItemMoved(from, to);

                target.itemView.setScaleX(0.90f);
                target.itemView.setScaleY(0.90f);
                LiquidGlassHelper.springScale(target.itemView, 1.0f,
                        SpringForce.STIFFNESS_MEDIUM, SpringForce.DAMPING_RATIO_MEDIUM_BOUNCY);
                rv.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                return true;
            }

            @Override
            public void onSwiped(@NonNull RecyclerView.ViewHolder viewHolder, int direction) {}

            @Override
            public void onSelectedChanged(@Nullable RecyclerView.ViewHolder viewHolder, int actionState) {
                super.onSelectedChanged(viewHolder, actionState);
                if (actionState == ItemTouchHelper.ACTION_STATE_DRAG && viewHolder != null) {
                    lastDx = 0f;
                    currentTilt = 0f;
                    if (viewHolder instanceof GridAppAdapter.AppHolder) {
                        ((GridAppAdapter.AppHolder) viewHolder).pauseJiggle();
                    }
                    viewHolder.itemView.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                    viewHolder.itemView.setElevation(28f);
                    viewHolder.itemView.setAlpha(0.94f);
                    LiquidGlassHelper.springScale(viewHolder.itemView, 1.22f,
                            SpringForce.STIFFNESS_MEDIUM, SpringForce.DAMPING_RATIO_LOW_BOUNCY);
                }
            }

            @Override
            public void onChildDraw(@NonNull Canvas c, @NonNull RecyclerView recyclerView,
                                    @NonNull RecyclerView.ViewHolder viewHolder,
                                    float dX, float dY, int actionState, boolean isCurrentlyActive) {
                super.onChildDraw(c, recyclerView, viewHolder, dX, dY, actionState, isCurrentlyActive);
                if (actionState == ItemTouchHelper.ACTION_STATE_DRAG && isCurrentlyActive) {
                    float vx = dX - lastDx;
                    lastDx = dX;
                    float targetTilt = Math.max(-11f, Math.min(11f, vx * 0.65f));
                    currentTilt += (targetTilt - currentTilt) * 0.25f;
                    viewHolder.itemView.setRotation(currentTilt);
                }
            }

            @Override
            public void clearView(@NonNull RecyclerView rv, @NonNull RecyclerView.ViewHolder viewHolder) {
                super.clearView(rv, viewHolder);
                viewHolder.itemView.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                viewHolder.itemView.setElevation(0f);
                viewHolder.itemView.setAlpha(1.0f);

                SpringAnimation rotAnim = new SpringAnimation(
                        viewHolder.itemView, DynamicAnimation.ROTATION, 0f);
                rotAnim.getSpring()
                        .setStiffness(SpringForce.STIFFNESS_MEDIUM)
                        .setDampingRatio(SpringForce.DAMPING_RATIO_MEDIUM_BOUNCY);
                rotAnim.start();

                viewHolder.itemView.setScaleX(0.91f);
                viewHolder.itemView.setScaleY(0.91f);
                LiquidGlassHelper.springScale(viewHolder.itemView, 1.0f,
                        SpringForce.STIFFNESS_LOW, SpringForce.DAMPING_RATIO_MEDIUM_BOUNCY);

                if (viewHolder instanceof GridAppAdapter.AppHolder && editMode) {
                    ((GridAppAdapter.AppHolder) viewHolder).startJiggle();
                }
                if (listener != null) listener.onOrderChanged(pages);
            }
        };

        if (holder.touchHelper != null) {
            holder.touchHelper.attachToRecyclerView(null);
        }
        holder.touchHelper = new ItemTouchHelper(dragCb);
        holder.touchHelper.attachToRecyclerView(holder.recyclerView);
        adapter.setTouchHelper(holder.touchHelper);
        holder.recyclerView.setAdapter(adapter);
    }

    @Override
    public int getItemCount() {
        return pages.size();
    }

    static class PageHolder extends RecyclerView.ViewHolder {
        final RecyclerView recyclerView;
        ItemTouchHelper touchHelper;
        PageHolder(RecyclerView rv) {
            super(rv);
            this.recyclerView = rv;
        }
    }

    public static class GridAppAdapter extends RecyclerView.Adapter<GridAppAdapter.AppHolder> {
        private final Context context;
        private final List<AppInfo> items;
        private final OnAppActionListener listener;
        private final boolean editMode;
        private final boolean inFolder;
        private ItemTouchHelper touchHelper;

        public GridAppAdapter(Context context, List<AppInfo> items, OnAppActionListener listener) {
            this(context, items, listener, false, false);
        }

        public GridAppAdapter(Context context, List<AppInfo> items, OnAppActionListener listener,
                              boolean editMode, boolean inFolder) {
            this.context = context;
            this.items = items;
            this.listener = listener;
            this.editMode = editMode;
            this.inFolder = inFolder;
        }

        public void setTouchHelper(ItemTouchHelper helper) {
            this.touchHelper = helper;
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

            h.pauseJiggle();
            if (editMode) {
                h.startJiggle();
                h.itemView.setOnTouchListener((v, ev) -> {
                    if (ev.getAction() == MotionEvent.ACTION_DOWN && touchHelper != null) {
                        touchHelper.startDrag(h);
                    }
                    return false;
                });
            } else {
                LiquidGlassHelper.attachSquish(h.itemView);
            }

            if (app.isFolder) {
                h.icon.setImageDrawable(null);
                h.icon.setBackground(LiquidGlassHelper.createFolderPreviewDrawable(context, app.folderApps));
                h.folderGlyph.setVisibility(View.GONE);
                h.badge.setVisibility(View.GONE);
                h.itemView.setOnClickListener(v -> {
                    if (!editMode && listener != null) listener.onFolderClicked(app, v);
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
                    if (editMode) return;
                    Intent launch = context.getPackageManager().getLaunchIntentForPackage(app.packageName);
                    if (launch != null) {
                        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                        ActivityOptions opts = ActivityOptions.makeScaleUpAnimation(
                                v, 0, 0, v.getWidth(), v.getHeight());
                        context.startActivity(launch, opts.toBundle());
                    }
                });

                h.itemView.setOnLongClickListener(v -> {
                    if (editMode) return false;
                    PopupMenu menu = new PopupMenu(context, v);
                    if (inFolder) {
                        menu.getMenu().add(0, 5, 0, "Remove from Folder");
                    } else {
                        menu.getMenu().add(0, 1, 0, "Move Apps (Edit Mode)");
                        menu.getMenu().add(0, 4, 1, "Add to Folder...");
                    }
                    menu.getMenu().add(0, 2, 2, "App Info");
                    menu.getMenu().add(0, 3, 3, "Uninstall");
                    menu.setOnMenuItemClickListener(mi -> {
                        if (mi.getItemId() == 1 && listener != null) {
                            listener.onEmptyLongPress();
                            return true;
                        } else if (mi.getItemId() == 4 && listener != null) {
                            listener.onAddToFolderRequested(app);
                            return true;
                        } else if (mi.getItemId() == 5 && listener != null) {
                            listener.onRemoveFromFolderRequested(app);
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
            ObjectAnimator jiggleAnim;

            AppHolder(@NonNull View itemView) {
                super(itemView);
                icon = itemView.findViewById(R.id.appIcon);
                label = itemView.findViewById(R.id.appLabel);
                badge = itemView.findViewById(R.id.appBadge);
                folderGlyph = itemView.findViewById(R.id.folderGlyph);
            }

            void startJiggle() {
                pauseJiggle();
                jiggleAnim = ObjectAnimator.ofFloat(itemView, "rotation", -2.2f, 2.2f);
                jiggleAnim.setDuration(145);
                jiggleAnim.setRepeatMode(ValueAnimator.REVERSE);
                jiggleAnim.setRepeatCount(ValueAnimator.INFINITE);
                jiggleAnim.start();
            }

            void pauseJiggle() {
                if (jiggleAnim != null) {
                    jiggleAnim.cancel();
                    jiggleAnim = null;
                }
                itemView.setRotation(0f);
            }
        }
    }
}
