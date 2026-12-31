package dev.rattil.data

import android.content.Context
import android.content.SharedPreferences
import dev.rattil.model.Ribbon

/**
 * The ribbon as it is kept on the phone (model/Ribbon.kt): one line in the "session" preferences,
 * so the saved Khatma and the backup file are the same as before it.
 */
object RibbonNote {
    private const val KEY = "ribbon"

    fun read(session: SharedPreferences): Ribbon? = Ribbon.decode(runCatching { session.getString(KEY, null) }.getOrNull())

    /** For the widgets and the reminders. */
    fun read(context: Context): Ribbon? = read(context.applicationContext.getSharedPreferences("session", Context.MODE_PRIVATE))

    fun write(session: SharedPreferences, ribbon: Ribbon?) {
        session.edit().apply { if (ribbon == null) remove(KEY) else putString(KEY, ribbon.encode()) }.apply()
    }
}
