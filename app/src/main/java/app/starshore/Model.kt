package app.starshore

import java.io.File

class Item(
    val key: String,
    val title: String,
    val sub: String,
    val bytes: Long,
    val files: List<File>,
    var checked: Boolean,
    val locked: Boolean,
    val detail: String = ""
)

class Scan(val files: List<File>, val junk: List<File>, val apks: List<File>, val empty: List<File>)
class Corpse(val paths: List<String>, val bytes: Long, val detail: String)
class Analysis(val folders: List<Pair<String, Long>>, val big: List<File>, val total: Long)
