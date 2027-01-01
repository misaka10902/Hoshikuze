package moe.hoshikuze.reader
import android.content.Intent
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.os.SystemClock
import android.view.KeyEvent
import android.view.View
import android.view.ViewTreeObserver
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.SideEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.os.BundleCompat
import androidx.core.view.WindowCompat
import moe.hoshikuze.reader.data.prefs.AppPrefs
import moe.hoshikuze.reader.ui.nav.AppNavHost
import moe.hoshikuze.reader.ui.reader.ReaderWindowBrightness
import moe.hoshikuze.reader.ui.theme.HoshikuzeTheme
import moe.hoshikuze.reader.ui.theme.rememberResolvedScheme
import moe.hoshikuze.reader.ui.theme.ThemeConfig
import moe.hoshikuze.reader.util.KeyEventBus
import org.koin.android.ext.android.inject
class MainActivity : androidx.fragment.app.FragmentActivity() {
    internal val readerBrightness by lazy { ReaderWindowBrightness(this) }
    private val keyEventBus: KeyEventBus by inject()
    private val appPrefs: AppPrefs by inject()
    private var externalFiles by mutableStateOf<List<Intent>>(emptyList())
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        @Suppress("DEPRECATION")
        window.setNavigationBarContrastEnforced(false)
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) {
            receiveExternalFile(intent)
        } else {
            externalFiles = BundleCompat.getParcelableArrayList(savedInstanceState, EXTERNAL_FILES, Intent::class.java)
                .orEmpty()
        }
        holdFirstFrameUntilThemed()
        setContent {
            val loadedTheme by appPrefs.themeState.collectAsStateWithLifecycle()
            val themeConfig = loadedTheme ?: ThemeConfig()
            SideEffect { if (loadedTheme != null) themed = true }
            val systemDark = isSystemInDarkTheme()
            val (scheme, dark) = rememberResolvedScheme(themeConfig, systemDark)
            val view = LocalView.current
            SideEffect {
                window.setBackgroundDrawable(ColorDrawable(scheme.surface.toArgb()))
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
            }
            HoshikuzeTheme(config = themeConfig) {
                moe.hoshikuze.reader.ui.comic.JmSession.Host()
                AppNavHost(
                    externalFile = externalFiles.firstOrNull(),
                    onExternalFileHandled = { request -> externalFiles = externalFiles.filterNot { it === request } },
                )
            }
        }
    }
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        receiveExternalFile(intent)
    }
    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putParcelableArrayList(EXTERNAL_FILES, ArrayList(externalFiles))
    }
    private fun receiveExternalFile(intent: Intent) {
        val uri = intent.data ?: return
        if (intent.action != Intent.ACTION_VIEW || uri.scheme != "content") return
        if (externalFiles.any { it.data == uri }) return
        externalFiles = externalFiles + Intent(Intent.ACTION_VIEW).setDataAndType(uri, intent.type)
    }
    @Volatile
    private var themed = false
    private fun holdFirstFrameUntilThemed() {
        if (themed) return
        val content = findViewById<View>(android.R.id.content)
        val start = SystemClock.uptimeMillis()
        content.viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                val go = themed || SystemClock.uptimeMillis() - start > THEME_WAIT_MS
                if (go) content.viewTreeObserver.removeOnPreDrawListener(this)
                return go
            }
        })
    }
    private companion object {
        const val THEME_WAIT_MS = 300L
        const val EXTERNAL_FILES = "external_book_requests"
    }
    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) {
            if (event?.repeatCount == 0 &&
                keyEventBus.onVolumeKey(keyCode == KeyEvent.KEYCODE_VOLUME_UP)
            ) return true
            if (keyEventBus.volumeFlipEnabled) return true
        }
        return super.onKeyDown(keyCode, event)
    }
    override fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean {
        if ((keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) &&
            keyEventBus.volumeFlipEnabled
        ) return true
        return super.onKeyUp(keyCode, event)
    }
}
