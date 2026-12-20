package org.voidkit.guard.server

import com.google.gson.JsonParser
import org.voidkit.guard.common.ClientReport
import org.voidkit.guard.common.ModEntry
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption

class WhitelistStore(private val path: Path) {
    data class Entry(
        val modId: String, val version: String, val sha256: String,
        val note: String = "", val approved: Boolean = false,
        val addedAt: Long = System.currentTimeMillis(),
    )

    @Volatile var entries: List<Entry> = emptyList()
        private set
    private val hash = Regex("[a-fA-F0-9]{64}")
    private val id = Regex("[A-Za-z0-9_.+-]{1,128}")
    private val gson = com.google.gson.Gson()

    fun load() = reloadWith { }

    @Synchronized fun reloadWith(beforePublish: () -> Unit) {
        if (Files.notExists(path) && entries.isEmpty()) return beforePublish()
        val loaded = JsonParser.parseString(Files.readString(path)).asJsonArray.map {
            val o = it.asJsonObject
            val approved = o.get("approved")
            require(approved == null || approved.asJsonPrimitive.isBoolean)
            Entry(o.get("modId").asString, o.get("version")?.asString ?: "",
                o.get("sha256").asString.lowercase(), o.get("note")?.asString ?: "",
                approved?.asBoolean ?: false, o.get("addedAt")?.asLong ?: 0L)
        }
        require(loaded.all { hash.matches(it.sha256) && it.modId.isNotBlank() })
        beforePublish()
        entries = loaded
    }

    private fun commit(next: List<Entry>, count: Int): Int {
        if (count == 0) return 0
        val dir = Files.createDirectories(path.toAbsolutePath().parent)
        val tmp = Files.createTempFile(dir, "whitelist-", ".tmp")
        try {
            Files.writeString(tmp, gson.toJson(next))
            Files.move(tmp, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            entries = next
        } finally {
            runCatching { Files.deleteIfExists(tmp) }
        }
        return count
    }

    @Synchronized fun learn(report: ClientReport): Int {
        require(report.mods.size in 1..4096)
        val known = entries.mapTo(hashSetOf()) { it.modId to it.sha256 }
        val added = report.mods.mapNotNull { m ->
            val h = requireNotNull(m.sha256).lowercase()
            require(hash.matches(h) && id.matches(m.id) && m.version.length <= 256 &&
                m.version.none { it.isISOControl() || it == '§' || it == '&' })
            if (known.add(m.id to h)) Entry(m.id, m.version, h, "auto-learned") else null
        }
        require(added.isEmpty() || entries.size + added.size <= 16384)
        return commit(entries + added, added.size)
    }

    @Synchronized private fun approveMatching(select: (Entry) -> Boolean): Int {
        var count = 0
        val next = entries.map {
            if (!it.approved && select(it)) {
                count++
                it.copy(approved = true)
            } else it
        }
        return commit(next, count)
    }

    fun approve(modId: String) = approveMatching { it.modId.equals(modId, true) }
    fun approveAll() = approveMatching { true }
    @Synchronized fun remove(modId: String): Int {
        val next = entries.filterNot { it.modId.equals(modId, true) }
        return commit(next, entries.size - next.size)
    }

    fun pendingCount() = entries.count { !it.approved }

    fun match(report: ClientReport): Verdict {
        val snapshot = entries
        val byKey = snapshot.associateBy { it.modId to it.sha256 }
        fun key(m: ModEntry) = m.id to m.sha256.orEmpty().lowercase()
        val manifest = report.mods.mapTo(hashSetOf(), ::key)
        // Multiple mod IDs can share one jar. Old stores recorded only one ID per hash.
        val hashes = manifest.mapTo(hashSetOf()) { it.second }
        return Verdict(report.mods.filter { key(it) !in byKey },
            report.mods.filter { byKey[key(it)]?.approved == false },
            snapshot.filter { it.approved && it.sha256 !in hashes },
            report.mods.isNotEmpty() && snapshot.any { it.approved })
    }

    class Verdict(val unknown: List<ModEntry>, val unapproved: List<ModEntry>,
                  val missing: List<Entry>, private val baseline: Boolean) {
        fun clean() = baseline && unknown.isEmpty() && unapproved.isEmpty() && missing.isEmpty()
    }
}
