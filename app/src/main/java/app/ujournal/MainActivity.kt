package app.ujournal

import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.view.WindowInsets
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.Toast
import androidx.core.content.FileProvider
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.LocalDate
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

// The paper tone the page paints, shown while it loads and behind the system bars.
private val BG = Color.parseColor("#F4EBDD")
private val BG_BAR = Color.parseColor("#FBF6EC")

/**
 * The shell: one WebView, one bridge, and the update that keeps the screen current.
 *
 * The screen itself is `assets/index.html` - the same shape SideCut, MeasureT, My Hub and FamTM have
 * - so a wording change, a new screen or a different calendar ships by replacing that file over the
 * air. The APK only changes when this file does: it holds the bridge that reads and writes the
 * journals, opens the pickers, runs the recorder, performs the update, and writes the one file a
 * shelf of journals can be carried to a new phone in.
 *
 * Three things guard the phone, because the one failure that matters is a journal that opens to a
 * blank screen and cannot reach the entries behind it:
 *
 *  - [PageStore] refuses a download without the marker or without the promised version.
 *  - A page has to call back `ready()` after drawing. If it does not within [WATCHDOG] ms the stored
 *    copy is deleted and the bundled one is loaded, so the worst an update can do is put the
 *    shipped screen back on the phone.
 *  - A newly installed APK deletes an older stored page before anything is drawn.
 */
class MainActivity : Activity() {

    private lateinit var frame: FrameLayout
    private lateinit var web: WebView
    private lateinit var bridge: Bridge
    private lateinit var store: Store
    private val main = Handler(Looper.getMainLooper())
    private val tips by lazy { TipBilling(this) }                             // Google Play tips, on a Play install

    /** Set by the page's `ready()`, cleared on every load. */
    private var ready = false

    /** 2.9.6 - false once the activity is destroyed, so a late call from a thread does nothing. */
    @Volatile
    private var alive = true

    /** True once the bundled page has been tried, so a broken build cannot reload for ever. */
    private var fellBack = false

    /**
     * 2.5 - True when the page on screen came back from the saved state, so it is already drawn and
     * the watchdog has nothing to wait for. Cleared by every real load.
     */
    private var kept = false
    private var watchdog: Runnable? = null

    /** When the last check went out, so coming back does not ask again straight away. */
    private var lastCheck = 0L

    /** The day a picker was opened for, and the file a camera was told to write. */
    private var pickDate: String? = null
    private var captureUri: Uri? = null

    private var recorder: MediaRecorder? = null
    private var recordFile: File? = null
    private var recordDate: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        alive = true
        // 2.9.6 - if this launch ends unexpectedly, the reason is written down and shown next time.
        CrashLog.install(applicationContext)
        // Constructing the store is what moves a 1.3 journal into the shelf, once.
        store = Store(applicationContext)
        // A page stored by an older install is dropped: the APK on the phone is the newer thing.
        PageStore.dropStale(this)

        frame = FrameLayout(this).apply { setBackgroundColor(BG) }
        bridge = Bridge(this)
        web = makeWeb()
        frame.addView(
            web,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
        setContentView(frame)
        bars()
        // 2.5 - A PAGE THAT WAS ALREADY THERE IS NOT LOADED AGAIN. When the system does rebuild this
        // activity - a rotation, a split screen, a phone that took the app back - the WebView hands
        // back the page it was drawing instead of starting it from the top, so the day being written
        // is still open and the words are still in it.
        if (savedInstanceState != null && web.restoreState(savedInstanceState) != null) {
            kept = true
            ready = true
        } else {
            loadPage()
        }
        // One quiet check per launch. It only speaks when something newer exists, so a journal that
        // is current - or offline - opens exactly as it did before updates existed.
        checkUpdates(silent = true)
        // 2.9.9 - put every event and birthday reminder back in place, and ask once for Android's
        // permission when there is already a plan to remind about.
        Reminders.reschedule(applicationContext)
        main.postDelayed({
            val has = runCatching { store.plans().isNotEmpty() }.getOrDefault(false)
            if (has) askNotifications()
        }, 1500)
    }

    /**
     * 2.9.9 - ANDROID 13 AND LATER ASK ONCE. The prompt is shown the first time there is something
     * to remind about, never again after a refusal; Settings > Reminders then points at the phone's
     * own notification settings instead of asking over and over.
     */
    fun askNotifications() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) return
        if (Reminders.asked(this)) return
        Reminders.markAsked(this)
        runCatching { requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), REQ_NOTIFY) }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQ_NOTIFY) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                Reminders.reschedule(applicationContext)
            }
            // The page redraws Settings > Reminders so the hint goes or comes to match the answer.
            eval("window.JR&&JR.reminded&&JR.reminded()")
        }
    }

    /** Open the phone's own notification settings for UJournal. */
    fun openNotificationSettings() {
        try {
            val i = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, packageName)
            } else {
                Intent(
                    android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:$packageName")
                )
            }
            startActivity(i)
        } catch (e: Exception) {
            eval("JR&&JR.toast('Could not open the notification settings')")
        }
    }

    /**
     * 2.9.5 - THE WEBVIEW IS A GUEST, NOT THE APP.
     *
     * Android draws the page in a process of its own, and shuts that process down when it runs out
     * of memory - a full-size photo is the usual reason. The default answer to that is to take the
     * whole app down with it, which is exactly what a journal that "keeps crashing" is: the page
     * died, and the shell went with it. The shell builds a fresh WebView and draws the page again
     * instead, so the worst a big photo can cost is the screen being redrawn.
     */
    private fun makeWeb(): WebView = WebView(this).apply {
        setBackgroundColor(BG)
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        // The page is served from the app's own storage and draws thumbnails straight from the
        // day's folder, so file access is the point. content:// from other apps stays off.
        settings.allowFileAccess = true
        settings.allowFileAccessFromFileURLs = true
        settings.allowContentAccess = false
        webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) = watch()

            override fun onReceivedError(
                view: WebView?,
                request: WebResourceRequest?,
                error: WebResourceError?
            ) {
                // A stored page that will not even load is the same case as one that never
                // draws: the next load uses the bundled copy.
                if (request?.isForMainFrame == true) watch()
            }

            override fun onRenderProcessGone(
                view: WebView?,
                detail: RenderProcessGoneDetail?
            ): Boolean {
                // 2.9.6 - written down, so a phone that keeps losing its page says why.
                CrashLog.note(
                    applicationContext,
                    "the page's process ended",
                    if (detail?.didCrash() == true) "it crashed" else "the system closed it, usually for memory"
                )
                watchdog?.let { main.removeCallbacks(it) }
                watchdog = null
                if (view != null) {
                    runCatching { frame.removeView(view) }
                    runCatching { view.destroy() }
                }
                // A fresh page is a fresh wait: the watchdog gets its full time again, and the
                // bundled copy is allowed to be tried once more.
                fellBack = false
                kept = false
                ready = false
                web = makeWeb()
                frame.addView(
                    web,
                    FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT
                    )
                )
                loadPage()
                return true
            }
        }
        addJavascriptInterface(bridge, "Journal")
    }

    /**
     * Coming back is when an attachment may have landed, so the page redraws the list - and it is
     * also the cheapest moment to ask whether the screen has moved on. A journal left open on a
     * desk used to learn about a new screen only by being closed and opened again.
     */
    override fun onResume() {
        super.onResume()
        eval("window.journalResume&&window.journalResume()")
        if (System.currentTimeMillis() - lastCheck > CHECK_EVERY) checkUpdates(silent = true)
    }

    /**
     * 2.5 - the page is kept with the activity, for the case where the system rebuilds it anyway:
     * a phone short of memory, a split screen, a rotation on a build that still recreates. The
     * WebView saves its own state, which is the page, its scroll and the day that was open.
     */
    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        if (::web.isInitialized) web.saveState(outState)
    }

    /** Whatever was typed belongs on disk even if the page never blurs the field. */
    override fun onPause() {
        eval("window.journalFlush&&window.journalFlush()")
        super.onPause()
    }

    /** Buy one tip through Google Play Billing. A tip unlocks nothing, so there is only a thank you. */
    fun buyTip(dollars: Int) {
        tips.buy(dollars) { result ->
            val msg = when (result) {
                "purchased" -> "Thanks for the tip!"
                "cancelled" -> "Tip cancelled"
                "pending" -> "Payment is pending - it will finish in Google Play"
                "not-found" -> "This tip is not set up in Google Play yet"
                "unavailable" -> "Google Play billing is not available on this phone"
                else -> "Google Play billing didn't complete - try again"
            }
            if (alive) toast(msg)
        }
    }

    override fun onDestroy() {
        alive = false
        tips.destroy()
        watchdog?.let { main.removeCallbacks(it) }
        watchdog = null
        recorder?.let { r -> runCatching { r.stop() }; runCatching { r.release() } }
        recorder = null
        // 2.9.6 - the WebView goes with the activity. A WebView left alive with its JavaScript
        // bridge holds the whole activity in memory, so every one the system rebuilt stayed behind.
        if (::web.isInitialized) {
            runCatching { frame.removeView(web) }
            runCatching { web.removeJavascriptInterface("Journal") }
            runCatching { web.destroy() }
        }
        super.onDestroy()
    }

    /**
     * The page decides first: an open sheet, an open day or the other tab all close before the
     * journal does. Only when it says it did not handle the press does the activity finish.
     */
    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        if (!::web.isInitialized) {
            super.onBackPressed()
            return
        }
        web.evaluateJavascript("(window.journalBack&&journalBack())?'yes':'no'") { r ->
            if (r == null || !r.contains("yes")) finish()
        }
    }

    // ---- the page ----

    /** Load the stored page when there is one, the bundled page otherwise. */
    fun loadPage() {
        ready = false
        kept = false
        // PageStore.stored answers no for a copy older than the page this APK carries, so an old
        // over-the-air screen is never the one that is drawn.
        val url = if (PageStore.stored(this)) "file://" + PageStore.path(this)
        else "file:///android_asset/index.html"
        web.loadUrl(url)
    }

    /** Start, or restart, the wait for the page to say it has drawn. */
    private fun watch() {
        // A page put back from the saved state has already drawn. Waiting for it to say so a second
        // time is how a restored screen would reload itself, which is the restart this avoids.
        if (kept) { ready = true; return }
        ready = false
        watchdog?.let { main.removeCallbacks(it) }
        val check = Runnable { if (!ready) fallback() }
        watchdog = check
        main.postDelayed(check, WATCHDOG)
    }

    /** The page called `ready()`: it is a working screen, and the wait is over. */
    fun pageReady() = runOnUiThread {
        ready = true
        watchdog?.let { main.removeCallbacks(it) }
    }

    /**
     * The page loaded but never drew - a script error in a downloaded copy, most likely. The stored
     * copy is thrown away and the bundled one is loaded, which is the whole reason an over-the-air
     * page is safe to keep: it can always be taken back.
     */
    private fun fallback() {
        if (fellBack) return
        fellBack = true
        if (PageStore.stored(this)) {
            PageStore.clear(this)
            eval("JR&&JR.toast('UJournal went back to the screen it ships with')")
            loadPage()
        } else {
            toast("UJournal could not draw its screen")
        }
    }

    /** Run a statement in the page. Safe to call from any thread, and before the page exists. */
    fun eval(js: String) = runOnUiThread {
        if (alive && ::web.isInitialized) runCatching { web.evaluateJavascript(js, null) }
    }

    fun toast(message: String) = runOnUiThread {
        if (alive) runCatching { Toast.makeText(applicationContext, message, Toast.LENGTH_SHORT).show() }
    }

    // ---- attaching ----

    /**
     * A picker for one day: the photo picker, audio, any file, or one of the two cameras. The answer
     * comes back in [onActivityResult], because this is a plain Activity and the bridge calls in
     * from the WebView's own thread.
     */
    fun pick(date: String, kind: String) {
        pickDate = date
        captureUri = null
        val i = when (kind) {
            "photo" -> capture(MediaStore.ACTION_IMAGE_CAPTURE, "Photo_", ".jpg")
            "video" -> capture(MediaStore.ACTION_VIDEO_CAPTURE, "Video_", ".mp4")
            "audio" -> document("audio/*")
            "file" -> document("*/*")
            else -> document("*/*").putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("image/*", "video/*"))
        }
        try {
            startActivityForResult(i, REQ_PICK)
        } catch (e: Exception) {
            pickDate = null
            eval("JR&&JR.toast('Nothing on this phone can pick that')")
        }
    }

    private fun document(type: String) = Intent(Intent.ACTION_OPEN_DOCUMENT)
        .addCategory(Intent.CATEGORY_OPENABLE)
        .setType(type)
        .putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)

    /** A camera writes into the app's cache and hands the file back through the provider. */
    private fun capture(action: String, prefix: String, ext: String): Intent {
        val f = File(File(cacheDir, "capture").apply { mkdirs() }, prefix + System.currentTimeMillis() + ext)
        val uri = FileProvider.getUriForFile(this, "$packageName.files", f)
        captureUri = uri
        return Intent(action)
            .putExtra(MediaStore.EXTRA_OUTPUT, uri)
            .addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }

    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        // A birthdays file is the same two dialogs, one list instead of a whole shelf.
        if (requestCode == REQ_SAVE_BDAYS || requestCode == REQ_OPEN_BDAYS) {
            val uri = data?.data
            if (resultCode == RESULT_OK && uri != null) {
                if (requestCode == REQ_SAVE_BDAYS) writeBirthdays(uri) else readBirthdays(uri)
            }
            return
        }
        // Save and Open are the two halves of moving the journals to another phone.
        if (requestCode == REQ_SAVE || requestCode == REQ_OPEN) {
            val uri = data?.data
            if (resultCode == RESULT_OK && uri != null) {
                if (requestCode == REQ_SAVE) writeBackup(uri) else readBackup(uri)
            }
            return
        }
        if (requestCode != REQ_PICK) return
        val date = pickDate ?: return
        val uris = ArrayList<Uri>()
        val clip = data?.clipData
        if (clip != null) {
            for (i in 0 until clip.itemCount) clip.getItemAt(i)?.uri?.let { uris.add(it) }
        }
        data?.data?.let { if (!uris.contains(it)) uris.add(it) }
        if (uris.isEmpty() && resultCode == RESULT_OK) captureUri?.let { uris.add(it) }
        pickDate = null
        captureUri = null
        attachFrom(date, uris)
    }

    /** Copy whatever was picked into the day's own folder, then ask the page to draw it again. */
    private fun attachFrom(date: String, uris: List<Uri>) {
        if (uris.isEmpty()) return
        Thread {
            runCatching {
                val d = LocalDate.parse(date)
                store.attach(d, uris)
            }
            eval("window.JR&&JR.attach(" + JSONObject.quote(date) + ")")
        }.start()
    }

    // ---- recording ----

    /**
     * The microphone is a runtime permission, so the first tap asks for it and says why nothing
     * started: the page tells the owner to tap again once it is allowed.
     */
    fun startRecording(date: String): Boolean {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), REQ_MIC)
            return false
        }
        val f = File(File(cacheDir, "capture").apply { mkdirs() }, "Audio_${System.currentTimeMillis()}.m4a")
        val r = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaRecorder(this)
        else @Suppress("DEPRECATION") MediaRecorder()
        return try {
            r.setAudioSource(MediaRecorder.AudioSource.MIC)
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            r.setOutputFile(f.absolutePath)
            r.prepare()
            r.start()
            recorder = r
            recordFile = f
            recordDate = date
            true
        } catch (e: Exception) {
            runCatching { r.release() }
            eval("JR&&JR.toast('Could not start recording')")
            false
        }
    }

    /** Stop the recorder; [save] keeps what was captured and attaches it to [date] ([null] = cancel). */
    fun stopRecording(date: String?, save: Boolean) {
        val r = recorder ?: return
        recorder = null
        runCatching { r.stop() }
        runCatching { r.release() }
        val f = recordFile
        val d = date ?: recordDate
        recordFile = null
        recordDate = null
        if (save && f != null && f.length() > 0L && d != null) {
            attachFrom(d, listOf(FileProvider.getUriForFile(this, "$packageName.files", f)))
        }
    }

    /** Hand an attachment to whatever app can open it, through the provider, read-only. */
    fun openAttachment(date: String, name: String) {
        val d = runCatching { LocalDate.parse(date) }.getOrNull() ?: return
        val a = store.load(d).atts.firstOrNull { it.name == name } ?: return
        val uri = runCatching {
            FileProvider.getUriForFile(this, "$packageName.files", store.file(d, a))
        }.getOrNull() ?: return
        val i = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, a.mime)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        // 2.3 - the grant travels with the file for players that read the clip, not the intent.
        i.clipData = ClipData.newRawUri(a.name, uri)
        try {
            startActivity(i)
        } catch (e: Exception) {
            eval("JR&&JR.toast('No app can open this file')")
        }
    }

    // ---- birthdays in a file ----

    /**
     * 2.9 - THE MANUAL HALF OF THE EXCHANGE. FamTM's birthdays are normally read straight out of the
     * provider it publishes, and that read is the one thing that does not work on every phone: an
     * older FamTM that publishes nothing yet, or an Android build that hides one app from another.
     * Every birthday this app knows is written into one file instead, wherever the phone's own Save
     * dialog points, so the list can be kept or carried to another phone by hand.
     */
    fun exportBirthdays() {
        val i = Intent(Intent.ACTION_CREATE_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE)
            .setType("application/json")
            .putExtra(Intent.EXTRA_TITLE, "UJournal-birthdays-" + LocalDate.now() + ".json")
        try {
            startActivityForResult(i, REQ_SAVE_BDAYS)
        } catch (e: Exception) {
            eval("JR&&JR.toast('No app on this phone can save a file')")
        }
    }

    /**
     * And the other half: the same file read back. A FamTM backup is offered in the same picker,
     * because that is the file someone has when the journal cannot read FamTM itself.
     */
    fun importBirthdays() {
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE)
            .setType("*/*")
            .putExtra(
                Intent.EXTRA_MIME_TYPES,
                arrayOf("application/json", "text/plain", "application/octet-stream")
            )
        try {
            startActivityForResult(i, REQ_OPEN_BDAYS)
        } catch (e: Exception) {
            eval("JR&&JR.toast('Nothing on this phone can open that file')")
        }
    }

    /** The list is a few kilobytes; a FamTM backup carries photos, so the read is bounded anyway. */
    private fun writeBirthdays(uri: Uri) {
        Thread {
            val json = runCatching { bridge.birthdaysFile() }.getOrNull()
            val count = runCatching {
                JSONObject(json ?: "").optJSONArray("birthdays")?.length() ?: 0
            }.getOrDefault(0)
            val ok = json != null && runCatching {
                contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray()) } != null
            }.getOrDefault(false)
            val shown = if (ok) {
                "Saved " + count + (if (count == 1) " birthday" else " birthdays") + " to a file"
            } else "That birthdays file did not finish"
            runOnUiThread { eval("JR&&JR.toast(" + JSONObject.quote(shown) + ")") }
        }.start()
    }

    private fun readBirthdays(uri: Uri) {
        Thread {
            var problem: String? = null
            var text: String? = null
            runCatching {
                contentResolver.openInputStream(uri)?.use { input ->
                    val out = ByteArrayOutputStream()
                    val buf = ByteArray(16 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        if (out.size() > MAX_BDAYS) {
                            problem = "That file is too large for a list of birthdays"
                            break
                        }
                    }
                    if (problem == null) text = out.toString("UTF-8")
                }
            }.onFailure { problem = "That file could not be read" }
            val answer = problem?.let {
                JSONObject().put("why", "failed").put("message", it).toString()
            } ?: text?.let { t ->
                runCatching { bridge.birthdaysFromFile(t) }.getOrElse {
                    JSONObject().put("why", "failed")
                        .put("message", "That file is not a list of birthdays").toString()
                }
            } ?: JSONObject().put("why", "failed")
                .put("message", "Nothing came back from that file").toString()
            runOnUiThread { eval("window.JR&&JR.birthdays(" + JSONObject.quote(answer) + ")") }
        }.start()
    }

    // ---- carrying the shelf to a new phone ----

    /**
     * Write the journal, every entry and every attachment into one file, wherever the phone's own
     * Save dialog points. The archive keeps the on-disk shape - `<id>/journal.json` and
     * `<id>/<date>/file` - so a backup made by 1.6 still restores, and begins with a manifest that
     * says what it is and how much of it there is.
     */
    fun exportAll() {
        val i = Intent(Intent.ACTION_CREATE_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE)
            .setType("application/zip")
            .putExtra(Intent.EXTRA_TITLE, "UJournal-backup-" + LocalDate.now() + ".zip")
        try {
            startActivityForResult(i, REQ_SAVE)
        } catch (e: Exception) {
            eval("JR&&JR.toast('No app on this phone can save a file')")
        }
    }

    /** Read one of those files back over this shelf. The page has already asked. */
    fun importAll() {
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE)
            .setType("*/*")
            .putExtra(
                Intent.EXTRA_MIME_TYPES,
                arrayOf("application/zip", "application/octet-stream")
            )
        try {
            startActivityForResult(i, REQ_OPEN)
        } catch (e: Exception) {
            eval("JR&&JR.toast('Nothing on this phone can open that file')")
        }
    }

    private fun writeBackup(uri: Uri) {
        Thread {
            val root = Store.rootOf(filesDir)
            val books = (root.listFiles() ?: emptyArray())
                .filter { it.isDirectory && Store.ID.matches(it.name) }
                .sortedBy { it.name }
            var files = 0
            val ok = runCatching {
                contentResolver.openOutputStream(uri)?.use { raw ->
                    ZipOutputStream(BufferedOutputStream(raw)).use { zip ->
                        val days = books.sumOf { d ->
                            (d.listFiles() ?: emptyArray()).count { it.isDirectory && Store.DATE.matches(it.name) }
                        }
                        val manifest = JSONObject()
                            .put("app", "ujournal")
                            .put("version", BuildConfig.VERSION_NAME)
                            .put("layout", 2)
                            .put("made", LocalDate.now().toString())
                            .put("journals", books.size)
                            .put("days", days)
                        zip.putNextEntry(ZipEntry(MANIFEST))
                        zip.write(manifest.toString().toByteArray())
                        zip.closeEntry()
                        books.forEach { b ->
                            val meta = File(b, Store.META)
                            if (meta.isFile) {
                                zip.putNextEntry(ZipEntry(b.name + "/" + Store.META))
                                meta.inputStream().use { it.copyTo(zip) }
                                zip.closeEntry()
                                files++
                            }
                            (b.listFiles() ?: emptyArray()).forEach { day ->
                                if (!day.isDirectory || !Store.DATE.matches(day.name)) return@forEach
                                (day.listFiles() ?: emptyArray()).forEach { f ->
                                    if (!f.isFile) return@forEach
                                    zip.putNextEntry(ZipEntry(b.name + "/" + day.name + "/" + f.name))
                                    f.inputStream().use { it.copyTo(zip) }
                                    zip.closeEntry()
                                    files++
                                }
                            }
                        }
                    }
                } != null
            }.getOrDefault(false)
            val shown = "Backed up your journal, " + files + " file" + (if (files == 1) "" else "s")
            runOnUiThread {
                eval(
                    "JR&&JR.toast(" +
                        JSONObject.quote(if (ok) shown else "That backup did not finish") + ")"
                )
            }
        }.start()
    }

    /**
     * Unpack a backup into a folder of its own and swap the whole shelf in only when every name came
     * out as `<id>/journal.json` or `<id>/<date>/<file>`. Nothing can be written outside the shelf,
     * the read is capped, and a file that fails any of it leaves the phone exactly as it was.
     */
    private fun readBackup(uri: Uri) {
        Thread {
            val root = Store.rootOf(filesDir)
            val incoming = File(filesDir, Store.DIR + "-incoming")
            val old = File(filesDir, Store.DIR + "-old")
            var files = 0
            var problem: String? = null
            runCatching {
                incoming.deleteRecursively()
                incoming.mkdirs()
                val stream = contentResolver.openInputStream(uri)
                if (stream == null) {
                    problem = "Nothing came back from that file"
                } else {
                    stream.use { raw ->
                        ZipInputStream(BufferedInputStream(raw)).use { zip ->
                            var seen = false
                            var total = 0L
                            while (true) {
                                val e = zip.nextEntry ?: break
                                val p = e.name.split("/")
                                val named = when {
                                    p.size == 2 -> Store.ID.matches(p[0]) && p[1] == Store.META
                                    p.size == 3 -> Store.ID.matches(p[0]) && Store.DATE.matches(p[1]) &&
                                        p[2].isNotEmpty() && p[2] != "." && p[2] != ".."
                                    else -> false
                                }
                                if (e.name == MANIFEST) {
                                    val text = String(readEntry(zip), Charsets.UTF_8)
                                    seen = JSONObject(text).optString("app") == "ujournal"
                                } else if (!named) {
                                    problem = "That file is not a UJournal backup"
                                } else {
                                    val f = File(incoming, e.name)
                                    f.parentFile?.mkdirs()
                                    f.outputStream().use { out -> zip.copyTo(out) }
                                    total += f.length()
                                    files++
                                    if (total > MAX_RESTORE) {
                                        problem = "That backup is too large for this phone"
                                    }
                                }
                                zip.closeEntry()
                            }
                            if (!seen && problem == null) {
                                problem = "That file is not a UJournal backup"
                            }
                        }
                    }
                }
            }.onFailure { problem = "That file could not be read" }

            if (problem == null) {
                old.deleteRecursively()
                val kept = !root.exists() || root.renameTo(old)
                if (!kept || !incoming.renameTo(root)) {
                    old.renameTo(root)
                    problem = "That backup could not be put in place"
                }
            }
            if (problem != null) incoming.deleteRecursively()
            // Store's constructor is what folds an older multi-book backup into the single journal, so
            // this is also the moment a 1.6 backup stops looking like a shelf.
            val message = problem ?: ("Restored your journal and " + files + " file" +
                (if (files == 1) "" else "s"))
            runOnUiThread {
                if (problem == null) {
                    store = Store(applicationContext)
                    // 2.9.9 - a restored journal brings its plans, so its reminders come too.
                    Reminders.reschedule(applicationContext)
                    eval("window.journalResume&&window.journalResume()")
                }
                eval("JR&&JR.toast(" + JSONObject.quote(message) + ")")
            }
        }.start()
    }

    /** One entry's bytes, bounded: the manifest is a few hundred bytes, not a film. */
    private fun readEntry(zip: ZipInputStream): ByteArray {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8 * 1024)
        while (true) {
            val n = zip.read(buf)
            if (n < 0 || out.size() > 64 * 1024) break
            out.write(buf, 0, n)
        }
        return out.toByteArray()
    }

    // ---- updates ----

    /**
     * Ask GitHub what is newest and take it. A page update is the ordinary kind: the screen is a
     * web page, so it is fetched and swapped in place with nothing installed. The APK is offered
     * only when the shell itself changed, and never to a copy Play delivered.
     */
    fun checkUpdates(silent: Boolean) {
        lastCheck = System.currentTimeMillis()
        if (!silent) eval("JR&&JR.toast('Checking for updates\\u2026')")
        Updater.checkAsync { update -> runOnUiThread { offered(update, silent) } }
    }

    private fun offered(update: Update?, silent: Boolean) {
        val page = PageStore.running(this)
        // The screen has its own clock: what the release says its page is, against the page being
        // drawn. A release that only changes wording moves this one, and that is the kind that must
        // arrive without an install.
        val pv = update?.pageVersion
        val pageUrl = update?.page
        if (pageUrl != null && pv != null && Updater.newer(pv, page)) {
            // 1.9.11 - ONCE A VERSION, NOT ONCE A CHECK. A screen the release promises and the file
            // refuses is not new information on the next launch, and it is not new information ten
            // minutes later either. Fetching it again on every silent check is what an update that
            // never stops arriving looks like from the sofa: the phone asks, the file disagrees, and
            // the ask is made again before the reader has closed the journal. A version that failed
            // is remembered, and only a check somebody asked for - or six hours - retries it.
            if (!silent || !pageFailedRecently(pv)) {
                // A screen is a file, not an install: there is nothing to consent to and nothing
                // the phone has to ask, so it is taken as soon as it is found. Waiting to be tapped
                // is most of why an update used to feel slow - the app had found it and then stood
                // still.
                takePage(pageUrl, pv)
                return
            }
        }
        // The shell is the other clock, and it is offered once: a release that changed the app is
        // not new information on the next launch, so tapping Later is not undone by reopening.
        val u = update
        val appNewer = u != null && u.url.isNotEmpty() && !Updater.fromPlay(this) &&
            Updater.newer(u.version, BuildConfig.VERSION_NAME)
        if (appNewer && (!silent || !offeredBefore(u!!.version))) {
            remember(u!!.version)
            eval("JR&&JR.update(" + offer(u, "app") + ")")
            return
        }
        if (!silent) eval("JR&&JR.toast(" + JSONObject.quote("UJournal $page is the newest there is") + ")")
    }

    /** Whether this app release has already been put in front of the reader. */
    private fun offeredBefore(version: String): Boolean =
        getSharedPreferences(UPDATES, MODE_PRIVATE).getString(OFFERED, "") == "app:$version"

    private fun remember(version: String) {
        getSharedPreferences(UPDATES, MODE_PRIVATE).edit().putString(OFFERED, "app:$version").apply()
    }

    /**
     * Whether this screen version was tried and refused a short while ago. A failure is worth
     * remembering and worth forgetting: the same page is not asked for on every launch, and a
     * download that broke on a train is still offered once the signal is back.
     */
    private fun pageFailedRecently(version: String): Boolean {
        val p = getSharedPreferences(UPDATES, MODE_PRIVATE)
        if (p.getString(FAILED, "") != "page:$version") return false
        return System.currentTimeMillis() - p.getLong(FAILED_AT, 0L) < RETRY_PAGE
    }

    /** A screen that did not arrive in one piece, and when: what keeps a silent check quiet. */
    private fun rememberPageFailure(version: String) {
        getSharedPreferences(UPDATES, MODE_PRIVATE).edit()
            .putString(FAILED, "page:$version")
            .putLong(FAILED_AT, System.currentTimeMillis())
            .apply()
    }

    /** What the update sheet is given: what changed, and where the new page or release comes from. */
    private fun offer(update: Update, kind: String): String {
        val notes = JSONArray()
        update.notes.lines()
            .map { it.trim().removePrefix("-").trim() }
            .filter { it.isNotEmpty() }
            .take(8)
            .forEach { notes.put(it) }
        return JSONObject()
            .put("kind", kind)
            .put("version", update.version)
            .put("notes", notes)
            .put("url", if (kind == "page") update.page ?: "" else Updater.releasePage(update))
            .toString()
    }

    /** The page asked for it from the update sheet; the same swap a check that found it performs. */
    fun applyPage(url: String, version: String) = write(url, version, quiet = false)

    /**
     * A page update nobody asked for. It goes in at once, except while a day is open: the screen is
     * about to be replaced, and a half-written entry is worth more than the few seconds it saves.
     * The next return to the journal takes it instead, because the wait is cleared.
     */
    private fun takePage(url: String, version: String) {
        if (!::web.isInitialized) {
            write(url, version, quiet = true)
            return
        }
        web.evaluateJavascript("(window.journalEditing&&journalEditing())?'y':'n'") { answer ->
            if (answer != null && answer.contains("y")) {
                lastCheck = 0L
            } else {
                write(url, version, quiet = true)
            }
        }
    }

    /**
     * 2.3 - Is a day open? Only the page knows, so it is asked. A quiet update uses this to
     * stay silent while someone is writing: the file is already saved, so saying so can wait.
     */
    private fun editing(and: (Boolean) -> Unit) {
        if (!::web.isInitialized) {
            and(false)
            return
        }
        web.evaluateJavascript("(window.journalEditing&&journalEditing())?'y':'n'") { answer ->
            and(answer != null && answer.contains("y"))
        }
    }

    /**
     * Fetch the page a release published and put it in place. Nothing is installed and no package is
     * touched: this writes one file into the app's own storage and loads it.
     */
    private fun write(url: String, version: String, quiet: Boolean) {
        Thread {
            val bytes = Updater.download(url)
            val saved = bytes != null && PageStore.save(this, bytes, version)
            runOnUiThread {
                if (saved) {
                    if (quiet) {
                        // 2.3 - A QUIET UPDATE WAITS FOR THE NEXT START. Loading the page here is what
                        // made the journal blink and begin again a second after it opened - the moment
                        // someone had started to type - and the fresh screen then put its What's New
                        // sheet over the keyboard. The file is already in place, so the next start draws
                        // it: nothing on screen is replaced under a pen.
                        editing { busy ->
                            if (!busy) eval("JR&&JR.toast('UJournal $version opens next time')")
                        }
                    } else {
                        loadPage()
                        main.postDelayed({ eval("JR&&JR.toast('Updated to $version')") }, 1500)
                    }
                } else {
                    // Remembered before it is reported: the next launch must not ask for the same
                    // file again, whether or not anyone saw the toast.
                    rememberPageFailure(version)
                    if (!quiet) eval("JR&&JR.toast('That update did not arrive in one piece')")
                }
            }
        }.start()
    }

    /** Where a build that changed the shell is fetched from: the browser, or the Play listing. */
    fun openRelease(version: String) {
        if (Updater.fromPlay(this)) {
            Updater.openStore(this)
            return
        }
        try {
            startActivity(
                Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("https://github.com/${BuildConfig.GITHUB_REPO}/releases/tag/v$version")
                )
            )
        } catch (e: Exception) {
            eval("JR&&JR.toast('No browser on this phone to open the release')")
        }
    }

    // ---- the bars ----

    /**
     * From Android 15 the system draws every app edge to edge and there is no opt-out at API 36, so
     * the page is padded by the bars and the keyboard instead of being drawn under them. Below API
     * 30 nothing forces it, and the layout keeps the insets itself.
     */
    private fun bars() {
        window.statusBarColor = BG
        window.navigationBarColor = BG_BAR
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.setDecorFitsSystemWindows(false)
            frame.setOnApplyWindowInsetsListener { view, insets ->
                val bars = insets.getInsets(
                    WindowInsets.Type.systemBars() or WindowInsets.Type.ime()
                )
                view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
                insets
            }
        }
    }

    private companion object {
        /** How long a page gets to draw before the bundled copy is put back. */
        const val WATCHDOG = 9000L
        /** Coming back to the journal asks again only after this long, not on every glance. */
        const val CHECK_EVERY = 10 * 60 * 1000L
        const val REQ_PICK = 41
        const val REQ_MIC = 42
        /** Save a backup, read one back. */
        const val REQ_SAVE = 43
        const val REQ_OPEN = 44
        /** Save a file of birthdays, read one back. */
        const val REQ_SAVE_BDAYS = 45
        const val REQ_OPEN_BDAYS = 46
        /** Ask Android 13+ to let UJournal post event and birthday reminders. */
        const val REQ_NOTIFY = 47
        /** A list of birthdays is tiny; the same file from FamTM carries photos, so this is a ceiling. */
        const val MAX_BDAYS = 16L * 1024 * 1024
        /** The marker a backup carries at its root. */
        const val MANIFEST = "ujournal-backup.json"
        /** A shelf large enough to need more than this is not one this app wrote. */
        const val MAX_RESTORE = 512L * 1024 * 1024
        /** Where an app offer already seen is remembered, so a launch cannot repeat it. */
        const val UPDATES = "updates"
        const val OFFERED = "offered"
        /** A screen version that was tried and refused, and when it was. */
        const val FAILED = "page-failed"
        const val FAILED_AT = "page-failed-at"
        /** A refused screen is retried by a check of its own only after this long. */
        const val RETRY_PAGE = 6 * 60 * 60 * 1000L
    }
}
