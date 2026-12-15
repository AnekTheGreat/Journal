package app.ujournal

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.media.ExifInterface
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

/**
 * 2.9.6 - SMALL COPIES FOR THE SCREEN.
 *
 * The screen used to point every thumbnail at the photo file itself, so a list with a few 12 MP
 * photos asked Android to hold a few hundred megabytes of decoded pixels just to draw 64-pixel
 * squares. That is what shut the page's process down, and the journal seemed to crash. The page is
 * given two small JPEGs per photo instead: a thumbnail for the list and the grid, and a copy no
 * wider than a phone screen for the viewer. The original is never decoded into the page again.
 *
 * The copies live in the app's cache, which Android may empty whenever it needs the space; a
 * missing copy is simply made again. A copy that is being written goes to a temporary name first
 * and is renamed when it is complete, so the page never sees half an image.
 */
internal object Thumbs {

    /** The biggest side of a thumbnail in the list or the day's grid. */
    private const val THUMB = 320

    /** The biggest side of the copy the photo viewer draws: sharp on a phone, a fraction of the memory. */
    private const val VIEW = 1600

    /** One picture at a time, behind the screen, so a big day never holds up the journal. */
    private val worker = Executors.newSingleThreadExecutor { r ->
        Thread(r, "ujournal-images").apply { isDaemon = true }
    }

    /** Pictures already waiting or being made, so two calls cannot queue the same one twice. */
    private val queued = ConcurrentHashMap.newKeySet<String>()

    /** Pictures this phone could not decode, so a broken file is not tried again on every redraw. */
    private val failed = ConcurrentHashMap.newKeySet<String>()

    private fun dir(ctx: Context) = File(ctx.cacheDir, "images")

    private fun key(src: File, kind: String, max: Int): String {
        val raw = src.absolutePath + "|" + src.length() + "|" + src.lastModified() + "|" + max
        return kind + "_" + Integer.toHexString(raw.hashCode()) + "_" + max + ".jpg"
    }

    private fun target(ctx: Context, src: File, kind: String, max: Int) = File(dir(ctx), key(src, kind, max))

    private fun ready(f: File): Boolean = f.isFile && f.length() > 0L

    /** The small copy for the list and the grid, or null while it has not been made yet. */
    fun thumb(ctx: Context, src: File): File? =
        if (!src.isFile) null else target(ctx, src, "t", THUMB).takeIf { ready(it) }

    /** The screen-sized copy for the viewer, or null while it has not been made yet. */
    fun view(ctx: Context, src: File): File? =
        if (!src.isFile) null else target(ctx, src, "v", VIEW).takeIf { ready(it) }

    /** True while either copy of [src] is missing and the file has not already failed. */
    fun missing(ctx: Context, src: File): Boolean =
        src.isFile && src.absolutePath !in failed &&
            (!ready(target(ctx, src, "t", THUMB)) || !ready(target(ctx, src, "v", VIEW)))

    /** Make both copies now, on the calling thread. Used when a photo is opened before the queue reached it. */
    fun ensure(ctx: Context, src: File) {
        if (src.isFile && src.absolutePath !in failed) runCatching { write(ctx.applicationContext, src) }
    }

    /**
     * Make the missing copies of [sources] one after another on the worker, then run [done] once.
     * Nothing is queued when every copy is already there, so a redraw never starts a new batch.
     */
    fun enqueue(ctx: Context, sources: List<File>, done: () -> Unit) {
        val app = ctx.applicationContext
        val work = sources.filter { src -> missing(app, src) && queued.add(src.absolutePath) }
        if (work.isEmpty()) return
        worker.execute {
            try {
                work.forEach { src ->
                    runCatching { write(app, src) }
                    queued.remove(src.absolutePath)
                }
            } finally {
                runCatching { done() }
            }
        }
    }

    @Synchronized
    private fun write(ctx: Context, src: File) {
        val d = dir(ctx).apply { mkdirs() }
        val t = File(d, key(src, "t", THUMB))
        val v = File(d, key(src, "v", VIEW))
        if (!ready(t)) save(src, t, THUMB)
        if (!ready(v)) save(src, v, VIEW)
        // A file that still has no copy is not decoded again on every redraw.
        if (!ready(t) || !ready(v)) failed.add(src.absolutePath)
    }

    /** Decode [src] at the smallest size that still fills [max], turn it the way the camera meant, and save a JPEG. */
    private fun save(src: File, dest: File, max: Int) {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(src.absolutePath, bounds)
        val w = bounds.outWidth
        val h = bounds.outHeight
        if (w <= 0 || h <= 0) return
        var sample = 1
        while (maxOf(w, h) / (sample * 2) >= max) sample *= 2
        val type = bounds.outMimeType ?: ""
        val alpha = type == "image/png" || type == "image/webp"
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            // A photograph has no transparency, and half the bytes per pixel is half the memory.
            inPreferredConfig = if (alpha) Bitmap.Config.ARGB_8888 else Bitmap.Config.RGB_565
        }
        val decoded = BitmapFactory.decodeFile(src.absolutePath, opts) ?: return
        var out = turn(src, decoded)
        val scale = minOf(1f, max.toFloat() / maxOf(out.width, out.height))
        if (scale < 1f) {
            val sw = maxOf(1, Math.round(out.width * scale))
            val sh = maxOf(1, Math.round(out.height * scale))
            val scaled = Bitmap.createScaledBitmap(out, sw, sh, true)
            if (scaled !== out) {
                out.recycle()
                out = scaled
            }
        }
        var flat = out
        if (alpha) {
            // JPEG has no transparency, so the paper tone shows through a transparent PNG.
            val paper = Bitmap.createBitmap(out.width, out.height, Bitmap.Config.RGB_565)
            val canvas = Canvas(paper)
            canvas.drawColor(Color.parseColor("#F4EBDD"))
            canvas.drawBitmap(out, 0f, 0f, null)
            out.recycle()
            flat = paper
        }
        try {
            val tmp = File.createTempFile("img", ".tmp", dest.parentFile)
            val saved = tmp.outputStream().use { flat.compress(Bitmap.CompressFormat.JPEG, 84, it) }
            if (!saved) {
                tmp.delete()
                return
            }
            if (dest.exists()) dest.delete()
            if (!tmp.renameTo(dest)) tmp.delete()
        } finally {
            runCatching { flat.recycle() }
        }
    }

    /** Turn a photo according to the camera's EXIF marker; a BitmapFactory decode ignores it. */
    private fun turn(src: File, bmp: Bitmap): Bitmap {
        val degrees = try {
            when (
                ExifInterface(src.absolutePath).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            ) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        } catch (e: Exception) {
            0f
        }
        if (degrees == 0f) return bmp
        return try {
            val m = Matrix().apply { postRotate(degrees) }
            val turned = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
            if (turned !== bmp) bmp.recycle()
            turned
        } catch (e: Exception) {
            bmp
        }
    }
}
