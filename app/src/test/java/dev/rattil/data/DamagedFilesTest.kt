package dev.rattil.data

import dev.rattil.model.StateRepair
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/**
 * Thousands of damaged copies of a full saved file (cut short, characters changed, parts lost,
 * junk let in), each read as the app reads its own file after a crash or a bad card. Whatever
 * happens: reading never throws, whatever is read is sound, a file that is still JSON always
 * reads, and the Khatma and the sealed letters come through whenever their own part of the
 * file is still whole. The seeds are fixed, so a failure names its seed and repeats.
 */
class DamagedFilesTest {
    private val original = javaClass.classLoader!!.getResource("saved/state-b133.json")!!.readText()
    private val backup = javaClass.classLoader!!.getResource("saved/backup-b133.json")!!.readText()
    private val whole = StateCodec.decode(original)!!.state
    private val junk = "{}[]\":,0123456789-.aeEnulltrfs \n\\"

    private fun damage(text: String, r: Random): String {
        if (text.isEmpty()) return text
        val at = r.nextInt(text.length)
        return when (r.nextInt(6)) {
            0 -> text.substring(0, at) // cut short
            1 -> text.substring(0, at) + junk[r.nextInt(junk.length)] + text.substring(at + 1) // one character changed
            2 -> text.removeRange(at, minOf(text.length, at + 1 + r.nextInt(40))) // a part lost
            3 -> text.substring(0, at) + String(CharArray(1 + r.nextInt(12)) { junk[r.nextInt(junk.length)] }) + text.substring(at) // junk let in
            4 -> { // a number changed to another, possibly impossible, one
                val all = Regex("-?\\d+(\\.\\d+)?").findAll(text).toList().ifEmpty { return text }
                val m = all[r.nextInt(all.size)]
                text.replaceRange(m.range, listOf("-1", "0", "99999", "1e9", "-2147483649", "3.5", "NaN").random(r))
            }
            else -> { // a value swapped for one of the wrong type
                val all = Regex(":(\"[^\"]*\"|-?\\d+(\\.\\d+)?|true|false|null)").findAll(text).toList().ifEmpty { return text }
                val m = all[r.nextInt(all.size)]
                text.replaceRange(m.range, ":" + listOf("\"x\"", "7", "true", "null", "[]", "{}").random(r))
            }
        }
    }

    @Test
    fun aDamagedFileNeverLosesWhatIsStillWhole() {
        val parsedOriginal = Json.parseToJsonElement(original) as JsonObject
        for (seed in 0 until 5_000) {
            val r = Random(seed)
            var text = original
            repeat(1 + r.nextInt(3)) { text = damage(text, r) }

            val read = try {
                StateCodec.decode(text)
            } catch (e: Throwable) {
                throw AssertionError("seed $seed: reading threw $e\n$text", e)
            }
            val obj = runCatching { Json.parseToJsonElement(text) as? JsonObject }.getOrNull()
            if (obj != null) assertNotNull("seed $seed: still JSON, yet nothing read\n$text", read)
            if (read == null) continue

            assertTrue("seed $seed: read but unsound ${StateRepair.problems(read.state)}\n$text", StateRepair.problems(read.state).isEmpty())
            // Their own part whole: the Khatma and the record come through exactly.
            if (obj != null && obj["khatma"] == parsedOriginal["khatma"]) {
                assertEquals("seed $seed: the Khatma was lost\n$text", whole.khatma, read.state.khatma)
            }
            if (obj != null && obj["completed"] == parsedOriginal["completed"]) {
                assertEquals("seed $seed: the sealed letters were lost\n$text", whole.completed, read.state.completed)
            }
        }
    }

    /** A damaged backup is refused or read soundly, never half-applied and never a crash. */
    @Test
    fun aDamagedBackupIsReadSoundlyOrRefused() {
        for (seed in 0 until 3_000) {
            val r = Random(10_000 + seed)
            var text = backup
            repeat(1 + r.nextInt(3)) { text = damage(text, r) }
            val read = try {
                KhatmaFile.read(text)
            } catch (e: Throwable) {
                throw AssertionError("seed $seed: reading a backup threw $e\n$text", e)
            }
            if (read != null) assertTrue("seed $seed: unsound backup accepted\n$text", StateRepair.problems(read).isEmpty())
            try {
                KhatmaFile.isNewer(text)
            } catch (e: Throwable) {
                throw AssertionError("seed $seed: isNewer threw $e", e)
            }
        }
    }
}
