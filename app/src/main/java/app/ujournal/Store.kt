package app.ujournal

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate
import java.util.UUID

data class Att(val name: String, val mime: String)
data class Entry(val date: LocalDate, val title: String, val body: String, val atts: List<Att>)

/**
 * A plan is something that happens on a day: an hour on a Tuesday, something that runs over several
 * days, or a birthday that comes round every year. [start] and [end] are dates, and the times are
 * "HH:MM" or empty - empty means all day. A birthday has no end of its own: it is one day, repeating.
 */
data class Plan(
    val id: String,
    val title: String,
    val start: String,
    val startTime: String,
    val end: String,
    val endTime: String,
    val kind: String,
    val note: String
)

/**
 * Plain files, one folder per journal:
 *
 *   journals/<id>/journal.json        {"name":"...","created":"YYYY-MM-DD","plans":[...]}
 *   journals/<id>/YYYY-MM-DD/entry.json + attachments beside it
 *
 * There is ONE journal. A day is still addressed through a book folder, because that is the shape
 * every backup already has and a restore already understands - but the shelf that used to sit in
 * front of it is gone: [collapse] folds any books found on disk into one, and [current] is always
 * that book. The folder 1.3 wrote - filesDir/journal - is moved into this shape once, on the first
 * launch after the update, so an existing journal becomes the journal and no entry is left behind.
 *
 * Plans live in the same journal.json as the name, because that file is what a backup already copies
 * for each book: the calendar travels to a new phone with the entries instead of needing a format of
 * its own, and a restore puts it back without a line of new code.
 */
class Store(ctx: Context) {
    private val cr = ctx.contentResolver
    private val root = File(ctx.filesDir, DIR).apply { mkdirs() }

    /** The journal's folder. Null only before the disk has been read. */
    private var open: String? = null

    init {
        synchronized(LOCK) {
            migrate(ctx)
            open = collapse()
        }
    }

    /** The journal being drawn, healing a stale id (a restore can replace everything on disk). */
    val current: String get() = ensure()

    private fun ensure(): String = synchronized(LOCK) {
        open?.let { if (File(root, it).isDirectory) return@synchronized it }
        val id = collapse() ?: newId()
        if (!File(root, id).isDirectory) writeMeta(id, YOUR_JOURNAL)
        open = id
        id
    }

    /** Every book folder on disk, which after [collapse] is exactly one. */
    private fun books(): List<File> = (root.listFiles() ?: emptyArray())
        .filter { it.isDirectory && ID.matches(it.name) }
        .sortedBy { it.name }

    private fun daysOf(d: File): List<File> = (d.listFiles() ?: emptyArray())
        .filter { it.isDirectory && DATE.matches(it.name) }

    /**
     * ONE JOURNAL.
     *
     * Up to 1.6 this app kept a shelf, and the page showed it: a list of books, a card to start
     * another, an "All journals" sheet. That is what was asked to go, and this is where it goes:
     * any books already on a phone are folded into one rather than left stranded behind a UI that
     * can no longer reach them.
     *
     * The book kept is the one with the most days in it, because that is the honest answer to "which
     * one did I actually write in"; ties go to the older folder. A day that exists in two books is
     * not merged - a day is one page - so the loser's copy is moved aside under a name that is not a
     * date: it stays on disk, still travels inside a backup, and is never silently overwritten.
     * Plans travel with the book they were written in, skipping any id already present.
     */
    private fun collapse(): String? {
        val live = books()
        if (live.isEmpty()) return null
        if (live.size == 1) return live.first().name
        val keep = live.maxWithOrNull(
            compareBy<File> { daysOf(it).size }.thenByDescending { it.name }
        ) ?: return null
        val kept = meta(keep)
        val plans = kept.optJSONArray(PLANS) ?: JSONArray()
        val ids = (0 until plans.length()).mapNotNull {
            runCatching { plans.getJSONObject(it).optString("id") }.getOrNull()
        }.toMutableSet()

        live.filter { it != keep }.forEach { book ->
            daysOf(book).forEach { bookDay ->
                val target = File(keep, bookDay.name)
                if (!target.exists()) {
                    if (!bookDay.renameTo(target)) bookDay.copyRecursively(target, overwrite = false)
                } else {
                    val aside = File(keep, "$ASIDE-${book.name}-${bookDay.name}")
                    aside.deleteRecursively()
                    if (!bookDay.renameTo(aside)) bookDay.copyRecursively(aside, overwrite = true)
                }
            }
            runCatching { meta(book).optJSONArray(PLANS) }.getOrNull()?.let { arr ->
                for (i in 0 until arr.length()) {
                    val p = runCatching { arr.getJSONObject(i) }.getOrNull() ?: continue
                    val id = p.optString("id")
                    if (id.isNotEmpty() && !ids.add(id)) continue
                    plans.put(p)
                }
            }
            // Nothing is deleted while it still holds something: an emptied book goes, a book with
            // a file in it is renamed out of the shelf's naming instead, so the file survives.
            if ((book.listFiles() ?: emptyArray()).all { it.isFile && it.name == META }) {
                book.deleteRecursively()
            } else {
                book.renameTo(File(root, "$ASIDE-${book.name}"))
            }
        }
        runCatching { writeText(File(keep, META), kept.put(PLANS, plans).toString()) }
        return keep.name
    }

    private fun newId() = "j" + System.currentTimeMillis().toString(36)

    private fun meta(d: File): JSONObject =
        runCatching { JSONObject(File(d, META).readText()) }.getOrDefault(JSONObject())

    private fun writeMeta(id: String, name: String) {
        val d = File(root, id).apply { mkdirs() }
        writeText(
            File(d, META),
            JSONObject().put("name", name).put("created", LocalDate.now().toString()).toString()
        )
    }

    /** Write a small file through a temporary name, so a reader never sees half of it. */
    private fun writeText(f: File, text: String) {
        val parent = f.parentFile ?: return
        if (!parent.exists()) parent.mkdirs()
        val tmp = File(parent, f.name + ".tmp")
        tmp.writeText(text)
        if (f.exists()) f.delete()
        if (!tmp.renameTo(f)) {
            f.writeText(text)
            tmp.delete()
        }
    }

    fun name(id: String = current): String = synchronized(LOCK) {
        meta(File(root, id)).optString("name").ifBlank { YOUR_JOURNAL }
    }

    fun rename(id: String, name: String) = synchronized(LOCK) {
        if (!ID.matches(id) || !File(root, id).isDirectory) return@synchronized
        val clean = name.trim().ifBlank { YOUR_JOURNAL }.take(60)
        val m = meta(File(root, id)).put("name", clean)
        runCatching { writeText(File(File(root, id), META), m.toString()) }
    }

    fun dir(d: LocalDate) = File(File(root, current), d.toString())
    fun file(d: LocalDate, a: Att) = File(dir(d), a.name)

    /**
     * 2.9.6 - ONE FILE, ONE READER, ONE WRITER AT A TIME. The page saves words on its own thread
     * while the birthdays are checked on another and a picked photo lands on a third. Two of them
     * writing entry.json or journal.json together could leave half a file: the day then drew empty
     * and the next save wrote over what was there. Every read and write of the store now waits for
     * the same lock, and a file is written through a temporary name and renamed when complete.
     */
    fun load(d: LocalDate): Entry = synchronized(LOCK) {
        val f = File(dir(d), "entry.json")
        if (!f.exists()) return@synchronized Entry(d, "", "", emptyList())
        // A file that cannot be read is an empty day, not an error the page has to survive.
        val j = runCatching { JSONObject(f.readText()) }.getOrNull()
            ?: return@synchronized Entry(d, "", "", emptyList())
        val arr = j.optJSONArray("atts") ?: JSONArray()
        val atts = (0 until arr.length()).mapNotNull {
            runCatching {
                val o = arr.getJSONObject(it)
                val n = o.optString("name")
                if (n.isBlank()) null else Att(n, o.optString("mime", "application/octet-stream"))
            }.getOrNull()
        }
        Entry(d, j.optString("title"), j.optString("body"), atts)
    }

    fun save(e: Entry) = synchronized(LOCK) {
        if (e.title.isBlank() && e.body.isBlank() && e.atts.isEmpty()) {
            dir(e.date).deleteRecursively(); return@synchronized
        }
        dir(e.date).mkdirs()
        val j = JSONObject().put("title", e.title).put("body", e.body)
            .put("atts", JSONArray(e.atts.map { JSONObject().put("name", it.name).put("mime", it.mime) }))
        writeText(File(dir(e.date), "entry.json"), j.toString())
    }

    /** Save the words of a day and keep whatever was attached to it, read fresh from disk. */
    fun saveEntry(d: LocalDate, title: String, body: String) = synchronized(LOCK) {
        val e = load(d)
        save(Entry(d, title, body, e.atts))
    }

    fun all(): List<Entry> = synchronized(LOCK) {
        (File(root, current).listFiles() ?: emptyArray())
            .mapNotNull { runCatching { LocalDate.parse(it.name) }.getOrNull() }
            .map { load(it) }
            .filter { it.title.isNotBlank() || it.body.isNotBlank() || it.atts.isNotEmpty() }
            .sortedByDescending { it.date }
    }

    // ---- plans ----

    /**
     * Every plan in the open book, soonest first. One whose start is not a real date is dropped
     * rather than drawn as a broken row, so a hand-edited file cannot stop the book from opening.
     */
    fun plans(): List<Plan> = synchronized(LOCK) {
        val arr = runCatching { meta(File(root, current)).optJSONArray(PLANS) }.getOrNull()
            ?: return@synchronized emptyList()
        (0 until arr.length()).mapNotNull { i ->
            val o = runCatching { arr.getJSONObject(i) }.getOrNull() ?: return@mapNotNull null
            val start = o.optString("start")
            if (!DATE.matches(start)) return@mapNotNull null
            val birthday = o.optString("kind") == "birthday"
            Plan(
                id = o.optString("id").ifBlank { "p" + start.replace("-", "") },
                title = o.optString("title"),
                start = start,
                startTime = if (birthday) "" else time(o.optString("startTime")),
                end = o.optString("end").ifBlank { start },
                endTime = if (birthday) "" else time(o.optString("endTime")),
                kind = if (birthday) "birthday" else "event",
                note = o.optString("note")
            )
        }.sortedWith(compareBy({ it.start }, { it.startTime }))
    }

    /** Save a plan beside the others in this book, and hand it back with the id it was given. */
    fun savePlan(p: Plan): Plan = synchronized(LOCK) {
        // A new plan needs an id no other plan has. The clock was not enough: a family's birthdays
        // are imported one after another inside the same millisecond, so every one of them was given
        // the id the one before it had, and each save replaced the last - eight birthdays arrived as
        // one, every time. A random id has no such order to collide on.
        val id = if (ID.matches(p.id)) p.id
        else "p" + UUID.randomUUID().toString().replace("-", "")
        val start = if (DATE.matches(p.start)) p.start else LocalDate.now().toString()
        val end = if (DATE.matches(p.end) && p.end >= start) p.end else start
        val birthday = p.kind == "birthday"
        val clean = Plan(
            id = id,
            title = p.title.trim().take(80).ifBlank { "Untitled plan" },
            start = start,
            startTime = if (birthday) "" else time(p.startTime),
            end = if (birthday) start else end,
            endTime = if (birthday) "" else time(p.endTime),
            kind = if (birthday) "birthday" else "event",
            note = p.note.trim().take(2000)
        )
        writePlans(plans().filter { it.id != id } + clean)
        clean
    }

    fun removePlan(id: String) = synchronized(LOCK) {
        if (id.isNotBlank()) writePlans(plans().filter { it.id != id })
    }

    private fun writePlans(list: List<Plan>) {
        val d = File(root, current).apply { mkdirs() }
        val arr = JSONArray()
        list.sortedWith(compareBy({ it.start }, { it.startTime })).forEach { p ->
            arr.put(
                JSONObject().put("id", p.id).put("title", p.title).put("start", p.start)
                    .put("startTime", p.startTime).put("end", p.end).put("endTime", p.endTime)
                    .put("kind", p.kind).put("note", p.note)
            )
        }
        runCatching { writeText(File(d, META), meta(d).put(PLANS, arr).toString()) }
    }

    /** "9:5" and "09:05" both come back as "09:05"; anything that is not a time comes back empty. */
    private fun time(t: String): String {
        val m = Regex("([0-9]{1,2}):([0-9]{2})").find(t.trim()) ?: return ""
        val h = m.groupValues[1].toIntOrNull() ?: return ""
        val min = m.groupValues[2].toIntOrNull() ?: return ""
        if (h !in 0..23 || min !in 0..59) return ""
        return (if (h < 10) "0" else "") + h + ":" + (if (min < 10) "0" else "") + min
    }

    /**
     * 2.9.6 - COPY FIRST, THEN ADD TO THE DAY AS IT STANDS NOW. The old order loaded the entry, copied
     * the files, and saved that old copy back - so words typed while a photo was being copied were
     * overwritten by the text from before it. Now the copy only writes new files, and the entry is
     * read and saved again under the store's lock once they are in place.
     */
    fun attach(d: LocalDate, uris: List<Uri>): Entry {
        val folder = dir(d).apply { mkdirs() }
        val added = uris.mapNotNull { u ->
            runCatching {
                var mime = cr.getType(u) ?: "application/octet-stream"
                var base = "file"
                cr.query(u, null, null, null, null)?.use { c ->
                    if (c.moveToFirst()) {
                        val i = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (i >= 0) base = c.getString(i)
                    }
                }
                base = base.replace(Regex("[^A-Za-z0-9._ -]"), "_").ifBlank { "file" }
                if (mime == "application/octet-stream")
                    android.webkit.MimeTypeMap.getSingleton()
                        .getMimeTypeFromExtension(base.substringAfterLast('.', "").lowercase())?.let { mime = it }
                var name = base; var k = 1
                while (File(folder, name).exists() || name == "entry.json") name = "${k++}_$base"
                cr.openInputStream(u)!!.use { i -> File(folder, name).outputStream().use { o -> i.copyTo(o) } }
                Att(name, mime)
            }.getOrNull()
        }
        return synchronized(LOCK) {
            val e = load(d)
            val out = e.copy(atts = e.atts + added)
            save(out)
            out
        }
    }

    /** Take one attachment out of the day as it stands now, not out of a copy read before the tap. */
    fun removeAttachment(d: LocalDate, name: String) = synchronized(LOCK) {
        val e = load(d)
        val a = e.atts.firstOrNull { it.name == name } ?: return@synchronized
        file(d, a).delete()
        save(e.copy(atts = e.atts - a))
    }

    /**
     * 1.3 kept one journal at filesDir/journal. It becomes the first book the first time this runs,
     * so the update changes where the entries are addressed from and nothing about where they are.
     */
    private fun migrate(ctx: Context) {
        val legacy = File(ctx.filesDir, OLD)
        if (legacy.isDirectory) {
            val id = if (File(root, "first").exists()) newId() else "first"
            val target = File(root, id)
            if (!target.exists() && legacy.renameTo(target)) {
                if (!File(target, META).exists()) writeMeta(id, YOUR_JOURNAL)
            }
        }
        // Up to 1.6.0 the book the app makes for you was called "My Journal", which reads as though
        // it belonged to the app rather than to the person writing in it. A book still carrying that
        // default is renamed here - to the name the store now starts with - once, because the file
        // that holds it is the file a restore reads. A name anyone actually chose is left alone, and
        // this goes through rename() so the created date and the plans in that same file survive
        // what writing a fresh meta would wipe.
        (root.listFiles() ?: emptyArray<File>()).forEach { d ->
            if (d.isDirectory && ID.matches(d.name) && meta(d).optString("name") == "My Journal") {
                rename(d.name, YOUR_JOURNAL)
            }
        }
    }

    companion object {
        const val DIR = "journals"
        const val OLD = "journal"
        const val META = "journal.json"

        /** The key plans are kept under in journal.json, beside the name. */
        const val PLANS = "plans"

        /** A book or day put out of the way by [collapse]; never a date, so it is never drawn. */
        private const val ASIDE = "merged"

        /** What the first book is called before anyone names it: theirs, not the app's. */
        const val YOUR_JOURNAL = "Your Journal"

        /** 2.9.6 - one lock for every store on this phone, so two threads never write the same file. */
        private val LOCK = Any()

        /** A folder name this store wrote: short, and no path in it. */
        val ID = Regex("[A-Za-z0-9_-]{1,40}")

        val DATE = Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}")

        fun rootOf(files: File) = File(files, DIR)

        fun dirOf(files: File, id: String) = File(rootOf(files), id)
    }
}
