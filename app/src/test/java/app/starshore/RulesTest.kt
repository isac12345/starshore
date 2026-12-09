package app.starshore

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class RulesTest {
    private fun item(
        key: String,
        bytes: Long,
        locked: Boolean = false,
        files: List<File> = emptyList(),
        checked: Boolean = true
    ) = Item(key, key, "", bytes, files, checked, locked)

    private val a = listOf(File("a"))

    @Test
    fun yellowAndUnknownNeverInSafeSelection() {
        val list = listOf(
            item("cache", 100),
            item("corpse", 50, files = a),
            item("dup", 30, files = a),
            item("apknew", 10, files = a),
            item("log", 70),
            item("trim", 0),
            item("tidak-dikenal", 99, files = a)
        )
        assertEquals(listOf("cache"), Rules.safeSelection(list).map { it.key })
    }

    @Test
    fun greenCategories() {
        val list = listOf(
            item("cache", 100),
            item("junk", 5, files = a),
            item("apk", 7, files = a),
            item("empty", 0, files = a)
        )
        assertEquals(listOf("cache", "junk", "apk", "empty"), Rules.safeSelection(list).map { it.key })
    }

    @Test
    fun lockedGreenIsNotSelected() {
        assertTrue(Rules.safeSelection(listOf(item("cache", 100, locked = true))).isEmpty())
    }

    @Test
    fun emptyGreenHasNoWork() {
        assertTrue(Rules.safeSelection(listOf(item("junk", 0), item("apk", 0))).isEmpty())
    }

    @Test
    fun emptyFolderCountsAsWorkEvenWithZeroBytes() {
        assertEquals(1, Rules.safeSelection(listOf(item("empty", 0, files = a))).size)
    }

    @Test
    fun cleanableIsSumOfSelectedOnly() {
        val list = listOf(
            item("cache", 100),
            item("junk", 20, files = a),
            item("dup", 30, files = a),
            item("corpse", 50, files = a),
            item("apk", 5, locked = true, files = a)
        )
        assertEquals(120L, Rules.cleanable(list))
        assertEquals(Rules.safeSelection(list).sumOf { it.bytes }, Rules.cleanable(list))
    }

    @Test
    fun defaultCheckedOnlyForGreenAndAvailable() {
        assertTrue(Rules.defaultChecked("cache", true))
        assertFalse(Rules.defaultChecked("cache", false))
        assertFalse(Rules.defaultChecked("dup", true))
        assertFalse(Rules.defaultChecked("corpse", true))
        assertFalse(Rules.defaultChecked("apknew", true))
        assertFalse(Rules.defaultChecked("xyz", true))
    }

    @Test
    fun noRedCategoryExistsInKnownKeys() {
        for (k in listOf("cache", "junk", "empty", "apk", "corpse", "dup", "apknew", "log", "trim", "foo")) {
            assertFalse(Rules.riskOf(k) == Risk.RED)
        }
    }

    @Test
    fun riskMarksAreNotColorOnly() {
        for (r in Risk.values()) assertTrue(r.mark.isNotEmpty() && r.label.isNotEmpty())
    }

    @Test
    fun apkLeftoverOnlyWhenInstalledSameOrNewer() {
        val info = ApkInfo("com.x", 10)
        assertTrue(ApkRules.isLeftover(info, 10))
        assertTrue(ApkRules.isLeftover(info, 11))
        assertFalse(ApkRules.isLeftover(info, 9)) // APK lebih baru dari yang terpasang
        assertFalse(ApkRules.isLeftover(info, null)) // belum terpasang
        assertFalse(ApkRules.isLeftover(null, 10)) // tidak terbaca
    }

    @Test
    fun apkSplitSeparatesLeftoverFromOthers() {
        val inst = File("terpasang.apk")
        val newer = File("lebih-baru.apk")
        val missing = File("belum.apk")
        val broken = File("rusak.apk")
        val boom = File("error.apk")
        val infos = mapOf(
            inst to ApkInfo("a.a", 5), newer to ApkInfo("b.b", 9), missing to ApkInfo("c.c", 1)
        )
        val versions = mapOf("a.a" to 5L, "b.b" to 3L)
        val (left, other) = ApkRules.split(
            listOf(inst, newer, missing, broken, boom),
            { f -> if (f == boom) throw IllegalStateException("x") else infos[f] },
            { versions[it] }
        )
        assertEquals(listOf(inst), left)
        assertEquals(listOf(newer, missing, broken, boom), other)
    }

    @Test
    fun spaceInfoNeverNegativeAndConsistent() {
        val s = SpaceInfo(100, 25)
        assertEquals(75L, s.used)
        assertEquals(75, s.usedPercent)
        assertEquals(0.75f, s.usedFraction, 0.0001f)
        val weird = SpaceInfo(100, 500)
        assertEquals(100L, weird.free)
        assertEquals(0L, weird.used)
        val zero = SpaceInfo(0, 0)
        assertEquals(0f, zero.usedFraction, 0.0f)
        val neg = SpaceInfo(-5, -5)
        assertEquals(0L, neg.total)
    }

    @Test
    fun spaceAfterFreeingMatchesAndIsClamped() {
        val s = SpaceInfo(1000, 100)
        assertEquals(400L, s.afterFreeing(300).free)
        assertEquals(1000L, s.afterFreeing(99999).free)
        assertEquals(100L, s.afterFreeing(-50).free)
    }
}
