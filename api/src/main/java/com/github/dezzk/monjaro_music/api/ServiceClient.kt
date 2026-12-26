package com.github.dezzk.monjaro_music.api

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Handler
import android.os.IBinder
import android.os.IInterface
import android.os.Looper
import android.os.RemoteException
import android.util.Log
import androidx.annotation.MainThread

/**
 * A connection to one of Monjaro Music's services. Between [start] and [stop] it stays connected: it
 * starts Monjaro Music when it is not running, and looks for it again after it was updated, stopped
 * or installed. While there is no connection, requests are dropped.
 *
 * Only an app signed with the same key gets through (the permission in this module's manifest).
 */
@MainThread
abstract class ServiceClient<S : IInterface> internal constructor(
	context: Context,
	private val action: String,
	private val asInterface: (IBinder) -> S,
) {
	private val context = context.applicationContext
	private val main = Handler(Looper.getMainLooper())
	private val bind = Runnable { bind() }
	private var started = false
	private var service: S? = null

	/** Requests get through. The state may be a moment behind. */
	val connected: Boolean get() = service != null

	/** Called when [connected] changes. */
	var onConnectionChanged: (() -> Unit)? = null

	/** Asks a service that has just connected for its state. */
	protected abstract fun S.subscribe()

	protected abstract fun S.unsubscribe()

	/** Nothing is known about the service's state any more. */
	protected abstract fun onLost()

	fun start() {
		if (started) return
		started = true
		bind()
	}

	fun stop() {
		if (!started) return
		started = false
		main.removeCallbacks(bind)
		request { unsubscribe() }
		unbind()
	}

	protected fun request(call: S.() -> Unit) {
		val service = service ?: return
		try {
			service.call()
		} catch (e: RemoteException) {
			// Its process has just died; onServiceDisconnected follows.
			Log.w(TAG, "Monjaro Music did not get a request", e)
		}
	}

	/** Takes a report from the binder thread to the main one; it may arrive after the connection was let go. */
	protected fun onMain(receive: () -> Unit) {
		main.post { if (service != null) receive() }
	}

	private val connection = object : ServiceConnection {
		override fun onServiceConnected(name: ComponentName?, binder: IBinder) {
			service = asInterface(binder)
			request { subscribe() }
			onConnectionChanged?.invoke()
		}

		// Its process died; the system starts it again and connects.
		override fun onServiceDisconnected(name: ComponentName?) = lose()

		// It was updated or force-stopped: this connection will never come back.
		override fun onBindingDied(name: ComponentName?) {
			unbind()
			main.postDelayed(bind, RETRY_MILLIS)
		}
	}

	private fun bind() {
		val found = try {
			context.bindService(Intent(action).setPackage(MonjaroMusic.PACKAGE), connection, Context.BIND_AUTO_CREATE)
		} catch (e: SecurityException) {
			Log.w(TAG, "Monjaro Music is signed with another key", e)
			false
		}
		if (found) return
		// A binding that was turned down still has to be let go of.
		unbind()
		main.postDelayed(bind, RETRY_MILLIS)
	}

	private fun unbind() {
		context.unbindService(connection)
		lose()
	}

	private fun lose() {
		val wasConnected = connected
		service = null
		onLost()
		if (wasConnected) onConnectionChanged?.invoke()
	}

	private companion object {
		const val TAG = "MusicClient"

		/** How long to wait before looking for Monjaro Music again when it could not be reached. */
		const val RETRY_MILLIS = 3_000L
	}
}
