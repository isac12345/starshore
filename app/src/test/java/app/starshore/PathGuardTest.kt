package app.starshore

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class PathGuardTest {
    private fun tmp(): File = Files.createTempDirectory("guard").toFile().canonicalFile

    @Test
    fun insideRootIsSafe() {
        val root = tmp()
        val f = File(root, "a/b.txt").also { it.parentFile.mkdirs(); it.writeText("x") }
        val g = PathGuard(listOf(root.path))
        assertTrue(g.isSafe(f))
        assertTrue(g.isSafeChild(f))
    }

    @Test
    fun outsideRootIsRejected() {
        val root = tmp()
        val other = tmp()
        val f = File(other, "x.txt").also { it.writeText("x") }
        assertFalse(PathGuard(listOf(root.path)).isSafe(f))
    }

    @Test
    fun rootItselfIsSafeButNotSafeChild() {
        val root = tmp()
        val g = PathGuard(listOf(root.path))
        assertTrue(g.isSafe(root))
        assertFalse(g.isSafeChild(root))
    }

    @Test
    fun prefixSiblingIsNotInsideRoot() {
        val parent = tmp()
        val root = File(parent, "sdcard").also { it.mkdirs() }
        val evil = File(parent, "sdcard2").also { it.mkdirs() }
        val f = File(evil, "x.txt").also { it.writeText("x") }
        assertFalse(PathGuard(listOf(root.path)).isSafe(f))
    }

    @Test
    fun relativeDotDotIsRejected() {
        val root = tmp()
        File(root, "a").mkdirs()
        val outside = tmp()
        val f = File(outside, "z.txt").also { it.writeText("x") }
        val sneaky = File(root, "a/../../" + outside.name + "/z.txt")
        assertFalse(PathGuard(listOf(root.path)).isSafe(sneaky))
        assertTrue(f.exists())
    }

    @Test
    fun symlinkIsRejected() {
        val root = tmp()
        val outside = tmp()
        val target = File(outside, "secret.txt").also { it.writeText("x") }
        val link = File(root, "link.txt")
        try {
            Files.createSymbolicLink(link.toPath(), target.toPath())
        } catch (e: Exception) {
            return // sistem tanpa symlink: lewati
        }
        assertFalse(PathGuard(listOf(root.path)).isSafe(link))
    }

    @Test
    fun fileUnderSymlinkedDirIsRejected() {
        val root = tmp()
        val outside = tmp()
        File(outside, "d").mkdirs()
        File(outside, "d/f.txt").writeText("x")
        val link = File(root, "dirlink")
        try {
            Files.createSymbolicLink(link.toPath(), File(outside, "d").toPath())
        } catch (e: Exception) {
            return
        }
        assertFalse(PathGuard(listOf(root.path)).isSafe(File(link, "f.txt")))
    }
}
