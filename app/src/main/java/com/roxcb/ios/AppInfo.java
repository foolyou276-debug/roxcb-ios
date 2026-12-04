package com.roxcb.ios;

import android.graphics.drawable.Drawable;
import java.util.List;

public class AppInfo {
    public final String label;
    public final String packageName;
    public final Drawable icon;
    public final boolean isFolder;
    public final List<AppInfo> folderApps;
    public int badgeCount = 0;

    public AppInfo(String label, String packageName, Drawable icon) {
        this.label = label;
        this.packageName = packageName;
        this.icon = icon;
        this.isFolder = false;
        this.folderApps = null;
    }

    public AppInfo(String folderName, List<AppInfo> folderApps) {
        this.label = folderName;
        this.packageName = "folder:" + folderName;
        this.icon = null;
        this.isFolder = true;
        this.folderApps = folderApps;
    }
}
