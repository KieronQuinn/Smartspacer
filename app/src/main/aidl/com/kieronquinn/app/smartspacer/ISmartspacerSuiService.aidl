package com.kieronquinn.app.smartspacer;

import com.kieronquinn.app.smartspacer.flow.IFlowCallback;
import com.kieronquinn.app.smartspacer.flow.IFlowSubscription;

interface ISmartspacerSuiService {

    boolean ping() = 1;
    boolean isCompatible() = 2;
    void sendPrivilegedBroadcast(IBinder applicationThread, String attributionTag, in Intent intent) = 3;
    IFlowSubscription processObserver(in IFlowCallback callback) = 4;

    boolean isRoot() = 5;
    void startActivityPrivileged(in Intent intent) = 6;

    void destroy() = 16777114;

}