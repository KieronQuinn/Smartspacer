package com.kieronquinn.app.smartspacer.utils.extensions

import android.os.Bundle
import android.os.IBinder
import android.os.Parcelable
import androidx.lifecycle.LiveData
import androidx.lifecycle.Observer
import com.kieronquinn.app.smartspacer.flow.IFlowCallback
import com.kieronquinn.app.smartspacer.flow.IFlowSubscription
import com.kieronquinn.app.smartspacer.sdk.utils.getParcelableCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.dropWhile
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

suspend fun <T> Flow<T?>.firstNotNull(): T {
    return first { it != null }!!
}

suspend inline fun <reified R> Flow<Any>.firstOfInstance(): R {
    return first { it is R } as R
}

fun <T> LiveData<T>.asFlow(): Flow<T> = callbackFlow {
    val observer = Observer<T> { value -> trySend(value) }
    observeForever(observer)
    awaitClose {
        removeObserver(observer)
    }
}.flowOn(Dispatchers.Main.immediate)

fun <T> Flow<T>.dropFirstUnless(shouldKeep: (T) -> Boolean): Flow<T> {
    var hasInitialised = false
    return dropWhile {
        if(shouldKeep(it)) return@dropWhile false
        !hasInitialised.also {
            hasInitialised = true
        }
    }
}

fun Flow<Boolean>.invertIf(shouldInvert: Boolean): Flow<Boolean> {
    return if(shouldInvert) {
        map { !it }
    }else this
}

/* IPC */
const val KEY_IPC_RESULT = "result"

fun <T : Parcelable> Flow<T?>.connectToIpc(
    callback: IFlowCallback,
    scope: CoroutineScope
): IFlowSubscription {
    val job = scope.launch {
        try {
            collect { value ->
                val bundle = Bundle().apply {
                    putParcelable(KEY_IPC_RESULT, value)
                }
                callback.onNext(bundle)
            }
            try {
                callback.onComplete()
            } catch (e: Exception) {
                // Connection died before complete
            }
        } catch (e: Exception) {
            if (e is android.os.RemoteException) return@launch
            try {
                callback.onError(e.message ?: e.toString())
            } catch (e: Exception) {
                // Failed to deliver error
            }
        }
    }
    val deathRecipient = IBinder.DeathRecipient { job.cancel() }
    try {
        callback.asBinder().linkToDeath(deathRecipient, 0)
    } catch (e: Exception) {
        job.cancel()
    }
    job.invokeOnCompletion {
        try {
            callback.asBinder().unlinkToDeath(deathRecipient, 0)
        } catch (e: Exception) {
            // Already unlinked or dead
        }
    }
    return object : IFlowSubscription.Stub() {
        override fun unsubscribe() {
            job.cancel()
        }
    }
}

inline fun <reified T: Parcelable> ipcCallbackFlow(
    default: T? = null,
    crossinline register: (IFlowCallback) -> IFlowSubscription
): Flow<T> = callbackFlow {
    val callback = object : IFlowCallback.Stub() {
        override fun onNext(data: Bundle) {
            data.classLoader = T::class.java.classLoader
            (data.getParcelableCompat(KEY_IPC_RESULT, T::class.java) ?: default)
                ?.let { trySend(it) }
        }
        override fun onComplete() {
            close()
        }
        override fun onError(message: String) {
            close(RuntimeException(message))
        }
    }
    val subscription = try {
        register(callback)
    } catch (e: Exception) {
        close(e)
        return@callbackFlow
    }
    awaitClose {
        try {
            subscription.unsubscribe()
        } catch (e: Exception) {
            // Remote process already dead
        }
    }
}