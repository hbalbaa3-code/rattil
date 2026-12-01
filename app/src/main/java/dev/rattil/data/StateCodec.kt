package dev.rattil.data

import dev.rattil.model.AppState
import dev.rattil.model.StateRepair
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject

/**
 * Reading the saved state without ever losing the Khatma to one bad value. A value from a
 * newer build (an unknown look, say) falls back to its default; if the file still does not
 * read, it is read again field by field, giving up the least precious first (one setting,
 * then whole fields), and the Khatma and the sealed letters last of all. Pure (StateCodecTest).
 */
object StateCodec {
    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        coerceInputValues = true
    }

    /** What was read: the state, and whether anything had to be given up to read it. */
    data class Decoded(val state: AppState, val lost: Boolean)

    fun encode(state: AppState): String = json.encodeToString(AppState.serializer(), state)

    /** The state in [text], repaired and brought up to date; null if nothing could be read. */
    fun decode(text: String): Decoded? {
        whole(text)?.let { return Decoded(finish(it), lost = false) }
        val obj = runCatching { json.parseToJsonElement(text).jsonObject }.getOrNull() ?: return null
        return salvage(obj)?.let { Decoded(finish(it), lost = true) }
    }

    private fun finish(state: AppState) = StateRepair.sanitized(StateRepair.migrate(state))

    private fun whole(text: String): AppState? = runCatching { json.decodeFromString(AppState.serializer(), text) }.getOrNull()

    private fun of(obj: JsonObject): AppState? = runCatching { json.decodeFromJsonElement(AppState.serializer(), obj) }.getOrNull()

    private fun salvage(obj: JsonObject): AppState? {
        of(obj)?.let { return it }
        // Each field on its own: what reads alone is kept; what does not is mended, giving up
        // only the parts of it that do not read (a setting, a Khatma's marker, one sealed
        // letter), or else let go. Two damaged places cost only themselves (DamagedFilesTest).
        val kept = obj.mapNotNull { (key, value) -> mended(key, value)?.let { key to it } }.toMap()
        of(JsonObject(kept))?.let { return it }
        // Should the mended fields still not read together: the least precious go first.
        val order = kept.keys.sortedBy { PRECIOUS.indexOf(it) }
        for (key in order) of(JsonObject(kept - key))?.let { return it }
        for (keep in listOf(PRECIOUS.toSet(), setOf("completed"), setOf("khatma"), emptySet())) {
            of(JsonObject(kept.filterKeys { it in keep }))?.let { return it }
        }
        return null
    }

    /** Whether field [key] holding [value] reads, everything else at its default. */
    private fun reads(key: String, value: JsonElement) = of(JsonObject(mapOf(key to value))) != null

    /** [value] for field [key] as much of it as reads, or null if none of it does. */
    private fun mended(key: String, value: JsonElement): JsonElement? {
        if (reads(key, value)) return value
        return when (value) {
            is JsonObject -> withoutBroken(value) { reads(key, it) }
            // A list (the sealed letters): each item kept, mended or let go on its own.
            is JsonArray -> JsonArray(
                value.mapNotNull { item ->
                    when {
                        reads(key, JsonArray(listOf(item))) -> item
                        item is JsonObject -> withoutBroken(item) { reads(key, JsonArray(listOf(it))) }
                        else -> null
                    }
                },
            ).takeIf { reads(key, it) }
            else -> null
        }
    }

    /** [obj] without the one or two of its fields that stop it reading ([ok]), or null. */
    private fun withoutBroken(obj: JsonObject, ok: (JsonObject) -> Boolean): JsonObject? {
        val keys = obj.keys.toList()
        for (k in keys) JsonObject(obj - k).let { if (ok(it)) return it }
        for (i in keys.indices) for (j in i + 1 until keys.size) {
            JsonObject(obj - keys[i] - keys[j]).let { if (ok(it)) return it }
        }
        return null
    }

    /** Fields given up last, the most precious at the end. */
    private val PRECIOUS = listOf("khatma", "completed")
}
