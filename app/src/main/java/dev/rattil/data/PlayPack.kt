package dev.rattil.data

import android.content.Context
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import com.google.android.play.core.assetpacks.AssetPackException
import com.google.android.play.core.assetpacks.AssetPackManager
import com.google.android.play.core.assetpacks.AssetPackManagerFactory
import com.google.android.play.core.assetpacks.AssetPackStateUpdateListener
import com.google.android.play.core.assetpacks.model.AssetPackStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import kotlin.coroutines.resume

/**
 * The Mushaf as Google Play delivers it (owner, 8 Dec 2026, build 177): the `mushaf` asset pack,
 * fast-follow, which Play fetches by itself straight after the app is installed and, unlike an
 * install-time pack (builds 173–176, about 114 MB with every update), patches on its own when the
 * app is updated. Only `rattil.aab` carries it; the APK on GitHub has none, and Play says so at
 * once ([Result.Unavailable]), so Rattil downloads the Mushaf itself as before.
 *
 * Play keeps the pack in a folder of its choosing, which may move between sessions: it is asked
 * for each time ([folder]) and never written to.
 */
class PlayPack(context: Context, private val version: Int) {

    sealed interface Result {
        /** The pack is in, whole: read it from [folder]. */
        data class Ready(val folder: File) : Result

        data class Failed(val reason: MushafData.Reason) : Result

        /** Not Play's to give (a GitHub install, a phone without Play): Rattil downloads it itself. */
        data object Unavailable : Result
    }

    private val manager: AssetPackManager? = runCatching { AssetPackManagerFactory.getInstance(context.applicationContext) }.getOrNull()

    private val confirmation = MutableStateFlow(false)

    /**
     * Play is waiting for the reader's yes (over mobile data, or Wi-Fi only in Play's settings):
     * the screen shows Play's own question ([confirm]).
     */
    val needsConfirmation: StateFlow<Boolean> = confirmation.asStateFlow()

    @Volatile
    private var declined: (() -> Unit)? = null

    /** This build's data inside the pack, when Play has delivered it whole; null otherwise. */
    fun folder(): File? = runCatching {
        val assets = manager?.getPackLocation(NAME)?.assetsPath() ?: return@runCatching null
        File(assets, "mushaf/v$version").takeIf { dir -> WHOLE.all { File(dir, it).isFile } }
    }.getOrNull()

    /**
     * Asks Play for the pack and follows it until it is in, reporting progress as it comes
     * (installing = Play is unpacking it). Returns at once with [Result.Unavailable] when Play does
     * not hold it for this install, or does not answer within a quarter of a minute.
     */
    suspend fun fetch(progress: (done: Long, total: Long, installing: Boolean) -> Unit): Result {
        val m = manager ?: return Result.Unavailable
        folder()?.let { return Result.Ready(it) }
        // Whether the pack is Play's to give, before anything is shown as downloading.
        val known = withTimeoutOrNull(QUESTION_MILLIS) {
            suspendCancellableCoroutine<Int?> { cont ->
                m.getPackStates(listOf(NAME))
                    .addOnSuccessListener { states ->
                        val s = states.packStates()[NAME]
                        if (cont.isActive) cont.resume(if (s == null) UNAVAILABLE else s.errorCode())
                    }
                    .addOnFailureListener { e -> if (cont.isActive) cont.resume(codeOf(e)) }
            }
        } ?: return Result.Unavailable
        if (known != NO_ERROR) return resultFor(known)
        folder()?.let { return Result.Ready(it) }

        return suspendCancellableCoroutine { cont ->
            lateinit var listener: AssetPackStateUpdateListener
            fun finish(result: Result) {
                m.unregisterListener(listener)
                confirmation.value = false
                declined = null
                if (cont.isActive) cont.resume(result)
            }
            listener = AssetPackStateUpdateListener { s ->
                if (s.name() != NAME) return@AssetPackStateUpdateListener
                when (s.status()) {
                    AssetPackStatus.PENDING -> progress(0, s.totalBytesToDownload(), false)
                    AssetPackStatus.DOWNLOADING -> progress(s.bytesDownloaded(), s.totalBytesToDownload(), false)
                    AssetPackStatus.TRANSFERRING -> progress(s.bytesDownloaded(), s.totalBytesToDownload(), true)
                    AssetPackStatus.COMPLETED -> finish(folder()?.let { Result.Ready(it) } ?: Result.Failed(MushafData.Reason.Corrupt))
                    AssetPackStatus.FAILED -> finish(resultFor(s.errorCode()))
                    AssetPackStatus.CANCELED -> finish(Result.Failed(MushafData.Reason.Network))
                    AssetPackStatus.WAITING_FOR_WIFI, AssetPackStatus.REQUIRES_USER_CONFIRMATION -> confirmation.value = true
                    else -> {}
                }
            }
            declined = { finish(Result.Failed(MushafData.Reason.Network)) }
            m.registerListener(listener)
            cont.invokeOnCancellation {
                m.unregisterListener(listener)
                confirmation.value = false
                declined = null
            }
            m.fetch(listOf(NAME)).addOnFailureListener { e -> finish(resultFor(codeOf(e))) }
        }
    }

    /** Shows Play's own question; true if it was shown. */
    fun confirm(launcher: ActivityResultLauncher<IntentSenderRequest>): Boolean {
        confirmation.value = false
        return runCatching { manager?.showConfirmationDialog(launcher) == true }.getOrDefault(false)
    }

    /** The reader said no to Play's question: the download panel offers to try again. */
    fun decline() {
        declined?.invoke()
    }

    private fun codeOf(e: Exception): Int = (e as? AssetPackException)?.errorCode ?: INTERNAL_ERROR

    companion object {
        const val NAME = "mushaf"

        /** Files that must be there for the pack to be read (the first and last page, the basmala). */
        private val WHOLE = listOf("pages/001.json", "pages/604.json", "fonts/p001.ttf", "fonts/p604.ttf", "fonts/bsml.ttf")
        private const val QUESTION_MILLIS = 15_000L

        // Play's AssetPackErrorCode values (com.google.android.play.core.assetpacks.model).
        const val NO_ERROR = 0
        private const val UNAVAILABLE = -2 // PACK_UNAVAILABLE
        private const val DOWNLOAD_NOT_FOUND = -4
        private const val NETWORK_ERROR = -6
        private const val INSUFFICIENT_STORAGE = -10
        private const val NETWORK_UNRESTRICTED = -12
        private const val INTERNAL_ERROR = -100

        /**
         * What one of Play's error codes means for the reader: a connection or storage problem is
         * told (and tried again from the panel); anything saying the pack is not Play's to give
         * here (not bought through Play, no Play Store, an unknown install) hands the download to
         * Rattil itself. Pure, tested (PlayPackTest).
         */
        fun resultFor(code: Int): Result = when (code) {
            NETWORK_ERROR, NETWORK_UNRESTRICTED, DOWNLOAD_NOT_FOUND, INTERNAL_ERROR -> Result.Failed(MushafData.Reason.Network)
            INSUFFICIENT_STORAGE -> Result.Failed(MushafData.Reason.Storage)
            else -> Result.Unavailable
        }
    }
}
