package com.roxcb.ios;

import android.app.Notification;
import android.os.Bundle;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public class RoxNotificationService extends NotificationListenerService {

    public static class NotifItem {
        public final String key;
        public final String pkg;
        public final String title;
        public final String text;
        public final long time;

        public NotifItem(String key, String pkg, String title, String text, long time) {
            this.key = key;
            this.pkg = pkg;
            this.title = title;
            this.text = text;
            this.time = time;
        }
    }

    public interface OnNotificationsUpdatedListener {
        void onUpdated(List<NotifItem> items);
    }

    private static RoxNotificationService instance;
    private static OnNotificationsUpdatedListener listener;
    private static final List<NotifItem> cachedItems = new CopyOnWriteArrayList<>();

    public static void setListener(OnNotificationsUpdatedListener l) {
        listener = l;
        if (instance != null) instance.refresh();
    }

    public static List<NotifItem> getCached() {
        return new ArrayList<>(cachedItems);
    }

    public static boolean isConnected() {
        return instance != null;
    }

    public static void clearAllNotifications() {
        if (instance != null) {
            try {
                instance.cancelAllNotifications();
            } catch (Exception ignored) {}
        }
    }

    @Override
    public void onListenerConnected() {
        instance = this;
        refresh();
    }

    @Override
    public void onListenerDisconnected() {
        instance = null;
    }

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        refresh();
    }

    @Override
    public void onNotificationRemoved(StatusBarNotification sbn) {
        refresh();
    }

    private void refresh() {
        try {
            StatusBarNotification[] active = getActiveNotifications();
            List<NotifItem> list = new ArrayList<>();
            if (active != null) {
                for (StatusBarNotification sbn : active) {
                    Notification n = sbn.getNotification();
                    if (n == null || n.extras == null) continue;
                    Bundle e = n.extras;
                    CharSequence titleCs = e.getCharSequence(Notification.EXTRA_TITLE);
                    CharSequence textCs = e.getCharSequence(Notification.EXTRA_TEXT);
                    String title = titleCs != null ? titleCs.toString() : "";
                    String text = textCs != null ? textCs.toString() : "";
                    if (title.isEmpty() && text.isEmpty()) continue;
                    list.add(new NotifItem(sbn.getKey(), sbn.getPackageName(), title, text, sbn.getPostTime()));
                }
            }
            cachedItems.clear();
            cachedItems.addAll(list);
            if (listener != null) listener.onUpdated(new ArrayList<>(cachedItems));
        } catch (Exception ignored) {}
    }
}
