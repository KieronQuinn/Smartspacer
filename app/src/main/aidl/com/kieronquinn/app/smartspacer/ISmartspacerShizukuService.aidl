package com.kieronquinn.app.smartspacer;

import android.app.smartspace.SmartspaceConfig;
import android.app.smartspace.SmartspaceSessionId;
import com.kieronquinn.app.smartspacer.model.appshortcuts.ShortcutQueryWrapper;
import com.kieronquinn.app.smartspacer.model.appshortcuts.AppShortcutIcon;
import com.kieronquinn.app.smartspacer.flow.IFlowCallback;
import com.kieronquinn.app.smartspacer.flow.IFlowSubscription;
import android.content.pm.ParceledListSlice;
import android.content.Intent;

interface ISmartspacerShizukuService {

    boolean ping() = 1;
    boolean isRoot() = 2;
    void setSmartspaceService(in ComponentName component, int userId, boolean killSystemUi, in List<String> killPackages) = 3;
    void clearSmartspaceService(int userId, boolean killSystemUi, in List<String> killPackages) = 4;

    IFlowSubscription smartspaceSessions(in IBinder applicationThread, in Intent intent, in IFlowCallback callback) = 5;
    // Used to destroy stale sessions, so has to be separate from the Flow
    void destroySmartspaceSession(in IBinder applicationThread, in Intent intent, in SmartspaceSessionId sessionId) = 6;

    IFlowSubscription predictorSession(in String surface, in Bundle extras, in IFlowCallback listener) = 7;

    void toggleTorch() = 8;

    IFlowSubscription crashListener(in IFlowCallback listener) = 9;

    ParceledListSlice getShortcuts(in ShortcutQueryWrapper query) = 10;
    AppShortcutIcon getAppShortcutIcon(String packageName, String shortcutId) = 11;
    void startShortcut(String packageName, String shortcutId) = 12;

    String getUserName() = 13;

    IFlowSubscription taskObserver(in IFlowCallback callback) = 14;

    void grantRestrictedSettings() = 15;

    Intent resolvePendingIntent(in PendingIntent pendingIntent) = 16;

    ParceledListSlice getSavedWiFiNetworks() = 17;

    void enableBluetooth() = 18;

    IFlowSubscription processObserver(in IFlowCallback callback) = 19;

    String proxyContentProviderGetType(in Uri uri) = 20;
    String[] proxyContentProviderGetStreamTypes(in Uri uri, String mimeTypeFilter) = 21;
    ParcelFileDescriptor proxyContentProviderOpenFile(in Uri uri, String mode) = 22;

    void destroy() = 16777114;

}