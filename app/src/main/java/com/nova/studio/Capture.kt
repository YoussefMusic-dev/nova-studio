package com.nova.studio

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File

/**
 * Camera capture. The camera app writes into our own cache through a
 * FileProvider, so nothing outside the app's private storage is touched and no
 * storage permission is needed on any Android version.
 */
object Capture {

    /** Authority declared for the FileProvider in the manifest. */
    fun authority(ctx: Context): String = ctx.packageName + ".fileprovider"

    private fun dir(ctx: Context): File = File(ctx.cacheDir, "captures").apply { mkdirs() }

    /** A fresh destination for the camera app, as a content:// URI it can write. */
    fun newImageUri(ctx: Context): Uri {
        val file = File(dir(ctx), "capture-" + System.currentTimeMillis() + ".jpg")
        return FileProvider.getUriForFile(ctx, authority(ctx), file)
    }

    /** The file behind a capture URI, for decoding. */
    fun fileFor(ctx: Context, uri: Uri): File? {
        val name = uri.lastPathSegment ?: return null
        val f = File(dir(ctx), name)
        return if (f.exists()) f else null
    }

    /** Drops captures older than [keepMillis] so the cache does not grow forever. */
    fun prune(ctx: Context, keepMillis: Long = 24L * 60L * 60L * 1000L, now: Long = System.currentTimeMillis()) {
        val cutoff = now - keepMillis
        dir(ctx).listFiles()?.forEach { f -> if (f.lastModified() < cutoff) f.delete() }
    }
}
