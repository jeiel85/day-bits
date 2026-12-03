package com.jeiel85.daybits

import com.jeiel85.daybits.data.storage.AtomicFileReplace
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException

class AtomicFileReplaceTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private fun target(content: String? = null): File {
        val f = File(tmp.root, "VLOG_2026-12-03.mp4")
        if (content != null) f.writeText(content)
        return f
    }

    private fun leftovers(dir: File) = dir.listFiles()!!.map { it.name }.filter { it.endsWith(".tmp") }

    @Test
    fun successReplacesExistingFile() {
        val out = target("old vlog")
        val ok = AtomicFileReplace.replace(out) { it.writeText("new vlog"); true }
        assertTrue(ok)
        assertEquals("new vlog", out.readText())
        assertTrue(leftovers(tmp.root).isEmpty())
    }

    @Test
    fun successCreatesMissingFile() {
        val out = target()
        assertTrue(AtomicFileReplace.replace(out) { it.writeText("vlog"); true })
        assertEquals("vlog", out.readText())
    }

    @Test
    fun failedWriteKeepsPreviousFileAndRemovesPartialOutput() {
        val out = target("old vlog")
        val ok = AtomicFileReplace.replace(out) { it.writeText("trunc"); false }
        assertFalse(ok)
        assertEquals("old vlog", out.readText())
        assertTrue(leftovers(tmp.root).isEmpty())
    }

    @Test
    fun exceptionDuringWriteKeepsPreviousFileAndPropagates() {
        val out = target("old vlog")
        try {
            AtomicFileReplace.replace(out) {
                it.writeText("partial")
                throw IOException("No space left on device")
            }
            fail("expected IOException")
        } catch (e: IOException) {
            assertEquals("No space left on device", e.message)
        }
        assertEquals("old vlog", out.readText())
        assertTrue(leftovers(tmp.root).isEmpty())
    }

    @Test
    fun emptyOutputIsTreatedAsFailure() {
        val out = target("old vlog")
        val ok = AtomicFileReplace.replace(out) { it.createNewFile(); true }
        assertFalse(ok)
        assertEquals("old vlog", out.readText())
    }

    @Test
    fun staleTempFromEarlierCrashIsNotReused() {
        val out = target("old vlog")
        File(tmp.root, "${out.name}.tmp").writeText("stale garbage from a killed process")
        val ok = AtomicFileReplace.replace(out) { t ->
            assertFalse("temp must start empty", t.exists())
            t.writeText("fresh"); true
        }
        assertTrue(ok)
        assertEquals("fresh", out.readText())
    }
}
