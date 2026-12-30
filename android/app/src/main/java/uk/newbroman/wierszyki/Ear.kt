package uk.newbroman.wierszyki

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** What a screen needs in order to listen to the learner. */
interface Listener {
    /** The name of the button that is listening now, or null. */
    val listening: String?
    /** What went wrong the last time: an English text for [Language.x], with the name of its button. */
    val trouble: Pair<String, String>?
    fun listen(name: String, heard: (List<String>) -> Unit)
    /** The learner has finished: the service works out what it has heard so far. */
    fun finish()
    fun cancel()
}

/**
 * The phone's speech service, listening while the words stay in view (Martin, 30 Dec 2026). That needs the microphone
 * permission, asked for at the first tap of a microphone. Only without it, or without a service that listens for apps, does
 * the phone's own speech window open instead. Make it before the activity starts.
 */
class PhoneEar(private val activity: ComponentActivity) : Listener {
    override var listening by mutableStateOf<String?>(null); private set
    override var trouble by mutableStateOf<Pair<String, String>?>(null); private set

    private var recognizer: SpeechRecognizer? = null
    private var finished = false

    /** A speech service that never answers must not leave the button listening for ever. */
    private val main = Handler(Looper.getMainLooper())
    private val noReply = Runnable { if (recognizer != null) { release(); hearInWindow() } }
    private var tell: (List<String>) -> Unit = {}

    private val askMicrophone = activity.registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) hearInApp() else hearInWindow()
    }

    private val window = activity.registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        done(result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS).orEmpty(), SILENCE)
    }

    override fun listen(name: String, heard: (List<String>) -> Unit) {
        cancel()
        trouble = null
        listening = name
        tell = heard
        when {
            !SpeechRecognizer.isRecognitionAvailable(activity) -> hearInWindow()
            activity.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED -> hearInApp()
            else -> askMicrophone.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    override fun finish() {
        finished = true
        try { recognizer?.stopListening() } catch (e: Exception) { done(emptyList(), SILENCE) }
    }

    override fun cancel() { release(); listening = null; tell = {} }

    private fun done(heard: List<String>, why: String) {
        val name = listening ?: return
        val to = tell
        cancel()
        if (heard.any { it.isNotBlank() }) to(heard) else trouble = name to why
    }

    private fun release() {
        main.removeCallbacks(noReply)
        val ear = recognizer ?: return
        recognizer = null
        try { ear.cancel(); ear.destroy() } catch (e: Exception) { /* the service has already gone */ }
    }

    private fun request() = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pl-PL")
        .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)

    private fun hearInWindow() {
        try { window.launch(request()) } catch (e: Exception) { done(emptyList(), "Polish recognition isn't available on this device.") }
    }

    private fun hearInApp() {
        val ear = try { SpeechRecognizer.createSpeechRecognizer(activity) } catch (e: Exception) { hearInWindow(); return }
        recognizer = ear
        finished = false
        ear.setRecognitionListener(object : RecognitionListener {
            override fun onResults(results: Bundle?) {
                if (recognizer === ear) done(results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty(), SILENCE)
            }

            override fun onError(error: Int) {
                if (recognizer !== ear) return
                when {
                    finished || error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> done(emptyList(), SILENCE)
                    error == SpeechRecognizer.ERROR_NETWORK || error == SpeechRecognizer.ERROR_NETWORK_TIMEOUT ||
                        error == SpeechRecognizer.ERROR_SERVER -> done(emptyList(), "Network error — speech recognition needs an internet connection.")
                    error == SpeechRecognizer.ERROR_AUDIO -> done(emptyList(), "Could not start the microphone.")
                    else -> { release(); hearInWindow() } // no Polish in this service, or it will not listen for the app
                }
            }

            override fun onReadyForSpeech(params: Bundle?) { if (recognizer === ear) main.removeCallbacks(noReply) }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        try { ear.startListening(request()); main.postDelayed(noReply, 8000) } catch (e: Exception) { release(); hearInWindow() }
    }

    /** Leaving the app closes the microphone. The phone's own window and the permission question also pause the app: those go on. */
    fun left() { if (recognizer != null) cancel() }

    private companion object { const val SILENCE = "I didn't hear anything — try again." }
}
