package cn.javacombat.adventure

import android.content.Context
import android.util.Log
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Lightweight offline crash recorder storing the most recent uncaught or caught
 * runtime stacktrace in SharedPreferences so device-specific issues can be copied
 * directly from the Profile screen.
 */
internal object CrashLog {
    private const val PREFS = "crash_log"
    private const val KEY_LAST = "last_trace"
    private var installed = false

    fun install(context: Context) {
        if (installed) return
        installed = true
        val appCtx = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching { record(appCtx, "UNCAUGHT [${thread.name}]", throwable) }
            previous?.uncaughtException(thread, throwable)
        }
    }

    fun record(context: Context, tag: String, t: Throwable) {
        val ts = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.ROOT).format(Date())
        val text = buildString {
            append("[$ts] $tag\n")
            append("${t.javaClass.name}: ${t.message.orEmpty()}\n")
            append(Log.getStackTraceString(t).take(6000))
        }
        runCatching {
            context.applicationContext
                .getSharedPreferences(PREFS, 0)
                .edit()
                .putString(KEY_LAST, text)
                .commit()
        }
    }

    fun read(context: Context): String =
        runCatching {
            context.applicationContext
                .getSharedPreferences(PREFS, 0)
                .getString(KEY_LAST, "")
                .orEmpty()
        }.getOrDefault("")

    fun clear(context: Context) {
        runCatching {
            context.applicationContext
                .getSharedPreferences(PREFS, 0)
                .edit()
                .remove(KEY_LAST)
                .apply()
        }
    }
}
