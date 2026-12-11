package app.starshore

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class TrashTest {
    private class Env {
        val root: File = Files.createTempDirectory("sd").toFile().canonicalFile
        val trashDir = File(Files.createTempDirectory("trash").toFile().canonicalFile, "t")
        var clock = 1_000_000L
        val guard = PathGuard(listOf(root.path))
        fun trash(
            mover: (File, File) -> Boolean = { a, b -> a.renameTo(b) },
            copier: (File, File) -> Unit = { a, b -> Trash.copyFile(a, b) }
        ) = Trash(trashDir, guard, { clock }, 7L * 24 * 3600 * 1000, mover, copier)

        fun file(rel: String, text: String): File =
            File(root, rel).also { it.parentFile.mkdirs(); it.writeText(text) }
    }

    @Test
    fun moveThenRestoreKeepsContent() {
        val e = Env()
        val f = e.file("DCIM/foto.jpg", "isi foto")
        val t = e.trash()
        val r = t.moveToTrash(listOf(f))
        assertEquals(1, r.moved.size)
        assertEquals(0, r.failed.size)
        assertEquals(8L, r.bytes)
        assertFalse(f.exists())
        assertEquals(8L, t.usedBytes())
        val back = t.restoreAll()
        assertEquals(listOf(f.path), back.restored)
        assertEquals("isi foto", f.readText())
        assertEquals(0, t.count())
    }

    @Test
    fun restoreNeverOverwritesExistingFile() {
        val e = Env()
        val f = e.file("a/doc.txt", "lama")
        val t = e.trash()
        t.moveToTrash(listOf(f))
        f.writeText("baru")
        val back = t.restoreAll()
        assertEquals("baru", f.readText())
        val restored = File(back.restored.single())
        assertEquals("doc (1).txt", restored.name)
        assertEquals("lama", restored.readText())
    }

    @Test
    fun restoreRecreatesDeletedParentFolder() {
        val e = Env()
        val f = e.file("x/y/z.bin", "data")
        val t = e.trash()
        t.moveToTrash(listOf(f))
        File(e.root, "x").deleteRecursively()
        t.restoreAll()
        assertEquals("data", f.readText())
    }

    @Test
    fun outsideRootDirectoriesAndMissingAreRejected() {
        val e = Env()
        val outside = Files.createTempDirectory("out").toFile().canonicalFile
        val o = File(outside, "o.txt").also { it.writeText("x") }
        val dir = File(e.root, "folder").also { it.mkdirs() }
        val t = e.trash()
        val r = t.moveToTrash(listOf(o, dir, File(e.root, "tidak-ada.txt")))
        assertEquals(0, r.moved.size)
        assertEquals(3, r.failed.size)
        assertTrue(o.exists())
        assertTrue(dir.exists())
    }

    @Test
    fun rootItselfCannotBeTrashed() {
        val e = Env()
        val r = e.trash().moveToTrash(listOf(e.root))
        assertEquals(0, r.moved.size)
        assertTrue(e.root.exists())
    }

    @Test
    fun symlinkIsRejected() {
        val e = Env()
        val outside = Files.createTempDirectory("out").toFile().canonicalFile
        val real = File(outside, "real.txt").also { it.writeText("x") }
        val link = File(e.root, "link.txt")
        try {
            Files.createSymbolicLink(link.toPath(), real.toPath())
        } catch (ex: Exception) {
            return
        }
        val r = e.trash().moveToTrash(listOf(link))
        assertEquals(0, r.moved.size)
        assertTrue(real.exists())
    }

    @Test
    fun purgeExpiredOnlyRemovesOldEntries() {
        val e = Env()
        val old = e.file("old.txt", "aaaa")
        val fresh = e.file("fresh.txt", "bb")
        val keep = e.file("keep.txt", "untouched")
        val t = e.trash()
        t.moveToTrash(listOf(old))
        e.clock += 6L * 24 * 3600 * 1000
        t.moveToTrash(listOf(fresh))
        e.clock += 2L * 24 * 3600 * 1000 // old: 8 hari, fresh: 2 hari
        val freed = t.purgeExpired()
        assertEquals(4L, freed)
        assertEquals(listOf(fresh.path), t.entries().map { it.originalPath })
        assertEquals("untouched", keep.readText())
        assertEquals(2L, t.usedBytes())
    }

    @Test
    fun indexSurvivesNewInstanceAndIgnoresGarbage() {
        val e = Env()
        val f = e.file("tab\tdan baru\nbaris/a%20b+c.txt", "isi")
        val t1 = e.trash()
        t1.moveToTrash(listOf(f))
        File(e.trashDir, "index.tsv").appendText("sampah tanpa tab\nx\ty\tz\tw\n\t1\t1\tzzz\n")
        val t2 = e.trash()
        assertEquals(1, t2.count())
        assertEquals(f.absolutePath, t2.entries().single().originalPath)
        t2.restoreAll()
        assertEquals("isi", f.readText())
    }

    @Test
    fun unicodeFileNamesRoundTrip() {
        // Nama non-ASCII hanya bisa dibuat bila JVM memakai encoding path UTF-8.
        if (!System.getProperty("sun.jnu.encoding", "").contains("UTF", ignoreCase = true)) return
        val e = Env()
        val f = e.file("Foto liburan/\u00e9\u4e2d\u6587 \uD83D\uDE00.jpg", "isi")
        val t = e.trash()
        assertEquals(1, t.moveToTrash(listOf(f)).moved.size)
        assertEquals(f.absolutePath, t.entries().single().originalPath)
        t.restoreAll()
        assertEquals("isi", f.readText())
    }

    @Test
    fun entryWithMissingStoredFileIsHiddenAndReported() {
        val e = Env()
        val f = e.file("a.txt", "abc")
        val t = e.trash()
        val id = t.moveToTrash(listOf(f)).moved.single().id
        File(e.trashDir, "files/$id").delete()
        assertEquals(0, t.count())
        assertEquals(0L, t.usedBytes())
        val r = t.restore(id)
        assertEquals(0, r.restored.size)
    }

    @Test
    fun emptyAllRemovesEverythingInTrashOnly() {
        val e = Env()
        val a = e.file("a.txt", "1234")
        val b = e.file("b.txt", "56")
        val other = e.file("tetap.txt", "aman")
        val t = e.trash()
        t.moveToTrash(listOf(a, b))
        File(e.trashDir, "files/sisa-crash").writeText("sisa")
        val freed = t.purge()
        assertEquals(6L, freed)
        assertEquals(0, t.count())
        assertEquals(0, File(e.trashDir, "files").listFiles()!!.size)
        assertEquals("aman", other.readText())
    }

    @Test
    fun copyFallbackVerifiesAndMoves() {
        val e = Env()
        val f = e.file("v.mp4", "video-bytes".repeat(5000))
        val t = e.trash(mover = { _, _ -> false }) // paksa jalur salin (beda volume)
        val r = t.moveToTrash(listOf(f))
        assertEquals(1, r.moved.size)
        assertFalse(f.exists())
        val back = t.restoreAll()
        assertEquals(1, back.restored.size)
        assertEquals("video-bytes".repeat(5000), f.readText())
    }

    @Test
    fun corruptCopyKeepsOriginalAndReportsFailure() {
        val e = Env()
        val f = e.file("v.mp4", "video-bytes".repeat(100))
        val t = e.trash(
            mover = { _, _ -> false },
            copier = { a, b -> b.writeBytes(a.readBytes().copyOf(10)) } // salinan terpotong
        )
        val r = t.moveToTrash(listOf(f))
        assertEquals(0, r.moved.size)
        assertEquals(1, r.failed.size)
        assertTrue(f.exists())
        assertEquals("video-bytes".repeat(100), f.readText())
        assertEquals(0, t.count())
        assertEquals(0, File(e.trashDir, "files").listFiles()!!.size)
    }

    @Test
    fun copierThatThrowsKeepsOriginal() {
        val e = Env()
        val f = e.file("a.bin", "abc")
        val t = e.trash(mover = { _, _ -> false }, copier = { _, _ -> throw java.io.IOException("disk penuh") })
        val r = t.moveToTrash(listOf(f))
        assertEquals(0, r.moved.size)
        assertTrue(f.exists())
    }

    @Test
    fun sameNameFromDifferentFoldersDoesNotCollide() {
        val e = Env()
        val a = e.file("a/x.txt", "A")
        val b = e.file("b/x.txt", "B")
        val t = e.trash()
        t.moveToTrash(listOf(a, b))
        assertEquals(2, t.count())
        t.restoreAll()
        assertEquals("A", a.readText())
        assertEquals("B", b.readText())
    }

    @Test
    fun movingTheSameFileTwiceFailsTheSecondTime() {
        val e = Env()
        val f = e.file("a.txt", "abc")
        val t = e.trash()
        assertEquals(1, t.moveToTrash(listOf(f)).moved.size)
        val again = t.moveToTrash(listOf(f))
        assertEquals(0, again.moved.size)
        assertEquals(1, again.failed.size)
        assertEquals(1, t.count())
    }

    @Test
    fun restoreOfTargetThatMovedIntoSymlinkIsRejected() {
        val e = Env()
        val f = e.file("d/a.txt", "abc")
        val t = e.trash()
        t.moveToTrash(listOf(f))
        val outside = Files.createTempDirectory("out").toFile().canonicalFile
        File(e.root, "d").deleteRecursively()
        try {
            Files.createSymbolicLink(File(e.root, "d").toPath(), outside.toPath())
        } catch (ex: Exception) {
            return
        }
        val r = t.restoreAll()
        assertEquals(0, r.restored.size)
        assertEquals(0, outside.listFiles()!!.size)
        assertEquals(1, t.count())
    }

    @Test
    fun sameFileTwiceInOneCallMovesOnceAndReportsOneFailure() {
        val e = Env()
        val f = e.file("a.txt", "abc")
        val t = e.trash()
        val r = t.moveToTrash(listOf(f, f))
        assertEquals(1, r.moved.size)
        assertEquals(1, r.failed.size)
        assertEquals(1, t.count())
        t.restoreAll()
        assertEquals("abc", f.readText())
    }

    @Test
    fun partialFailureInsideOneChunkOnlyDropsFailedEntries() {
        val e = Env()
        val good = (1..5).map { e.file("g$it.txt", "ok$it") }
        val bad = (1..3).map { e.file("bad$it.txt", "no$it") }
        val t = e.trash(
            mover = { a, b -> if (a.name.startsWith("bad")) false else a.renameTo(b) },
            copier = { a, b -> if (a.name.startsWith("bad")) throw java.io.IOException("x") else Trash.copyFile(a, b) }
        )
        val r = t.moveToTrash(good + bad)
        assertEquals(5, r.moved.size)
        assertEquals(3, r.failed.size)
        assertEquals(5, t.count())
        for (b in bad) assertTrue(b.exists())
        for (g in good) assertFalse(g.exists())
        val t2 = e.trash()
        assertEquals(5, t2.count())
        t2.restoreAll()
        for ((i, g) in good.withIndex()) assertEquals("ok${i + 1}", g.readText())
    }

    @Test
    fun largeBatchSpansSeveralChunksAndStaysFast() {
        val e = Env()
        val files = (1..2500).map { e.file("thumbs/t$it.dat", "d") }
        val t = e.trash()
        val start = System.nanoTime()
        val r = t.moveToTrash(files)
        val ms = (System.nanoTime() - start) / 1_000_000
        assertEquals(2500, r.moved.size)
        assertEquals(2500, t.count())
        assertTrue("terlalu lambat: $ms ms", ms < 20_000)
        assertEquals(2500, t.restoreAll().restored.size)
    }

    @Test
    fun daysLeftCountsDownAndNeverGoesNegative() {
        val e = Env()
        val f = e.file("a.txt", "abc")
        val t = e.trash()
        val entry = t.moveToTrash(listOf(f)).moved.single()
        val day = 24L * 3600 * 1000
        assertEquals(7, t.daysLeft(entry))
        e.clock += 2 * day
        assertEquals(5, t.daysLeft(entry))
        e.clock += day / 2
        assertEquals(5, t.daysLeft(entry)) // 4,5 hari lagi dibulatkan ke atas
        e.clock += 5 * day
        assertEquals(0, t.daysLeft(entry))
    }

    @Test
    fun dotNomediaIsCreated() {
        val e = Env()
        val f = e.file("a.txt", "abc")
        e.trash().moveToTrash(listOf(f))
        assertNotNull(File(e.trashDir, ".nomedia").takeIf { it.exists() })
    }

    @Test
    fun manyFilesKeepOrderAndUniqueIds() {
        val e = Env()
        val files = (1..200).map { e.file("m/f$it.txt", "x$it") }
        val t = e.trash()
        val r = t.moveToTrash(files)
        assertEquals(200, r.moved.size)
        assertEquals(200, r.moved.map { it.id }.toSet().size)
        t.restoreAll()
        for ((i, f) in files.withIndex()) assertEquals("x${i + 1}", f.readText())
    }
}
