package com.bysnstudio.versealarm.data

import android.content.Context
import android.media.RingtoneManager
import android.net.Uri
import android.util.Log
import java.io.File

/**
 * Chosen alarm sounds, copied into the app. The original may be unreadable before the first unlock, or get deleted; the copy
 * always plays.
 */
object Sounds {
    private const val MAX_BYTES = 30L * 1024 * 1024
    private fun folder(context: Context) = File(context.earlyStorage().filesDir, "sounds").apply { mkdirs() }

    fun file(context: Context, name: String) = File(folder(context), name)

    /** Returns the copy's file name and the sound's title, or null if it can't be read. Not for the main thread. */
    fun import(context: Context, uri: Uri): Pair<String, String>? {
        val name = "s" + Integer.toHexString(uri.toString().hashCode())
        val partial = file(context, "$name.part")
        return try {
            context.contentResolver.openInputStream(uri)!!.use { from ->
                partial.outputStream().use { to ->
                    val buffer = ByteArray(64 * 1024)
                    var total = 0L
                    while (true) {
                        val n = from.read(buffer)
                        if (n < 0) break
                        total += n
                        if (total > MAX_BYTES) return null
                        to.write(buffer, 0, n)
                    }
                    if (total == 0L) return null
                }
            }
            if (!partial.renameTo(file(context, name))) return null
            name to (RingtoneManager.getRingtone(context, uri)?.getTitle(context) ?: "Phone sound")
        } catch (e: Exception) {
            Log.e("Sounds", "Can't copy the sound", e)
            null
        } finally {
            partial.delete()
        }
    }

    fun deleteUnused(context: Context, used: Set<String>) {
        folder(context).listFiles()?.filter { it.name !in used }?.forEach { it.delete() }
    }
}
