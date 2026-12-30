package uk.newbroman.wierszyki

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.webkit.JavascriptInterface
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.webkit.WebViewAssetLoader
import org.json.JSONArray
import java.io.File
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var webView: WebView
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var fileChooser: ValueCallback<Array<Uri>>? = null

    // A backup waits here while the "save as" screen is open. It is a file, not a
    // field, so it survives Android closing the app behind that screen.
    private val pendingExport by lazy { File(cacheDir, "backup.json") }

    private val saveFile =
        registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
            if (uri != null) writeExport(uri)
            pendingExport.delete()
        }

    private val pickFile =
        registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            fileChooser?.onReceiveValue(if (uri == null) null else arrayOf(uri))
            fileChooser = null
        }

    // The phone's speech service listens while the page stays in view. That needs the microphone permission.
    private var recognizer: SpeechRecognizer? = null
    private var learnerStopped = false

    private val askMicrophone =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) listenInPage() else listenInWindow()
        }

    // Without the permission, or without a service that can listen for apps, the phone's own speech window
    // opens instead. It covers part of the page.
    private val hearAnswer =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val heard = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            sendHeard(heard ?: emptyList())
        }

    private val support by lazy {
        Support(this, installedFromPlay()) { state ->
            webView.evaluateJavascript("window.__support && window.__support($state)", null)
        }
    }

    private val assetLoader by lazy {
        WebViewAssetLoader.Builder()
            .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(this))
            .build()
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Android 15 and later always draw behind the system bars; do the same on older versions
        if (Build.VERSION.SDK_INT < 35) WindowCompat.setDecorFitsSystemWindows(window, false)

        webView = WebView(this).apply {
            setBackgroundColor(Color.parseColor("#1a1208"))
            layoutParams = android.view.ViewGroup.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                android.view.ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
        // Native TTS engine — Android WebView does not implement speechSynthesis,
        // so the page's speech is routed here (tools/app-page/bridge.js).
        tts = TextToSpeech(this) { status ->
            ttsReady = status == TextToSpeech.SUCCESS
            webView.post { webView.evaluateJavascript("window.__voicesChanged && window.__voicesChanged()", null) }
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(id: String?) { fireTtsEvent(id, "start") }
                override fun onDone(id: String?) { fireTtsEvent(id, "end") }
                @Deprecated("deprecated base")
                override fun onError(id: String?) { fireTtsEvent(id, "error") }
                override fun onError(id: String?, errorCode: Int) { fireTtsEvent(id, "error") }
            })
        }

        // The page stays clear of the bars, the camera cutout and the keyboard; only the dark
        // background runs behind them.
        val root = FrameLayout(this).apply {
            setBackgroundColor(Color.parseColor("#1a1208"))
            addView(webView)
        }
        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val safe = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or
                    WindowInsetsCompat.Type.displayCutout() or
                    WindowInsetsCompat.Type.ime()
            )
            view.setPadding(safe.left, safe.top, safe.right, safe.bottom)
            WindowInsetsCompat.CONSUMED
        }
        setContentView(root)

        with(webView.settings) {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            mediaPlaybackRequiresUserGesture = false
            useWideViewPort = true
            loadWithOverviewMode = true
            // Pinch to zoom, without the old on-screen + and - buttons
            builtInZoomControls = true
            displayZoomControls = false
            cacheMode = android.webkit.WebSettings.LOAD_DEFAULT
        }

        webView.addJavascriptInterface(TtsBridge(), "AndroidTTS")
        webView.addJavascriptInterface(FileBridge(), "AndroidFiles")
        webView.addJavascriptInterface(AppBridge(), "AndroidApp")
        webView.addJavascriptInterface(SpeechBridge(), "AndroidSpeech")
        webView.addJavascriptInterface(SupportBridge(), "AndroidSupport")

        // Without a WebChromeClient, file inputs and confirm() do nothing in a WebView
        webView.webChromeClient = object : WebChromeClient() {
            override fun onShowFileChooser(
                view: WebView,
                callback: ValueCallback<Array<Uri>>,
                params: FileChooserParams
            ): Boolean {
                fileChooser?.onReceiveValue(null)
                fileChooser = callback
                return try {
                    pickFile.launch("*/*"); true
                } catch (e: Exception) { fileChooser = null; false }
            }
        }

        webView.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(
                view: WebView,
                request: WebResourceRequest
            ): WebResourceResponse? {
                // The page gets its own files and nothing else.
                val own = assetLoader.shouldInterceptRequest(request.url)
                if (own != null || request.url.scheme !in listOf("http", "https")) return own
                return WebResourceResponse("text/plain", "utf-8", 403, "Blocked", emptyMap(), null)
            }

            override fun shouldOverrideUrlLoading(
                view: WebView,
                request: WebResourceRequest
            ): Boolean {
                val url = request.url
                if (url.host == "appassets.androidplatform.net") return false
                return try {
                    startActivity(Intent(Intent.ACTION_VIEW, url)); true
                } catch (e: Exception) { false }
            }
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (webView.canGoBack()) webView.goBack() else finish()
            }
        })

        if (savedInstanceState == null) {
            webView.loadUrl("https://appassets.androidplatform.net/assets/app.html")
        }
    }

    private fun installedFromPlay(): Boolean = try {
        val installer = if (Build.VERSION.SDK_INT >= 30) {
            packageManager.getInstallSourceInfo(packageName).installingPackageName
        } else {
            @Suppress("DEPRECATION") packageManager.getInstallerPackageName(packageName)
        }
        installer == "com.android.vending"
    } catch (e: Exception) { false }

    private fun fireTtsEvent(id: String?, type: String) {
        if (id == null) return
        webView.post {
            webView.evaluateJavascript("window.__ttsEvent && window.__ttsEvent('$id','$type')", null)
        }
    }

    private fun sendHeard(heard: List<String>) {
        val list = JSONArray(heard).toString()
        webView.evaluateJavascript("window.__heard && window.__heard($list)", null)
    }

    private fun sendNotHeard(why: String) {
        webView.evaluateJavascript("window.__notHeard && window.__notHeard('$why')", null)
    }

    private fun speechRequest() = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pl-PL")
        .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)

    private fun listenInWindow() {
        try {
            hearAnswer.launch(speechRequest())
        } catch (e: Exception) {
            toast("This phone has no speech service. You can still read, listen and do the quizzes.")
            sendHeard(emptyList())
        }
    }

    private fun listenInPage() {
        stopListening()
        val ear = try {
            SpeechRecognizer.createSpeechRecognizer(this)
        } catch (e: Exception) { listenInWindow(); return }
        recognizer = ear
        learnerStopped = false
        ear.setRecognitionListener(object : RecognitionListener {
            override fun onResults(results: Bundle?) {
                if (recognizer !== ear) return
                stopListening()
                sendHeard(results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION) ?: emptyList())
            }

            override fun onError(error: Int) {
                if (recognizer !== ear) return
                stopListening()
                if (learnerStopped) { sendNotHeard("no-speech"); return }
                when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> sendNotHeard("no-speech")
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
                    SpeechRecognizer.ERROR_SERVER -> sendNotHeard("network")
                    SpeechRecognizer.ERROR_AUDIO -> sendNotHeard("audio-capture")
                    else -> listenInWindow() // no Polish in this service, or it will not listen for the app
                }
            }

            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        try {
            ear.startListening(speechRequest())
        } catch (e: Exception) { stopListening(); listenInWindow() }
    }

    private fun stopListening() {
        val ear = recognizer ?: return
        recognizer = null
        try { ear.destroy() } catch (e: Exception) { /* the service has already gone */ }
    }

    private fun localeFor(lang: String): Locale = when {
        lang.startsWith("en") -> Locale.UK
        else -> Locale("pl", "PL")
    }

    inner class TtsBridge {
        @JavascriptInterface
        fun speak(id: String, text: String, lang: String, rate: Float, pitch: Float) {
            val engine = tts
            if (engine == null || !ttsReady) { fireTtsEvent(id, "error"); return }
            val langResult = engine.setLanguage(localeFor(lang))
            if (langResult == TextToSpeech.LANG_MISSING_DATA ||
                langResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                fireTtsEvent(id, "error"); return
            }
            engine.setSpeechRate(if (rate > 0f) rate else 1f)
            engine.setPitch(if (pitch > 0f) pitch else 1f)
            engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, id)
        }

        /** Whether the phone's speech engine can speak Polish now. */
        @JavascriptInterface
        fun hasPolish(): Boolean = try {
            ttsReady && (tts?.isLanguageAvailable(localeFor("pl")) ?: -2) >= TextToSpeech.LANG_AVAILABLE
        } catch (e: Exception) { false }

        @JavascriptInterface
        fun stop() { tts?.stop() }
    }

    inner class AppBridge {
        @JavascriptInterface
        fun version(): String = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})"

        @JavascriptInterface
        fun fromPlay(): Boolean = installedFromPlay()

        @JavascriptInterface
        fun openStorePage() {
            runOnUiThread {
                try {
                    startActivity(
                        Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$packageName"))
                            .setPackage("com.android.vending")
                    )
                } catch (e: Exception) { toast("Google Play could not be opened.") }
            }
        }
    }

    inner class SupportBridge {
        @JavascriptInterface
        fun refresh() { runOnUiThread { support.refresh() } }

        @JavascriptInterface
        fun buy(id: String) { runOnUiThread { support.buy(id) } }
    }

    inner class SpeechBridge {
        @JavascriptInterface
        fun listen() {
            runOnUiThread {
                when {
                    !SpeechRecognizer.isRecognitionAvailable(this@MainActivity) -> listenInWindow()
                    checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED -> listenInPage()
                    else -> askMicrophone.launch(Manifest.permission.RECORD_AUDIO)
                }
            }
        }

        /** The learner has finished: the service works out what it heard so far. */
        @JavascriptInterface
        fun stop() {
            runOnUiThread {
                learnerStopped = true
                try { recognizer?.stopListening() } catch (e: Exception) { stopListening(); sendNotHeard("no-speech") }
            }
        }
    }

    inner class FileBridge {
        @JavascriptInterface
        fun saveText(name: String, text: String) {
            runOnUiThread {
                try {
                    pendingExport.writeText(text)
                    saveFile.launch(name)
                } catch (e: Exception) { toast("The backup could not be saved.") }
            }
        }
    }

    private fun writeExport(uri: Uri) {
        try {
            val out = contentResolver.openOutputStream(uri, "wt") ?: error("no output stream")
            out.use { o -> pendingExport.inputStream().use { it.copyTo(o) } }
            toast("Backup saved.")
        } catch (e: Exception) { toast("The backup could not be saved.") }
    }

    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_LONG).show()

    override fun onStop() {
        if (recognizer != null) { stopListening(); sendNotHeard("no-speech") }
        super.onStop()
    }

    override fun onDestroy() {
        stopListening()
        tts?.stop(); tts?.shutdown(); tts = null
        support.close()
        super.onDestroy()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState); webView.saveState(outState)
    }

    override fun onRestoreInstanceState(savedInstanceState: Bundle) {
        super.onRestoreInstanceState(savedInstanceState); webView.restoreState(savedInstanceState)
    }
}
