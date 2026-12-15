package app.ujournal

import android.content.Context
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 2.9.6 - THE LAST TIME THE APP CLOSED UNEXPECTEDLY, WRITTEN DOWN.
 *
 * A crash report from a phone can only say "it closed". This keeps the actual reason - the lines
 * Android prints when it ends an app - in a small file, and the screen shows it on the next open
 * with a Copy button, so the reason can be sent back and fixed instead of guessed at.
 *
 * An error the page itself caught is kept in the same file, as are the last Android crashes a
 * WebView reports. The file is capped and replaced by each new problem, so it never grows.
 */
internal object CrashLog {

    private const val FILE = "last-crash.txt"
    private const val MAX = 64 * 1024

    @Volatile
    private var installed = false

    private fun file(ctx: Context) = File(ctx.filesDir, FILE)

    /** Catch every uncaught error once per process, write it down, then let Android end the app as before. */
    fun install(ctx: Context) {
        if (installed) return
        installed = true
        val app = ctx.applicationContext
        val before = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching {
                val sw = StringWriter()
                error.printStackTrace(PrintWriter(sw))
                file(app).writeText(("UJournal " + BuildConfig.VERSION_NAME + " · " + now() + "\n" + sw).take(MAX))
            }
            if (before != null) before.uncaughtException(thread, error)
            else android.os.Process.killProcess(android.os.Process.myPid())
        }
    }

    /** Add a problem the app or the page caught without closing. The newest problem stays at the top. */
    fun note(ctx: Context, where: String, message: String) {
        runCatching {
            val f = file(ctx)
            val old = if (f.isFile) f.readText() else ""
            val line = "UJournal " + BuildConfig.VERSION_NAME + " · " + now() + "\n" + where + ": " + message + "\n"
            f.writeText((line + old).take(MAX))
        }
    }

    fun read(ctx: Context): String =
        runCatching { file(ctx).takeIf { it.isFile }?.readText().orEmpty() }.getOrDefault("")

    fun clear(ctx: Context) {
        runCatching { file(ctx).delete() }
    }

    private fun now(): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
}
