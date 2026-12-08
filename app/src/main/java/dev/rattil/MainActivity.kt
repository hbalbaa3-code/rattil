package dev.rattil

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import android.view.ViewTreeObserver
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.launch
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import dev.rattil.model.TOTAL_PAGES
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import dev.rattil.ui.RattilRoot
import dev.rattil.ui.UiDigits
import dev.rattil.ui.UiLanguage
import dev.rattil.ui.settings.AppIcons

/** AppCompat only for the per-app language switch (AppCompatDelegate.setApplicationLocales). */
class MainActivity : AppCompatActivity() {
    private val viewModel: MainViewModel by viewModels()

    /** Play's own question before it brings the Mushaf's pack over mobile data (PlayPack). */
    private val packQuestion = registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        if (result.resultCode != RESULT_OK) viewModel.mushaf.packDeclined()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // For reminders and widgets, made where AppCompat's choice does not reach (Android 12 and
        // older; 13 and later give the whole app its language). Only there: asked for on Android
        // 15 while the activity was being recreated for a new language, the screen never drew a
        // frame again (the bot hung there in builds 154 to 156).
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            UiLanguage.keep(this, AppCompatDelegate.getApplicationLocales().toLanguageTags())
        }
        setContent { UiDigits { RattilRoot(viewModel) } }
        calmStart()
        if (savedInstanceState == null) openFrom(intent)
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.mushaf.packNeedsConfirmation.collect { if (it) viewModel.mushaf.confirmPack(packQuestion) }
            }
        }
    }

    /**
     * The splash stays until the stored state is read (no empty frame in between), then fades
     * into the first screen instead of cutting to it.
     */
    private fun calmStart() {
        val content = findViewById<View>(android.R.id.content)
        content.viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                if (viewModel.state.value == null) return false
                content.viewTreeObserver.removeOnPreDrawListener(this)
                return true
            }
        })
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            splashScreen.setOnExitAnimationListener { splash ->
                splash.animate()
                    .alpha(0f)
                    .setDuration(380L)
                    .withEndAction { splash.remove() }
                    .start()
            }
        }
    }

    /** A newly chosen home-screen icon takes over once the reader has left (see AppIcons). */
    override fun onStart() {
        super.onStart()
        viewModel.arrive()
        publishShortcut()
    }

    /**
     * "Continue reading" in the launcher's long-press menu, straight to the page. Published
     * again on each start, since switching the icon's alias can take shortcuts with it.
     */
    private fun publishShortcut() {
        runCatching {
            val shortcut = ShortcutInfoCompat.Builder(this, SHORTCUT_CONTINUE)
                .setShortLabel(getString(R.string.continue_reading))
                .setLongLabel(getString(R.string.continue_reading))
                .setIcon(IconCompat.createWithResource(this, R.drawable.ic_shortcut_continue))
                .setIntent(
                    Intent(this, MainActivity::class.java)
                        .setAction(ACTION_CONTINUE)
                        .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
                )
                .build()
            ShortcutManagerCompat.setDynamicShortcuts(this, listOf(shortcut))
        }
    }

    override fun onStop() {
        super.onStop()
        // A rotation stops the activity too: it is not leaving, and the icon must not switch mid-use.
        if (isChangingConfigurations) return
        viewModel.leave()
        val alias = viewModel.state.value?.settings?.iconAlias ?: return
        runCatching { AppIcons.apply(applicationContext, alias) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openFrom(intent)
    }

    /** A tap on a widget opens the reader at the next page; the launcher's shortcut, where reading goes on. */
    private fun openFrom(intent: Intent?) {
        if (intent?.action == ACTION_CONTINUE) {
            viewModel.continueReading()
            return
        }
        // Only a real page: the activity is reachable from outside, and a bad number would be saved.
        val page = intent?.getIntExtra(EXTRA_PAGE, 0) ?: 0
        val onePage = intent?.getBooleanExtra(EXTRA_ONE_PAGE, false) ?: false
        if (page in 1..TOTAL_PAGES) viewModel.openFromWidget(page, onePage)
    }

    companion object {
        const val EXTRA_PAGE = "dev.rattil.extra.PAGE"
        /** Opened for one page («جدد العهد بصفحة واحدة», after days away). */
        const val EXTRA_ONE_PAGE = "dev.rattil.extra.ONE_PAGE"
        const val ACTION_CONTINUE = "dev.rattil.action.CONTINUE"
        private const val SHORTCUT_CONTINUE = "continue"
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val direction = when (event.keyCode) {
            KeyEvent.KEYCODE_VOLUME_DOWN -> 1
            KeyEvent.KEYCODE_VOLUME_UP -> -1
            else -> 0
        }
        if (direction != 0 && viewModel.handlesVolumeKeys()) {
            // Held down, the key repeats: one press, one page.
            if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) viewModel.turnPage(direction)
            return true
        }
        return super.dispatchKeyEvent(event)
    }
}
