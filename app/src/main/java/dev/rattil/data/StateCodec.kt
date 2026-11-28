package dev.rattil.data

import dev.rattil.model.AppState
import dev.rattil.model.StateRepair
import kotlinx.serialization.json.Json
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
        // One setting at a time first: a single unreadable setting should cost only itself.
        (obj["settings"] as? JsonObject)?.let { settings ->
            for (key in settings.keys) {
                of(JsonObject(obj + ("settings" to JsonObject(settings - key))))?.let { return it }
            }
        }
        // Then whole fields, the least precious first.
        val order = obj.keys.sortedBy { PRECIOUS.indexOf(it) }
        for (key in order) of(JsonObject(obj - key))?.let { return it }
        // At the last, only what matters most.
        for (keep in listOf(PRECIOUS.toSet(), setOf("completed"), setOf("khatma"))) {
            of(JsonObject(obj.filterKeys { it in keep }))?.let { return it }
        }
        return null
    }

    /** Fields given up last, the most precious at the end. */
    private val PRECIOUS = listOf("khatma", "completed")
}
