package com.jeiel85.daybits.data.storage

import java.io.File

/**
 * Writes [target] through a sibling temp file so a failed or interrupted write never
 * destroys the previous contents of [target] or leaves a truncated file at that path.
 *
 * [write] receives the temp file and returns true when it produced a complete output.
 * On success the temp file replaces [target]; on failure (false or an exception) the temp
 * file is deleted and [target] is left untouched. Exceptions from [write] are rethrown.
 */
object AtomicFileReplace {

    fun replace(target: File, write: (tmp: File) -> Boolean): Boolean {
        val dir = target.absoluteFile.parentFile
            ?: throw IllegalArgumentException("Target has no parent directory: $target")
        if (!dir.exists() && !dir.mkdirs()) {
            throw java.io.IOException("Cannot create directory ${dir.absolutePath}")
        }
        val tmp = File(dir, "${target.name}.tmp")
        if (tmp.exists()) tmp.delete()

        val ok = try {
            write(tmp)
        } catch (t: Throwable) {
            tmp.delete()
            throw t
        }
        if (!ok || !tmp.isFile || tmp.length() == 0L) {
            tmp.delete()
            return false
        }

        // On Android (Linux) rename(2) atomically replaces an existing file. Some
        // filesystems refuse to rename over an existing file, so fall back to delete+rename.
        if (tmp.renameTo(target)) return true
        if (target.exists() && !target.delete()) {
            tmp.delete()
            throw java.io.IOException("Cannot replace ${target.absolutePath}")
        }
        if (tmp.renameTo(target)) return true
        tmp.delete()
        throw java.io.IOException("Cannot move ${tmp.absolutePath} to ${target.absolutePath}")
    }
}
