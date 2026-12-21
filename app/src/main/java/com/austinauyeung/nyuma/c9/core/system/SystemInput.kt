package com.austinauyeung.nyuma.c9.core.system

import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.os.IBinder
import com.austinauyeung.nyuma.c9.C9
import com.austinauyeung.nyuma.c9.core.logs.Logger

/**
 * PonyDroidOS: when C9 ships platform-signed inside the ROM it holds INJECT_EVENTS
 * itself, so it injects input straight into InputManager and never needs Shizuku.
 * On any other phone this reports false and C9 behaves exactly like upstream.
 */
object SystemInput {
    @Volatile
    private var cached: Boolean? = null

    fun available(): Boolean {
        cached?.let { return it }
        val ok = try {
            C9.getInstance().checkSelfPermission("android.permission.INJECT_EVENTS") ==
                PackageManager.PERMISSION_GRANTED
        } catch (e: Exception) {
            false
        }
        Logger.i("System input injection " + if (ok) "available (platform build)" else "not available")
        cached = ok
        return ok
    }

    @SuppressLint("PrivateApi", "DiscouragedPrivateApi")
    fun inputBinder(): IBinder? = try {
        Class.forName("android.os.ServiceManager")
            .getMethod("getService", String::class.java)
            .invoke(null, "input") as? IBinder
    } catch (e: Exception) {
        Logger.e("Failed to get input service binder", e)
        null
    }
}
