package com.nova.studio

import android.content.Context
import android.graphics.Typeface
import java.io.File

/**
 * Text fonts: a few bundled Arabic families (SIL Open Font License, see
 * assets/fonts/OFL.txt) plus anything the user imports from their own files.
 * Imported fonts are copied into the app's private storage, so they keep working
 * after a restart and never need the network.
 */
object Fonts {

    class Entry(val id: String, val labelAr: String, val labelEn: String, val asset: String?)

    val bundled = listOf(
        Entry("", "النظام", "System", null),
        Entry("amiri", "أميري", "Amiri", "fonts/Amiri-Regular.ttf"),
        Entry("amiri-bold", "أميري عريض", "Amiri Bold", "fonts/Amiri-Bold.ttf"),
        Entry("cairo", "القاهرة", "Cairo", "fonts/Cairo.ttf")
    )

    private val cache = HashMap<String, Typeface>()

    private fun dir(ctx: Context): File = File(ctx.filesDir, "fonts").apply { mkdirs() }

    fun label(id: String): String {
        bundled.firstOrNull { it.id == id }?.let { return Ui.t(it.labelAr, it.labelEn) }
        return id.substringAfterLast(':').ifEmpty { Ui.t("خط", "Font") }
    }

    fun typeface(ctx: Context, id: String): Typeface? {
        if (id.isEmpty()) return null
        cache[id]?.let { return it }
        val tf = try {
            val bundledEntry = bundled.firstOrNull { it.id == id }
            if (bundledEntry?.asset != null) {
                Typeface.createFromAsset(ctx.assets, bundledEntry.asset)
            } else {
                val f = File(dir(ctx), id.substringAfterLast(':'))
                if (f.exists()) Typeface.createFromFile(f) else null
            }
        } catch (t: Throwable) {
            null
        }
        if (tf != null) cache[id] = tf
        return tf
    }

    /** Copies a user-chosen font file in and returns its id, or null when unusable. */
    fun import(ctx: Context, name: String, bytes: ByteArray): String? {
        val safe = name.substringAfterLast('/').ifEmpty { "font.ttf" }
        if (!safe.lowercase().endsWith(".ttf") && !safe.lowercase().endsWith(".otf")) return null
        val f = File(dir(ctx), safe)
        f.writeBytes(bytes)
        val probe = try { Typeface.createFromFile(f) } catch (t: Throwable) { null } ?: return null
        cache["user:" + safe] = probe
        return "user:" + safe
    }

    fun imported(ctx: Context): List<Pair<String, String>> =
        dir(ctx).listFiles()?.filter { it.isFile }?.map { "user:" + it.name to it.name } ?: emptyList()
}
