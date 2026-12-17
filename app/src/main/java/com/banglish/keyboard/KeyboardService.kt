package com.banglish.keyboard

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.inputmethodservice.InputMethodService
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputConnection
import android.webkit.JavascriptInterface
import android.webkit.ConsoleMessage
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.ceil

class KeyboardService : InputMethodService() {

    private val diagnosticTag = "BanglishIME"

    @Volatile
    private var currentText = ""

    @Volatile
    private var convertMode = true

    @Volatile
    private var autoTranslateEnabled = false

    @Volatile
    private var banglaLayout = true

    @Volatile
    private var handlingPaste = false

    private var lastKeyboardActionAt = 0L

    private var webView: WebView? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }

    private val isAutoTranslationActive: Boolean
        get() = autoTranslateEnabled

    override fun onCreate() {
        super.onCreate()
        Log.i(diagnosticTag, "SERVICE onCreate")
        DictionaryManager.load(this)
        loadSettings()
        activeInstance = this
    }

    private fun loadSettings() {
        val prefs = getSharedPreferences(
            "keyboard_settings",
            Context.MODE_PRIVATE
        )
        convertMode = prefs.getBoolean("convert_mode", true)
    }

    @SuppressLint("SetJavaScriptEnabled")
override fun onCreateInputView(): View {
    Log.i(diagnosticTag, "VIEW onCreateInputView START")

    loadSettings()
    autoTranslateEnabled = false
    currentText = ""
    handlingPaste = false

    val displayWidthDp =
        resources.displayMetrics.widthPixels /
            resources.displayMetrics.density

    val htmlKeyboardHeight = ceil(
        displayWidthDp * 874.0 / 1080.0
    ).toInt() + 30

    val savedHeight = getSharedPreferences(
        "keyboard_settings",
        Context.MODE_PRIVATE
    ).getInt("keyboard_height", 270)

    val finalHeight = maxOf(
        savedHeight,
        htmlKeyboardHeight + 44
    )

    val container = FrameLayout(this).apply {
        setBackgroundColor(Color.rgb(16, 16, 16))
        minimumHeight = dp(finalHeight)
        layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            dp(finalHeight)
        )
    }

    val browser = WebView(this).apply {
        setBackgroundColor(Color.rgb(16, 16, 16))
        setLayerType(View.LAYER_TYPE_NONE, null)

        visibility = View.VISIBLE
        alpha = 1f

        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.allowFileAccess = true
        settings.allowContentAccess = false
        settings.allowFileAccessFromFileURLs = true
        settings.allowUniversalAccessFromFileURLs = false
        settings.mixedContentMode =
            android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW

        addJavascriptInterface(
            KeyboardBridge(),
            "AndroidImeBridge"
        )

        webChromeClient = object : WebChromeClient() {
            override fun onConsoleMessage(
                message: ConsoleMessage
            ): Boolean {
                Log.e(
                    diagnosticTag,
                    "JS CONSOLE: ${message.message()} | LINE=${message.lineNumber()} | SOURCE=${message.sourceId()}"
                )
                return true
            }
        }

        webViewClient = object : WebViewClient() {

            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?
            ): Boolean {
                val url = request?.url?.toString() ?: return true

                return !(
                    url.startsWith("file:///android_asset/keyboard/") ||
                    url == "about:blank"
                )
            }

            override fun onPageStarted(
                view: WebView?,
                url: String?,
                favicon: android.graphics.Bitmap?
            ) {
                Log.i(diagnosticTag, "WEBVIEW START: $url")
            }

            override fun onPageFinished(
                view: WebView?,
                url: String?
            ) {
                Log.i(diagnosticTag, "WEBVIEW FINISHED: $url")

                view?.let { web ->
                    web.visibility = View.VISIBLE
                    web.alpha = 1f
                    web.requestLayout()
                    web.invalidate()

                    web.evaluateJavascript("""
                        (function() {
                            const k = document.getElementById('keyboard');
                            const keys = document.querySelectorAll('.key');
                            const visible = document.querySelectorAll('.key:not(.hidden-layout)');
                            const imgs = document.querySelectorAll('.key img');
                            return JSON.stringify({
                                ready: document.readyState,
                                body: !!document.body,
                                keyboard: !!k,
                                keyboardWidth: k ? k.getBoundingClientRect().width : 0,
                                keyboardHeight: k ? k.getBoundingClientRect().height : 0,
                                totalKeys: keys.length,
                                visibleKeys: visible.length,
                                images: imgs.length,
                                loadedImages: Array.from(imgs).filter(i => i.complete && i.naturalWidth > 0).length,
                                background: document.body ? getComputedStyle(document.body).backgroundColor : 'none'
                            });
                        })();
                    """.trimIndent()) { result ->
                        Log.i(diagnosticTag, "WEBVIEW DOM CHECK: $result")
                    }
                }
            }

            override fun onReceivedError(
                view: WebView?,
                request: WebResourceRequest?,
                error: android.webkit.WebResourceError?
            ) {
                Log.e(
                    diagnosticTag,
                    "WEBVIEW ERROR: ${error?.errorCode} ${error?.description} URL=${request?.url}"
                )
            }
        }

        isVerticalScrollBarEnabled = false
        isHorizontalScrollBarEnabled = false
    }

    webView = browser

    container.addView(
        browser,
        FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
    )
container.minimumHeight = dp(finalHeight)
    container.layoutParams = ViewGroup.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        dp(finalHeight)
    )

    container.post {
        window.window?.setLayout(
            ViewGroup.LayoutParams.MATCH_PARENT,
            dp(finalHeight)
        )

        browser.loadUrl(
            "file:///android_asset/keyboard/index.html"
        )

        container.requestLayout()
        browser.requestLayout()
        browser.invalidate()
    }

    return container
}

private fun updateComposition() {

        val connection = currentInputConnection ?: return

        val display = when {
            banglaLayout && isAutoTranslationActive ->
                currentText

            banglaLayout ->
                currentText

            isAutoTranslationActive ->
                DictionaryManager.transliterate(currentText)

            else ->
                currentText
        }

        connection.setComposingText(display, 1)
    }

    private fun convertOutput(text: String): String {

        if (!isAutoTranslationActive) return text

        return if (banglaLayout) {
            DictionaryManager.toBanglish(text)
        } else {
            DictionaryManager.transliterate(text)
        }
    }

    private fun commitComposition(addSpace: Boolean = false) {

        val connection = currentInputConnection ?: return

        if (currentText.isNotEmpty()) {

            val output = convertOutput(currentText)

            connection.commitText(
                output + if (addSpace) " " else "",
                1
            )

        } else if (addSpace) {
            connection.commitText(" ", 1)
        }

        currentText = ""
        lastKeyboardActionAt = SystemClock.uptimeMillis()
    }

    private fun insertText(
        text: String,
        language: String
    ) {

        val connection = currentInputConnection ?: return

        lastKeyboardActionAt = SystemClock.uptimeMillis()

        val newBanglaLayout = language == "bn"

        if (newBanglaLayout != banglaLayout) {
            commitComposition()
            banglaLayout = newBanglaLayout
        }

        text.forEach { character ->

            when (character) {

                ' ' -> commitComposition(true)

                '\n' -> {
                    commitComposition()
                    connection.commitText("\n", 1)
                }

                else -> currentText += character
            }
        }

        if (currentText.isNotEmpty()) {
            updateComposition()
        }
    }

    private fun deleteText() {

        val connection = currentInputConnection ?: return

        lastKeyboardActionAt = SystemClock.uptimeMillis()

        if (currentText.isNotEmpty()) {

            val lastCodePointStart =
                currentText.offsetByCodePoints(
                    currentText.length,
                    -1
                )

            currentText = currentText.substring(
                0,
                lastCodePointStart
            )

            if (currentText.isEmpty()) {
                connection.setComposingText("", 1)
                connection.finishComposingText()
            } else {
                updateComposition()
            }

        } else {

            val selected = connection.getSelectedText(0)

            if (!selected.isNullOrEmpty()) {
                connection.commitText("", 1)
            } else {
                connection.deleteSurroundingText(1, 0)
            }
        }
    }

    private fun buildSuggestions(language: String): String {

        if (!isAutoTranslationActive || currentText.isBlank()) {
            return "[]"
        }

        val suggestions = if (language == "bn") {
            DictionaryManager.getBanglishSuggestions(currentText)
        } else {
            DictionaryManager.getBanglaSuggestions(currentText)
        }

        return JSONArray(suggestions).toString()
    }

    private fun chooseSuggestion(
        word: String,
        language: String
    ) {

        val connection = currentInputConnection ?: return

        lastKeyboardActionAt = SystemClock.uptimeMillis()
        banglaLayout = language == "bn"

        connection.commitText(word, 1)
        currentText = ""
    }

    private fun translateCurrentText(language: String) {

        val connection = currentInputConnection ?: return

        val source: String
        val replaceBeforeCursor: Boolean

        when {

            currentText.isNotEmpty() -> {
                source = currentText
                replaceBeforeCursor = false
            }

            !connection.getSelectedText(0).isNullOrEmpty() -> {
                source = connection.getSelectedText(0).toString()
                replaceBeforeCursor = false
            }

            else -> {
                val before = connection
                    .getTextBeforeCursor(500, 0)
                    ?.toString()
                    .orEmpty()

                source = before.takeLastWhile {
                    !it.isWhitespace()
                }

                replaceBeforeCursor = true
            }
        }

        if (source.isBlank()) return

        val translated = if (language == "bn") {
            DictionaryManager.toBanglish(source)
        } else {
            DictionaryManager.transliterate(source)
        }

        if (replaceBeforeCursor) {
            connection.deleteSurroundingText(
                source.length,
                0
            )
        }

        connection.commitText(translated, 1)
        currentText = ""
        lastKeyboardActionAt = SystemClock.uptimeMillis()
    }

    private fun toggleAutoTranslation() {

        autoTranslateEnabled = !autoTranslateEnabled

        val state = autoTranslateEnabled

        webView?.evaluateJavascript(
            "window.setNativeConvertState($state);",
            null
        )

        // OFF করলে চলমান composition-ও স্বাভাবিক লেখা হিসেবে রাখবে।
        if (!autoTranslateEnabled && currentText.isNotEmpty()) {
            val connection = currentInputConnection
            connection?.setComposingText(currentText, 1)
        }

        if (autoTranslateEnabled && currentText.isNotEmpty()) {
            updateComposition()
        }

        refreshSuggestions()
    }

    private fun refreshSuggestions() {
        webView?.evaluateJavascript(
            "refreshNativeSuggestions();",
            null
        )
    }

    /*
     * Paste শনাক্তকরণ:
     * কিছু অ্যাপ Paste-এর পরে selection update পাঠায়।
     * নতুন cursor position আগের চেয়ে কয়েক অক্ষর এগোলে
     * inserted text নিয়ে অনুবাদের চেষ্টা করা হয়।
     */
    override fun onUpdateSelection(
        oldSelStart: Int,
        oldSelEnd: Int,
        newSelStart: Int,
        newSelEnd: Int,
        candidatesStart: Int,
        candidatesEnd: Int
    ) {
        super.onUpdateSelection(
            oldSelStart,
            oldSelEnd,
            newSelStart,
            newSelEnd,
            candidatesStart,
            candidatesEnd
        )

        if (!isAutoTranslationActive) return
        if (handlingPaste || currentText.isNotEmpty()) return

        val insertedLength = newSelStart - oldSelStart

        if (insertedLength <= 1 || insertedLength > 1000) return

        // কিবোর্ডের নিজস্ব টাইপিংকে Paste হিসেবে ধরবে না।
        val elapsed =
            SystemClock.uptimeMillis() - lastKeyboardActionAt

        if (elapsed < 400) return

        val connection = currentInputConnection ?: return

        val pastedText = connection
            .getTextBeforeCursor(insertedLength, 0)
            ?.toString()
            ?: return

        if (pastedText.length != insertedLength) return
        if (pastedText.isBlank()) return

        val translated = if (banglaLayout) {
            DictionaryManager.toBanglish(pastedText)
        } else {
            DictionaryManager.transliterate(pastedText)
        }

        if (translated == pastedText) return

        handlingPaste = true

        mainHandler.post {

            val currentConnection = currentInputConnection

            if (currentConnection != null) {
                currentConnection.deleteSurroundingText(
                    pastedText.length,
                    0
                )

                currentConnection.commitText(
                    translated,
                    1
                )
            }

            lastKeyboardActionAt = SystemClock.uptimeMillis()
            handlingPaste = false
        }
    }

    private fun toggleConvertMode() {

        commitComposition()

        convertMode = !convertMode

        getSharedPreferences(
            "keyboard_settings",
            Context.MODE_PRIVATE
        ).edit()
            .putBoolean("convert_mode", convertMode)
            .apply()

        val state = convertMode

        webView?.evaluateJavascript(
            "window.setNativeConvertState($state);",
            null
        )
    }

    private inner class KeyboardBridge {

        @JavascriptInterface
        fun getDictionaryDiagnostics(): String {
            val result = JSONObject()

            try {
                result.put("loaded", DictionaryManager.isLoaded())
                result.put("wordCount", DictionaryManager.getWordCount())
                result.put("banglishToBangla", DictionaryManager.transliterate("ami"))
                result.put("banglaToBanglish", DictionaryManager.toBanglish("আমি"))
                result.put("banglaSuggestions",
                    JSONArray(DictionaryManager.getBanglaSuggestions("ami")))
                result.put("banglishSuggestions",
                    JSONArray(DictionaryManager.getBanglishSuggestions("আমি")))
            } catch (e: Exception) {
                result.put("error", e.message ?: "Unknown error")
            }

            return result.toString()
        }

        @JavascriptInterface
        fun typeText(text: String, language: String) {
            mainHandler.post {
                insertText(text, language)
            }
        }

        @JavascriptInterface
        fun backspace(language: String) {
            mainHandler.post {
                banglaLayout = language == "bn"
                deleteText()
            }
        }

        @JavascriptInterface
        fun getSuggestions(language: String): String {
            return buildSuggestions(language)
        }

        @JavascriptInterface
        fun selectSuggestion(
            word: String,
            language: String
        ) {
            mainHandler.post {
                chooseSuggestion(word, language)
            }
        }

        @JavascriptInterface
        fun translate(language: String) {
            mainHandler.post {
                translateCurrentText(language)
            }
        }

        @JavascriptInterface
        fun startVoiceRecognition(language: String) {
            mainHandler.post {
                val intent = android.content.Intent(
                    this@KeyboardService,
                    VoiceRecognitionActivity::class.java
                ).apply {
                    addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                    putExtra(
                        VoiceRecognitionActivity.EXTRA_LANGUAGE_CODE,
                        if (language == "bn") "bn" else "en"
                    )
                }

                try {
                    startActivity(intent)
                } catch (error: Exception) {
                    Log.e(diagnosticTag, "VOICE launch failed", error)
                }
            }
        }

        @JavascriptInterface
        fun toggleAutoTranslation() {
            mainHandler.post {
                this@KeyboardService.toggleAutoTranslation()
            }
        }

        @JavascriptInterface
        fun getAutoTranslationState(): Boolean {
            return autoTranslateEnabled
        }

        @JavascriptInterface
        fun toggleConvert() {
            mainHandler.post {
                toggleConvertMode()
            }
        }

        @JavascriptInterface
        fun getConvertMode(): Boolean {
            return convertMode
        }
    }

    override fun onStartInput(
        attribute: android.view.inputmethod.EditorInfo?,
        restarting: Boolean
    ) {
        super.onStartInput(attribute, restarting)
        Log.i(diagnosticTag, "INPUT onStartInput")

        currentText = ""
        handlingPaste = false
    }

    override fun onFinishInput() {
        super.onFinishInput()
        Log.i(diagnosticTag, "INPUT onFinishInput")

        currentText = ""
        handlingPaste = false
        currentInputConnection?.finishComposingText()
    }

    override fun onDestroy() {
        Log.i(diagnosticTag, "SERVICE onDestroy")

        webView?.let { browser ->
            browser.stopLoading()
            browser.removeJavascriptInterface("AndroidImeBridge")
            browser.destroy()
        }

        webView = null
        if (activeInstance === this) {
            activeInstance = null
        }
        super.onDestroy()
    }

    companion object {
        @Volatile
        private var activeInstance: KeyboardService? = null

        fun deliverVoiceResult(text: String, language: String) {
            val service = activeInstance ?: return

            service.mainHandler.post {
                service.insertText(text, language)
            }
        }
    }
}
