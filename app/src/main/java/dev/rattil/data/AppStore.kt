package dev.rattil.data

import android.content.Context
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.Serializer
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.dataStoreFile
import dev.rattil.model.AppState
import dev.rattil.model.Ramadan
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

/**
 * Persists [AppState] as one JSON file in the app's private storage, and never lets it be lost
 * quietly. A file that reads only in part keeps what it can (StateCodec); one that does not
 * read at all is kept aside as rattil.json.bad and yesterday's copy (rattil.prev.json, made
 * once a day) is used instead. A phone with no room left to write keeps the newest state in memory
 * and tries again until there is. Each time Home says what happened ([recovery]).
 */
class AppStore(context: Context) {
    private val file = context.dataStoreFile(FILE)
    private val previous = File(file.parentFile, PREVIOUS)
    private val notes = context.getSharedPreferences("session", Context.MODE_PRIVATE)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** The newest state, when it could not be written: what the app goes on with until it is. */
    private val unsaved = MutableStateFlow<AppState?>(null)
    private val writing = Mutex()

    /** What had to be done to open the saved state, until Home has said so. */
    enum class Recovery { Partial, Yesterday, Lost, Unsaved }

    private val recovered = MutableStateFlow(notes.getString(KEY_RECOVERY, null)?.let { runCatching { Recovery.valueOf(it) }.getOrNull() })
    val recovery: StateFlow<Recovery?> = recovered.asStateFlow()

    private fun note(r: Recovery) {
        notes.edit().putString(KEY_RECOVERY, r.name).apply()
        recovered.value = r
    }

    fun recoveryShown() {
        notes.edit().remove(KEY_RECOVERY).apply()
        recovered.value = null
    }

    private val serializer = object : Serializer<AppState> {
        override val defaultValue = AppState()

        override suspend fun readFrom(input: InputStream): AppState {
            val decoded = StateCodec.decode(input.readBytes().decodeToString())
                ?: throw CorruptionException("Unreadable state")
            if (decoded.lost) {
                keepAside()
                note(Recovery.Partial)
            }
            return decoded.state
        }

        override suspend fun writeTo(t: AppState, output: OutputStream) {
            output.write(StateCodec.encode(t).encodeToByteArray())
        }
    }

    private val store: DataStore<AppState> = DataStoreFactory.create(
        serializer = serializer,
        corruptionHandler = ReplaceFileCorruptionHandler {
            keepAside()
            val yesterday = runCatching { StateCodec.decode(previous.readText())?.state }.getOrNull()
            note(if (yesterday != null) Recovery.Yesterday else Recovery.Lost)
            yesterday ?: AppState()
        },
        produceFile = { file },
    )

    /**
     * The state as it stands today: a Ramadan plan set ahead begins when its day comes
     * (Ramadan.settle), whoever reads it first (Home, a reminder, a widget), and is written
     * with the next change.
     */
    val state: Flow<AppState> = combine(store.data, unsaved) { saved, newer -> settled(newer ?: saved) }

    suspend fun update(transform: (AppState) -> AppState) {
        writing.withLock {
            var next: AppState? = null
            try {
                store.updateData { transform(settled(unsaved.value ?: it)).also { s -> next = s } }
                if (unsaved.value != null) {
                    unsaved.value = null
                    if (recovered.value == Recovery.Unsaved) recovered.value = null
                }
            } catch (e: IOException) {
                val first = unsaved.value == null
                unsaved.value = next ?: throw e
                if (first) {
                    recovered.value = Recovery.Unsaved
                    keepTrying()
                }
            }
        }
    }

    /** The phone was full: written as soon as there is room, whether or not the reader does anything more. */
    private fun keepTrying() {
        scope.launch {
            while (unsaved.value != null) {
                delay(5_000)
                if (unsaved.value != null) runCatching { update { it } }
            }
        }
    }

    private fun settled(s: AppState): AppState =
        if (s.ramadanAhead == null) s else Ramadan.settle(s, dev.rattil.ui.today(s.settings))

    /** The unreadable file, kept for later (the last three). */
    private fun keepAside() {
        runCatching {
            if (!file.exists()) return
            file.copyTo(File(file.parentFile, "$FILE.bad-${System.currentTimeMillis()}"), overwrite = true)
            file.parentFile?.listFiles { f -> f.name.startsWith("$FILE.bad-") }
                ?.sortedByDescending { it.name }?.drop(3)?.forEach { it.delete() }
        }
    }

    init {
        // Once a day, a copy of a state that reads: what a damaged file falls back to.
        scope.launch {
            delay(10_000)
            runCatching {
                val stale = !previous.exists() || System.currentTimeMillis() - previous.lastModified() > 20 * 3_600_000L
                if (stale && file.exists()) {
                    val text = file.readText()
                    if (StateCodec.decode(text)?.lost == false) previous.writeText(text)
                }
            }
        }
    }

    private companion object {
        const val FILE = "rattil.json"
        const val PREVIOUS = "rattil.prev.json"
        const val KEY_RECOVERY = "recovery"
    }
}
