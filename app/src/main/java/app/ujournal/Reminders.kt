package app.ujournal

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Build
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * 2.9.9 - REMINDERS FOR EVENTS AND BIRTHDAYS.
 *
 * A plan is already in the journal's own files, so a reminder is a local alarm on the phone and
 * nothing else: no server, no account, no push. Events remind at their own time - or at 9:00 on the
 * first day when they are all day - and a birthday reminds at 9:00 every year on its day, and sets
 * the next year's as soon as one arrives.
 *
 * Both kinds have a switch of their own, kept in shared preferences. Turning one off cancels only
 * that kind's alarms; the plans stay exactly as they are. Every change to the plans calls
 * [reschedule], which throws away the old alarms and puts the ones that are still wanted back, and
 * Android's own permission is asked for when it is needed rather than at install.
 */
internal object Reminders {

    /** The two kinds, as the switches and the bridge name them. */
    const val KIND_EVENT = "events"
    const val KIND_BIRTHDAY = "birthdays"

    private const val PREFS = "reminders"
    private const val KEY_ON = "on_"
    private const val KEY_IDS = "scheduled_ids"
    private const val KEY_ASKED = "asked"
    private const val CH_EVENTS = "plan-events"
    private const val CH_BIRTHDAYS = "plan-birthdays"

    private val TAN = Color.parseColor("#C8AD8D")
    private val ROSE = Color.parseColor("#BE8681")

    private fun prefs(ctx: Context) =
        ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Whether reminders of [kind] are on. Both start on, so a new phone reminds until told not to. */
    fun on(ctx: Context, kind: String): Boolean =
        prefs(ctx).getBoolean(KEY_ON + kind, true)

    /** Turn one kind on or off and put the alarms back in line with the switches. */
    fun set(ctx: Context, kind: String, on: Boolean) {
        if (kind != KIND_EVENT && kind != KIND_BIRTHDAY) return
        prefs(ctx).edit().putBoolean(KEY_ON + kind, on).apply()
        reschedule(ctx)
    }

    /** True when Android lets UJournal post notifications at all. */
    fun allowed(ctx: Context): Boolean {
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return false
        return runCatching { nm.areNotificationsEnabled() }.getOrDefault(true)
    }

    /** True once the permission prompt has been shown, so a refusal is not asked again every launch. */
    fun asked(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_ASKED, false)

    fun markAsked(ctx: Context) {
        prefs(ctx).edit().putBoolean(KEY_ASKED, true).apply()
    }

    /** Put the alarms back in line with the plans and the switches, off the calling thread. */
    fun reschedule(ctx: Context) {
        val app = ctx.applicationContext
        try {
            Thread { runCatching { rescheduleNow(app) } }.start()
        } catch (e: Exception) {
            // A phone that will not start a thread simply goes without this pass; the next change
            // or the next boot asks again.
        }
    }

    /**
     * Cancel every alarm this app set and set the ones that are still wanted: each event that has
     * not started yet, at its time or at 9:00 when all day, and each birthday's next 9:00.
     */
    @Synchronized
    fun rescheduleNow(ctx: Context) {
        val app = ctx.applicationContext
        val am = app.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val p = prefs(app)
        val old = HashSet(p.getStringSet(KEY_IDS, emptySet()) ?: emptySet())
        old.forEach { key -> cancel(app, am, key) }
        channels(app)
        val ids = HashSet<String>()
        val plans = runCatching { Store(app).plans() }.getOrDefault(emptyList())
        val now = LocalDateTime.now()
        val zone = ZoneId.systemDefault()
        plans.forEach { plan ->
            val kind = if (plan.kind == "birthday") KIND_BIRTHDAY else KIND_EVENT
            if (!on(app, kind)) return@forEach
            val at = if (kind == KIND_BIRTHDAY) birthdayAt(plan.start, now)
            else eventAt(plan.start, plan.startTime, now)
            if (at == null) return@forEach
            val key = kind + ":" + plan.id
            val whenText = if (kind == KIND_BIRTHDAY) "Today is " + plan.title + "'s birthday"
            else if (plan.startTime.isBlank()) "Today \u00b7 all day"
            else "Today at " + labelTime(plan.startTime)
            val i = Intent(app, ReminderReceiver::class.java)
                .setAction(ACTION_FIRE)
                .setData(Uri.parse("ujournal://reminder/" + Uri.encode(key)))
                .putExtra("kind", kind)
                .putExtra("plan", plan.id)
                .putExtra("title", plan.title)
                .putExtra("when", whenText)
                // A birthday's note says where it came from ("From FamTM"), not something to show.
                .putExtra("note", if (kind == KIND_EVENT) plan.note else "")
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            val pi = PendingIntent.getBroadcast(app, 0, i, flags)
            val millis = at.atZone(zone).toInstant().toEpochMilli()
            if (runCatching { arm(am, millis, pi) }.isSuccess) ids.add(key)
        }
        p.edit().putStringSet(KEY_IDS, ids).apply()
    }

    private fun cancel(app: Context, am: AlarmManager, key: String) {
        runCatching {
            val i = Intent(app, ReminderReceiver::class.java)
                .setAction(ACTION_FIRE)
                .setData(Uri.parse("ujournal://reminder/" + Uri.encode(key)))
            val pi = PendingIntent.getBroadcast(
                app, 0, i, PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            ) ?: return
            am.cancel(pi)
            pi.cancel()
        }
    }

    /**
     * An exact alarm when Android lets this app have one (it aligns an event with its time), and a
     * doze-friendly inexact one otherwise: a reminder a few minutes late is better than none.
     */
    private fun arm(am: AlarmManager, millis: Long, pi: PendingIntent) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && am.canScheduleExactAlarms()) {
            try {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pi)
                return
            } catch (e: SecurityException) {
                // The exact-alarm grant went away between the check and the call; use inexact.
            }
        }
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pi)
    }

    /** The next 9:00 on a birthday's month and day, this year or next. */
    private fun birthdayAt(start: String, now: LocalDateTime): LocalDateTime? {
        val md = start.takeLast(5)
        val m = md.take(2).toIntOrNull() ?: return null
        val d = md.takeLast(2).toIntOrNull() ?: return null
        for (y in now.year..now.year + 4) {
            var date = runCatching { LocalDate.of(y, m, d) }.getOrNull()
            // A 29 February birthday falls on the 28th in the years without one.
            if (date == null && m == 2 && d == 29) date = runCatching { LocalDate.of(y, 2, 28) }.getOrNull()
            if (date == null) continue
            val at = date.atTime(9, 0)
            if (at.isAfter(now)) return at
        }
        return null
    }

    /** When an event should remind: its start time, or 9:00 on its first day when all day. */
    private fun eventAt(start: String, startTime: String, now: LocalDateTime): LocalDateTime? {
        val date = runCatching { LocalDate.parse(start) }.getOrNull() ?: return null
        var h = 9
        var min = 0
        if (startTime.isNotBlank()) {
            val m = Regex("([0-9]{1,2}):([0-9]{2})").find(startTime)
            val hh = m?.groupValues?.get(1)?.toIntOrNull()
            val mm = m?.groupValues?.get(2)?.toIntOrNull()
            if (hh != null && mm != null && hh in 0..23 && mm in 0..59) {
                h = hh
                min = mm
            }
        }
        val at = date.atTime(h, min)
        return if (at.isAfter(now)) at else null
    }

    /** "15:05" comes back as "3:05 pm", the way the page writes a time. */
    private fun labelTime(t: String): String {
        val m = Regex("([0-9]{1,2}):([0-9]{2})").find(t) ?: return t
        val h = m.groupValues[1].toIntOrNull() ?: return t
        val min = m.groupValues[2]
        val am = if (h >= 12) "pm" else "am"
        val hh = if (h % 12 == 0) 12 else h % 12
        return hh.toString() + (if (min == "00") "" else ":" + min) + " " + am
    }

    /** Two channels, so Android's own settings can quiet one kind without the other. */
    private fun channels(ctx: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (nm.getNotificationChannel(CH_EVENTS) == null) {
            val c = NotificationChannel(CH_EVENTS, "Event reminders", NotificationManager.IMPORTANCE_DEFAULT)
            c.description = "A reminder when an event starts"
            c.enableLights(true)
            c.lightColor = TAN
            nm.createNotificationChannel(c)
        }
        if (nm.getNotificationChannel(CH_BIRTHDAYS) == null) {
            val c = NotificationChannel(CH_BIRTHDAYS, "Birthday reminders", NotificationManager.IMPORTANCE_DEFAULT)
            c.description = "A morning reminder on each birthday"
            c.enableLights(true)
            c.lightColor = ROSE
            nm.createNotificationChannel(c)
        }
    }

    /** Post the reminder itself: a title, a line, the note in full, and the journal on a tap. */
    @Suppress("DEPRECATION")
    fun show(ctx: Context, kind: String, id: String, title: String, whenText: String, note: String) {
        val app = ctx.applicationContext
        val nm = app.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        channels(app)
        val birthday = kind == KIND_BIRTHDAY
        val heading = if (birthday) "\uD83C\uDF82 " + title + "'s birthday" else title
        val body = if (birthday) "Today is " + title + "'s birthday \u2014 send a wish" else whenText
        val long = if (note.isNotBlank()) body + "\n" + note else body
        val open = Intent(app, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val pi = PendingIntent.getActivity(
            app, 0, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            Notification.Builder(app, if (birthday) CH_BIRTHDAYS else CH_EVENTS)
        else Notification.Builder(app)
        builder.setSmallIcon(R.drawable.ic_notify)
            .setColor(if (birthday) ROSE else TAN)
            .setContentTitle(heading)
            .setContentText(body)
            .setStyle(Notification.BigTextStyle().bigText(long))
            .setAutoCancel(true)
            .setContentIntent(pi)
            .setCategory(Notification.CATEGORY_REMINDER)
            .setShowWhen(true)
        runCatching { nm.notify((kind + ":" + id).hashCode(), builder.build()) }
    }

    private const val ACTION_FIRE = "app.ujournal.action.REMIND"
}

/** The alarm went off: post the reminder, then line up the next one (a birthday comes again). */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        val kind = intent.getStringExtra("kind") ?: return
        // A switch turned off after the alarm was set stays respected.
        if (!Reminders.on(app, kind)) return
        Reminders.show(
            app,
            kind,
            intent.getStringExtra("plan") ?: "",
            intent.getStringExtra("title") ?: "",
            intent.getStringExtra("when") ?: "",
            intent.getStringExtra("note") ?: ""
        )
        runCatching { Reminders.rescheduleNow(app) }
    }
}

/** A restart or a clock change moves every wall-clock reminder, so they are set again. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Reminders.reschedule(context)
    }
}
