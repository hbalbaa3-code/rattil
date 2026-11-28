package dev.rattil

import android.app.Application
import android.content.Context
import dev.rattil.data.AppStore
import dev.rattil.data.MushafData
import dev.rattil.data.QuranIndex
import dev.rattil.model.AyahIndex
import dev.rattil.model.QuranSearch

class RattilApp : Application() {
    val container by lazy { AppContainer(this) }
}

/** The app's long-lived objects, created once. */
class AppContainer(context: Context) {
    val store = AppStore(context)
    val mushaf = MushafData(context)
    val index: QuranIndex by lazy { QuranIndex.load(context.assets) }

    /** Ayah search (Tanzil's plain text) and where each ayah is in the Mushaf; read on first use. */
    val search: QuranSearch by lazy {
        context.assets.open("search/quran-simple-clean.txt").bufferedReader().useLines { QuranSearch.load(it) }
    }
    val ayat: AyahIndex by lazy { context.assets.open("ayat.txt").bufferedReader().useLines { AyahIndex.load(it) } }
}
