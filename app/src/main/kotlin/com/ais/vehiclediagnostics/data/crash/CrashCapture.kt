package com.ais.vehiclediagnostics.data.crash

import com.ais.vehiclediagnostics.data.local.VaultCrypto
import android.content.Context
import android.util.Log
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
    private const val KEY_LAST_CRASH_FALLBACK = "last_crash_fallback"
    private const val TAG = "CosmicCrash"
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
                val prefs = appContext
                    .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                val enc = VaultCrypto.encryptTextOrNull(text)
                if (enc != null) {
                    prefs.edit()
                        .putString(KEY_LAST_CRASH, enc)
                        .remove(KEY_LAST_CRASH_FALLBACK)
                        .commit()
                } else {
                    // Keystore unavailable: the crash must still be
                    // recorded, or the next launch has nothing to
                    // show. Fallback keeps only the exception type
                    // and stack frames — no message text, which is
                    // where a VIN/token/chat fragment could ride.
                    Log.e(TAG, "Crash encrypt failed; storing fallback", throwable)
                    prefs.edit()
                        .putString(KEY_LAST_CRASH_FALLBACK, fallbackText(throwable, stamp, thread))
                        .commit()
                }
            } catch (t: Throwable) {
                // Never mask the original crash.
                Log.e(TAG, "Crash capture failed", t)
            }
            previous?.uncaughtException(thread, throwable)
        }
    }

    private fun fallbackText(throwable: Throwable, stamp: String, thread: Thread): String =
        buildString {
            append("Cosmic crash ").append(stamp).append('\n')
            append("Thread: ").append(thread.name).append('\n')
            append("(diagnostic fallback: Keystore encryption unavailable; message withheld)\n")
            var cause: Throwable? = throwable
            var depth = 0
            while (cause != null && depth < 5) {
                if (depth > 0) append("Caused by: ")
                append(cause.javaClass.name).append('\n')
                cause.stackTrace.take(40).forEach { append("    at ").append(it).append('\n') }
                cause = cause.cause
                depth++
            }
        }.take(MAX_CHARS)

    fun lastCrash(context: Context): String? =
        try {
            val prefs = context.applicationContext
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            VaultCrypto.readEncryptedPref(prefs, KEY_LAST_CRASH)
                ?: prefs.getString(KEY_LAST_CRASH_FALLBACK, null)
        } catch (e: Exception) {
            Log.e(TAG, "Reading last crash failed", e)
            null
        }

    fun clear(context: Context) {
        try {
            context.applicationContext
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().remove(KEY_LAST_CRASH)
                .remove(KEY_LAST_CRASH_FALLBACK).apply()
        } catch (e: Exception) {
            Log.e(TAG, "Clearing last crash failed", e)
        }
    }
}
