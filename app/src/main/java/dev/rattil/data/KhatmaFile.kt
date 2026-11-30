package dev.rattil.data

import dev.rattil.model.AppState
import dev.rattil.model.StateRepair
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.time.LocalDate

/**
 * A backup file the user keeps or moves by hand: the Khatma, the completed ones and the
 * settings, as readable JSON. The Mushaf data is not in it; a new phone downloads that again.
 */
object KhatmaFile {
    private const val APP = "rattil"
    private const val FORMAT = 1

    @Serializable
    private data class Contents(val app: String, val format: Int, val state: AppState)

    private val json = Json(from = StateCodec.json) { prettyPrint = true }

    /** The file name for a backup made on [day], e.g. rattil-2026-11-18.json (ISO digits). */
    fun name(day: LocalDate): String = "$APP-$day.json"

    fun write(state: AppState): String = json.encodeToString(Contents.serializer(), Contents(APP, FORMAT, state))

    /**
     * The state in a backup file, brought up to date; null if it is not one of Rattil's, is
     * from a newer format, or holds anything impossible (StateRepair.problems): a bad file is
     * refused whole, and the reader's current state stays as it is.
     */
    fun read(text: String): AppState? = try {
        json.decodeFromString(Contents.serializer(), text)
            .takeIf { it.app == APP && it.format in 1..FORMAT }
            ?.state
            ?.takeIf { StateRepair.problems(it).isEmpty() }
            ?.let { StateRepair.sanitized(StateRepair.migrate(it)) }
    } catch (_: Exception) {
        null
    }

    /** Whether [text] is a Rattil backup from a newer format than this version reads. */
    fun isNewer(text: String): Boolean = runCatching {
        val o = Json.parseToJsonElement(text).jsonObject
        o["app"]?.jsonPrimitive?.content == APP && (o["format"]?.jsonPrimitive?.intOrNull ?: 0) > FORMAT
    }.getOrDefault(false)
}
