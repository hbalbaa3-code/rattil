package dev.rattil.ui.settings

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import dev.rattil.R
import dev.rattil.model.AppIcon

/**
 * Switches the home-screen icon by enabling one launcher alias and disabling the others.
 *
 * Applied when the reader leaves Rattil (MainActivity.onStop), not the moment they tap: some
 * launchers close the app's task when the alias it was opened from is disabled, which would
 * throw the reader out of Settings mid-choice.
 */
object AppIcons {
    private const val NAMESPACE = "dev.rattil"

    private fun component(context: Context, alias: String) = ComponentName(context.packageName, NAMESPACE + alias)

    private val default = AppIcon.Default.alias(framed = true)

    /** The alias the launcher shows now. */
    fun current(context: Context): String {
        val pm = context.packageManager
        return AppIcon.aliases.firstOrNull { alias ->
            when (pm.getComponentEnabledSetting(component(context, alias))) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
                PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> alias == default
                else -> false
            }
        } ?: default
    }

    /** Make [alias] the one on the home screen; nothing happens if it already is. */
    fun apply(context: Context, alias: String) {
        if (current(context) == alias) return
        val pm = context.packageManager
        for ((name, on) in AppIcon.switchTo(alias)) {
            pm.setComponentEnabledSetting(
                component(context, name),
                if (on) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP,
            )
        }
    }
}

fun AppIcon.label(): Int = when (this) {
    AppIcon.Emerald -> R.string.icon_emerald
    AppIcon.Oxblood -> R.string.icon_oxblood
    AppIcon.Sapphire -> R.string.icon_sapphire
    AppIcon.Gold -> R.string.icon_gold
    AppIcon.Pearl -> R.string.icon_pearl
    AppIcon.EmeraldPlain -> R.string.icon_emerald
}

/** The icon as the home screen shows it: on its dark frame, or the seal alone. */
fun AppIcon.preview(framed: Boolean): Int = when (current) {
    AppIcon.Emerald, AppIcon.EmeraldPlain -> if (framed) R.drawable.icon_seal_emerald_framed else R.drawable.icon_seal_emerald
    AppIcon.Oxblood -> if (framed) R.drawable.icon_seal_oxblood_framed else R.drawable.icon_seal_oxblood
    AppIcon.Sapphire -> if (framed) R.drawable.icon_seal_sapphire_framed else R.drawable.icon_seal_sapphire
    AppIcon.Gold -> if (framed) R.drawable.icon_seal_gold_framed else R.drawable.icon_seal_gold
    AppIcon.Pearl -> if (framed) R.drawable.icon_seal_pearl_framed else R.drawable.icon_seal_pearl
}
