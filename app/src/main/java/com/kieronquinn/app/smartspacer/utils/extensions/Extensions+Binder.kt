package com.kieronquinn.app.smartspacer.utils.extensions

import android.os.Binder

@Synchronized
fun <T> runWithClearedIdentity(block: () -> T): T {
    val token = Binder.clearCallingIdentity()
    return block().also {
        Binder.restoreCallingIdentity(token)
    }
}