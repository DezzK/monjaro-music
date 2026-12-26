package com.github.dezzk.monjaro_music.app.remote

import android.os.IInterface
import android.os.RemoteCallbackList
import android.os.RemoteException
import android.util.Log
import com.github.dezzk.monjaro_music.files.Moirai

// What the services for other apps do the same way.

// Not "broadcast": Android 10 has a method of that name, and the compiler would pick it over this one.
internal fun <L : IInterface> RemoteCallbackList<L>.sendToAll(send: (L) -> Unit) {
	repeat(beginBroadcast()) { getBroadcastItem(it).trySend(send) }
	finishBroadcast()
}

internal fun <L : IInterface> L.trySend(send: (L) -> Unit) {
	try {
		send(this)
	} catch (e: RemoteException) {
		// Its process has just died; RemoteCallbackList drops it by itself.
		Log.w("RemoteClients", "A client did not get the state", e)
	}
}

internal fun onMain(action: () -> Unit) {
	Moirai.MAIN.post(action)
}
