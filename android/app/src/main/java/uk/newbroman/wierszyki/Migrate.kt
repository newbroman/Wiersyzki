package uk.newbroman.wierszyki

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.webkit.WebViewAssetLoader
import org.json.JSONObject
import org.json.JSONTokener
import java.io.File

/**
 * Up to 1.14.1 the app was the web page in a window (a WebView), which kept what the learner saved in the page's own storage.
 * The first start after that reads the storage once and gives it to the [Store]. The old storage itself is left as it is.
 */
object Migrate {
    private const val DONE = "takenOver"

    fun needed(activity: Activity, shelf: Shelf): Boolean =
        shelf.get(DONE) == null && File(activity.applicationInfo.dataDir, "app_webview").exists()

    /** Calls [then] on the main thread with the language that was chosen there, or null. If it fails, the next start tries again. */
    @SuppressLint("SetJavaScriptEnabled")
    fun run(activity: Activity, shelf: Shelf, store: Store, then: (String?) -> Unit) {
        var open = true
        var view: WebView? = null
        fun end(language: String?) {
            if (!open) return
            open = false
            view?.destroy()
            then(language)
        }
        Handler(Looper.getMainLooper()).postDelayed({ end(null) }, 6000)
        try {
            val page = WebView(activity)
            view = page
            // The storage belongs to the address that the page had
            val assets = WebViewAssetLoader.Builder().addPathHandler("/assets/") { _ ->
                WebResourceResponse("text/html", "utf-8", "<!doctype html><title>-</title>".byteInputStream())
            }.build()
            page.settings.javaScriptEnabled = true
            page.settings.domStorageEnabled = true
            page.webViewClient = object : WebViewClient() {
                override fun shouldInterceptRequest(v: WebView, request: WebResourceRequest) = assets.shouldInterceptRequest(request.url)
                override fun onPageFinished(v: WebView, url: String) {
                    v.evaluateJavascript("JSON.stringify(Object.assign({}, localStorage))") { answer ->
                        val saved = try { JSONObject(JSONTokener(answer).nextValue() as String) } catch (e: Exception) { null }
                        if (open && saved != null) {
                            store.takeOver(saved)
                            shelf.put(DONE, "true")
                        }
                        end(saved?.optString("uiLang")?.trim('"')?.ifEmpty { null })
                    }
                }
            }
            page.loadUrl("https://appassets.androidplatform.net/assets/app.html")
        } catch (e: Exception) { end(null) } // the phone's WebView is being updated, or is missing
    }
}

class PhoneShelf(context: Context) : Shelf {
    private val prefs = context.getSharedPreferences("learner", Context.MODE_PRIVATE)
    override fun get(key: String): String? = prefs.getString(key, null)
    override fun put(key: String, value: String) { prefs.edit().putString(key, value).apply() }
}
