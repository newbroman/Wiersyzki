package uk.newbroman.wierszyki

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.os.LocaleListCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import java.io.File
import java.time.LocalDate

class MainActivity : AppCompatActivity(), Phone {

    private lateinit var store: Store
    private lateinit var voice: PhoneVoice
    private lateinit var ear: PhoneEar
    private lateinit var language: Language
    private val support by lazy { Support(this, installedFromPlay()) }
    private val messages = SnackbarHostState()
    private var ready by mutableStateOf(false)

    // A backup waits here while the "save as" screen is open, so it survives Android closing the app behind that screen
    private val waiting by lazy { File(cacheDir, "backup.json") }

    private val saveFile = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) try {
            val out = contentResolver.openOutputStream(uri, "wt") ?: error("no output stream")
            out.use { o -> waiting.inputStream().use { it.copyTo(o) } }
            tell(language.t("backup.saved"))
        } catch (e: Exception) { tell(language.t("backup.failed")) }
        waiting.delete()
    }

    private val pickFile = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            val text = try { contentResolver.openInputStream(uri)?.use { it.reader().readText() } } catch (e: Exception) { null }
            val from = text?.let { store.restore(it) }
            tell(language.t(if (from == null) "set.importBad" else "backup.back"))
            if (from != null && from in Language.ALL && from != language.code) chooseLanguage(from)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Android 15 and later always draw behind the system bars; do the same on older versions
        if (Build.VERSION.SDK_INT < 35) WindowCompat.setDecorFitsSystemWindows(window, false)

        val shelf = PhoneShelf(this)
        store = Store(shelf)
        language = load(currentLanguage())
        val content = Content(asset("content.json"), language)
        ear = PhoneEar(this)
        voice = PhoneVoice(this, store, { language.code }) { tell(language.t("voice.none")) }

        if (Migrate.needed(this, shelf)) Migrate.run(this, shelf, store) { old ->
            ready = true
            if (old != null && old in Language.ALL && old != language.code) chooseLanguage(old)
        } else ready = true

        setContent {
            val dark = isDark(store.look)
            LaunchedEffect(dark) {
                WindowCompat.getInsetsController(window, window.decorView).run { isAppearanceLightStatusBars = !dark; isAppearanceLightNavigationBars = !dark }
            }
            if (ready) Wierszyki(content, language, store, voice, ear, support, this, messages) else Box(Modifier.fillMaxSize())
        }
    }

    private fun asset(name: String) = assets.open(name).use { it.reader().readText() }
    private fun load(code: String) = Language(code, asset("$code.json"))

    /** The language chosen for the app, here or in Android's own settings, or else the first of the phone's that the app has. */
    private fun currentLanguage(): String {
        val chosen = AppCompatDelegate.getApplicationLocales()
        val list = if (chosen.isEmpty) LocaleListCompat.getAdjustedDefault() else chosen
        return (0 until list.size()).firstNotNullOfOrNull { i -> list[i]?.toLanguageTag()?.let { Language.match(it) } } ?: "en"
    }

    private fun tell(message: String) { lifecycleScope.launch { messages.showSnackbar(message) } }

    // ── Phone ──
    override val version = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})"
    override fun open(url: String) = start(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    override fun openStorePage() = start(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$packageName")).setPackage("com.android.vending"))
    override fun openVoiceSettings() = start(Intent("com.android.settings.TTS_SETTINGS"))

    private fun start(intent: Intent) {
        try { startActivity(intent) } catch (e: Exception) { tell(language.t("open.failed")) }
    }

    override fun saveBackup() {
        try {
            waiting.writeText(store.backup(BuildConfig.VERSION_NAME, language.code))
            saveFile.launch("wierszyki-backup-${LocalDate.now()}.json")
        } catch (e: Exception) { tell(language.t("backup.failed")) }
    }

    override fun pickBackup() {
        try { pickFile.launch("*/*") } catch (e: Exception) { tell(language.t("open.failed")) }
    }

    override fun chooseLanguage(code: String) = AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(code))

    private fun installedFromPlay(): Boolean = try {
        val installer = if (Build.VERSION.SDK_INT >= 30) packageManager.getInstallSourceInfo(packageName).installingPackageName
        else @Suppress("DEPRECATION") packageManager.getInstallerPackageName(packageName)
        installer == "com.android.vending"
    } catch (e: Exception) { false }

    override fun onStart() {
        super.onStart()
        support.refresh() // finishes a payment that went through while the app was closed
    }

    override fun onStop() {
        ear.left()
        voice.stop()
        super.onStop()
    }

    override fun onDestroy() {
        ear.cancel()
        voice.close()
        support.close()
        super.onDestroy()
    }
}
