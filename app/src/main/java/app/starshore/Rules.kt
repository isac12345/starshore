package app.starshore

object Rules {
    val SAFE = setOf("cache", "corpse", "dup", "junk", "apk", "empty")

    fun safeSelection(items: List<Item>): List<Item> =
        items.filter { it.key in SAFE && !it.locked && (it.bytes > 0 || it.files.isNotEmpty()) }

    fun cleanable(items: List<Item>): Long {
        var total = 0L
        for (item in items) {
            if (item.key in SAFE && !item.locked && item.bytes > 0) total += item.bytes
        }
        return total
    }
}
