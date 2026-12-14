package dev.rattil

import android.app.Application
import android.content.Context
import android.os.StrictMode
import dev.rattil.data.AppStore
import dev.rattil.data.MushafData
import dev.rattil.data.QuranIndex
import dev.rattil.model.AyahIndex
import dev.rattil.model.QuranSearch

class RattilApp : Application() {
    val container by lazy { AppContainer(this) }

    override fun onCreate() {
        super.onCreate()
        // The test bot's build reports writes on the main thread, network on it, and files or
        // receivers left open (ci/ui-test.sh fails on any from Rattil's own code). Never in a
        // release.
        if (BuildConfig.DEBUG) {
            // Android makes the app's own folders on first use; let that happen now, at start,
            // and watch everything after it.
            filesDir
            getSharedPreferences("session", MODE_PRIVATE)
            StrictMode.setThreadPolicy(
                StrictMode.ThreadPolicy.Builder().detectDiskWrites().detectNetwork().detectResourceMismatches().penaltyLog().build(),
            )
            StrictMode.setVmPolicy(
                StrictMode.VmPolicy.Builder().detectLeakedClosableObjects().detectLeakedRegistrationObjects().penaltyLog().build(),
            )
        }
    }
}

/** The app's long-lived objects, created once. */
class AppContainer(context: Context) {
    /** Work that outlives a screen (the widgets redrawn after a language switch). */
    val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.Default)
    val store = AppStore(context)
    val mushaf = MushafData(context)
    val index: QuranIndex by lazy { QuranIndex.load(context.assets) }

    /** Ayah search (Tanzil's plain text) and where each ayah is in the Mushaf; read on first use. */
    val search: QuranSearch by lazy {
        context.assets.open("search/quran-simple-clean.txt").bufferedReader().useLines { QuranSearch.load(it) }
    }
    val ayat: AyahIndex by lazy { context.assets.open("ayat.txt").bufferedReader().useLines { AyahIndex.load(it) } }
}
