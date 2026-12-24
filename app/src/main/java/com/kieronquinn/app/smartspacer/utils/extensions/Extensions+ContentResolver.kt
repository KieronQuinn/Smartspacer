package com.kieronquinn.app.smartspacer.utils.extensions

import android.content.ContentResolver
import android.database.ContentObserver
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import android.os.DeadObjectException
import android.os.Handler
import android.os.Looper
import com.kieronquinn.app.smartspacer.utils.test.TestUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.onCompletion
import kotlin.coroutines.cancellation.CancellationException

fun ContentResolver.registerContentObserverSafely(
    uri: Uri,
    notifyForDescendants: Boolean,
    observer: ContentObserver
) {
    try{
        TestUtils.registerContentObserver?.invoke(uri, observer)
            ?: registerContentObserver(uri, notifyForDescendants, observer)
    }catch (e: Exception){
        //Does not exist
        e.printStackTrace()
    }
}

fun ContentResolver.unregisterContentObserverSafely(observer: ContentObserver) {
    try{
        TestUtils.unregisterContentObserver?.invoke(observer)
            ?: unregisterContentObserver(observer)
    }catch (e: Exception){
        //Does not exist
        e.printStackTrace()
    }
}

private var observerCount = 0

fun ContentResolver.observerAsFlow(uri: Uri) = callbackFlow {
    val observer = object: ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            trySend(Unit)
        }
    }
    trySend(Unit)
    registerContentObserverSafely(uri, true, observer)
    observerCount++
    awaitClose {
        observerCount--
        unregisterContentObserverSafely(observer)
    }
}.flowOn(Dispatchers.IO)

fun ContentResolver.queryAsFlow(
    uri: Uri,
    projection: Array<String>? = null,
    selection: String? = null,
    selectionArgs: Array<String>? = null,
    sortOrder: String? = null
): Flow<Cursor> {
    var client = acquireUnstableContentProviderClient(uri)
        ?: acquireContentProviderClient(uri)
        ?: return flowOf()
    return observerAsFlow(uri).mapNotNull {
        try {
            client.query(uri, projection, selection, selectionArgs, sortOrder)
        } catch (e: DeadObjectException) {
            try { client.close() } catch (_: Exception) {}
            // Re-acquire client in case provider process restarted
            client = acquireUnstableContentProviderClient(uri)
                ?: acquireContentProviderClient(uri)
                        ?: return@mapNotNull null
            try {
                client.query(uri, projection, selection, selectionArgs, sortOrder)
            } catch (_: Exception) {
                null
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
    }.onCompletion {
        try {
            client.close()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}

fun ContentResolver.querySafely(
    uri: Uri,
    projection: Array<String>? = null,
    selection: String? = null,
    selectionArgs: Array<String>? = null,
    sortOrder: String? = null
): Cursor? {
    val client = acquireUnstableContentProviderClient(uri) ?: return null
    return try {
        client.query(uri, projection, selection, selectionArgs, sortOrder).also {
            client.close()
        }
    }catch (e: Exception){
        null
    }
}

fun ContentResolver.callSafely(
    authority: String,
    method: String,
    arg: String?,
    extras: Bundle?
): Bundle? {
    val client = acquireUnstableContentProviderClient(authority) ?: run {
        return null
    }
    return try {
        client.call(method, arg, extras).also {
            client.close()
        }
    }catch (e: DeadObjectException){
        null
    }
}

fun ContentResolver.callSafely(
    uri: Uri,
    method: String,
    arg: String?,
    extras: Bundle?
): Bundle? {
    val client = acquireUnstableContentProviderClient(uri) ?: return null
    return try {
        client.call(method, arg, extras).also {
            client.close()
        }
    }catch (e: DeadObjectException){
        null
    }
}