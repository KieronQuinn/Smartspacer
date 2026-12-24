package com.kieronquinn.app.smartspacer.flow;

import android.os.Bundle;

interface IFlowCallback {
    void onNext(in Bundle data);
    void onComplete();
    void onError(in String message);
}