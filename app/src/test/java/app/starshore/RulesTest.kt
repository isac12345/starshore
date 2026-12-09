package app.starshore

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class RulesTest {
    private fun item(
        key: String,
        bytes: Long,
        locked: Boolean = false,
        files: List<File> = emptyList()
    ) = Item(key, key, "", bytes, files, true, locked)

    @Test
    fun lockedAndAdvancedNeverSelected() {
        val list = listOf(
            item("cache", 100),
            item("corpse", 50, locked = true),
            item("log", 70),
            item("trim", 0),
            item("dup", 30, files = listOf(File("a")))
        )
        assertEquals(listOf("cache", "dup"), Rules.safeSelection(list).map { it.key })
    }

    @Test
    fun cleanableSumsOnlySafe() {
        val list = listOf(
            item("cache", 100),
            item("dup", 30, files = listOf(File("a"))),
            item("log", 70),
            item("corpse", 50, locked = true)
        )
        assertEquals(130L, Rules.cleanable(list))
    }

    @Test
    fun emptyFolderStillCountsAsWork() {
        val list = listOf(item("empty", 0, files = listOf(File("dir"))))
        assertTrue(Rules.safeSelection(list).isNotEmpty())
    }
}
