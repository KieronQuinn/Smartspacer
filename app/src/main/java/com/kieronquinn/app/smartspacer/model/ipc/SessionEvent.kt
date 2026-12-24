package com.kieronquinn.app.smartspacer.model.ipc

import android.content.pm.ParceledListSlice
import android.os.Parcelable

abstract class SessionEvent<T: Parcelable, S: Enum<*>>(
    open val surface: S,
    protected open val items: ParceledListSlice<T>
): Parcelable