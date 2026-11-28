package dev.rattil.ui.reader

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import dev.rattil.R

/**
 * A real page turning (res/raw/page_turn.ogg): "10 Book Page Flips" by StarNinjas, OpenGameArt,
 * CC0 (public domain), flip 5, trimmed, cleaned of rumble and hiss and set quiet.
 */
class PageSound(context: Context) {
    private val pool = SoundPool.Builder()
        .setMaxStreams(2)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        )
        .build()
    private val sound = pool.load(context, R.raw.page_turn, 1)

    fun play() {
        pool.play(sound, VOLUME, VOLUME, 1, 0, 1f)
    }

    fun release() = pool.release()

    private companion object {
        const val VOLUME = 0.45f
    }
}
