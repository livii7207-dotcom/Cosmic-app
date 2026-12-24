package com.ais.vehiclediagnostics.data.crash

import com.ais.vehiclediagnostics.data.local.VaultCrypto
import android.content.Context
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Last-resort crash capture: records the most recent uncaught
 * exception (time, thread, stack trace) to SharedPreferences with a
 * synchronous commit, then chains to the previous handler so the
 * system crash behaviour is unchanged. Settings shows the record
 * (copyable) so a crash is diagnosable from a screenshot.
 * No external service; nothing leaves the device.
 */
object CrashCapture {
    private const val PREFS = "cosmic_crash"
    private const val KEY_LAST_CRASH = "last_crash"
    private const val MAX_CHARS = 12_000

    @Volatile
    private var installed = false

    fun install(context: Context) {
        if (installed) return
        installed = true
        val appContext = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                val sw = StringWriter()
                throwable.printStackTrace(PrintWriter(sw))
                val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
                    .format(Date())
                val text = buildString {
                    append("Cosmic crash ").append(stamp).append('\n')
                    append("Thread: ").append(thread.name).append('\n')
                    append(sw.toString())
                }.take(MAX_CHARS)
                // commit(), not apply(): process is about to die.
                VaultCrypto.encryptTextOrNull(text)?.let { enc ->
                    appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                        .edit().putString(KEY_LAST_CRASH, enc).commit()
                }
            } catch (_: Throwable) {
                // Never mask the original crash.
            }
            previous?.uncaughtException(thread, throwable)
        }
    }

    fun lastCrash(context: Context): String? =
        try {
            VaultCrypto.readEncryptedPref(
                context.applicationContext
                    .getSharedPreferences(PREFS, Context.MODE_PRIVATE),
                KEY_LAST_CRASH
            )
        } catch (_: Exception) {
            null
        }

    fun clear(context: Context) {
        try {
            context.applicationContext
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().remove(KEY_LAST_CRASH).apply()
        } catch (_: Exception) {
        }
    }
}
