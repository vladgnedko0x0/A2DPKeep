package com.github.meatcar.splitvoice

import android.media.AudioDeviceInfo
import android.os.Binder
import android.os.Bundle
import android.os.Process
import kotlin.system.exitProcess

class RouteService : IRouteService.Stub() {
    init {
        check(Process.myUid() == SHELL_UID) { "Shizuku must run with wireless debugging, not root." }
    }

    private val backend = AudioServiceBackend()
    private val micBoost = MicBoost()

    @Synchronized
    private fun execute(operation: (Bundle) -> Unit): Bundle {
        val identity = Binder.clearCallingIdentity()
        val result = Bundle()
        try {
            operation(result)
            result.putBoolean("ok", true)
        } catch (e: Exception) {
            result.putBoolean("ok", false)
            result.putString("message", if (e is IllegalStateException) e.message
                else "This Android version rejected the routing call (${e.javaClass.simpleName}). Send diagnostics.")
        } finally {
            Binder.restoreCallingIdentity(identity)
        }
        return result
    }

    override fun inspect(recordings: Boolean): Bundle = execute { RouteTrial.inspect(backend, it, recordings) }
    override fun route(request: Bundle): Bundle = execute {
        RouteTrial.route(backend, request, it)
        val output = Device.fromBundle(request.getBundle("outputWanted"))
        backend.separateFromCall(request.getBoolean("force") && output?.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP &&
            !it.getBoolean("outputRefused"))
    }
    override fun boost(on: Boolean): Bundle = execute { micBoost.set(on) }
    override fun destroy() {
        // Bez tego efekt zostałby w systemie po zamknięciu aplikacji.
        boost(false)
        exitProcess(0)
    }

    companion object {
        const val SHELL_UID = 2000
    }
}
