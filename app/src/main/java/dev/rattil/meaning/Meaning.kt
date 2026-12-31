package dev.rattil.meaning

import android.content.res.AssetManager
import dev.rattil.BuildConfig

/**
 * The ayah meaning: al-Tafsir al-Muyassar of the King Fahd Glorious Quran Printing Complex, shown
 * when an ayah is held in the reader. Everything of it hangs on [enabled]: the switch
 * `rattil.meaning` in gradle.properties, and its text in the build (meaning/assets/). With either
 * missing there is no long press, no sheet, no TalkBack action and no credit. See meaning/README.md.
 */
object Meaning {
    /** The text's place among the assets; only builds with the switch on carry it. */
    const val ASSET = "meaning/tafseerMouaser_v03.txt"

    /** The font the Complex gives with it, for the ayat it quotes. */
    const val QURAN_FONT = "meaning/uthmanic_hafs_v20.ttf"

    /** On in this build: the switch is on and the text is in it. */
    fun enabled(assets: AssetManager): Boolean = BuildConfig.MEANING && runCatching {
        assets.list("meaning")?.contains(ASSET.substringAfter('/')) == true
    }.getOrDefault(false)

    @Volatile private var cached: MeaningText? = null

    /** The whole text, read once and kept (call off the main thread); null when the build has none. */
    fun load(assets: AssetManager): MeaningText? {
        if (!BuildConfig.MEANING) return null
        cached?.let { return it }
        return runCatching {
            assets.open(ASSET).bufferedReader().useLines { MeaningText.parse(it) }
        }.getOrNull()?.takeIf { it.size > 0 }?.also { cached = it }
    }
}
