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
import android.widget.TextView
import android.widget.ScrollView
import android.widget.Button
import android.view.Gravity
import android.view.ViewGroup
import android.view.inputmethod.InputConnection
import android.view.inputmethod.EditorInfo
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
    private var composingStart = -1
    private var composingEnd = -1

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

    private val diagnosticErrors = mutableListOf<String>()

    @Volatile
    private var diagnosticDom = "পৃষ্ঠা এখনো পরীক্ষা করা হয়নি"


    private val diagnosticStages = mutableListOf<String>()

    private fun recordDiagnosticStage(stage: String) {
        val time = java.text.SimpleDateFormat(
            "HH:mm:ss.SSS",
            java.util.Locale.getDefault()
        ).format(java.util.Date())

        synchronized(diagnosticStages) {
            if (diagnosticStages.size >= 150) {
                diagnosticStages.removeAt(0)
            }
            diagnosticStages.add("$time | $stage")
        }
    }

    private fun getSystemDiagnosticInfo(): String {
        return buildString {
            appendLine("Android: ${android.os.Build.VERSION.RELEASE}")
            appendLine("SDK: ${android.os.Build.VERSION.SDK_INT}")
            appendLine("Device: ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}")
            appendLine("WebView exists: ${webView != null}")
            appendLine("InputConnection available: ${currentInputConnection != null}")
            appendLine("Input view active: ${isInputViewShown}")
            appendLine("Main thread: ${Looper.myLooper() == Looper.getMainLooper()}")
        }
    }

    private fun addDiagnosticError(message: String) {
        synchronized(diagnosticErrors) {
            if (diagnosticErrors.size >= 100) {
                diagnosticErrors.removeAt(0)
            }
            diagnosticErrors.add(message)
        }
    }

    private fun showDiagnosticReport(container: FrameLayout) {
        val errors = synchronized(diagnosticErrors) {
            diagnosticErrors.toList()
        }

        val stages = synchronized(diagnosticStages) {
            diagnosticStages.toList()
        }

        val report = buildString {
            appendLine("BANGLISH KEYBOARD DIAGNOSTIC")
            appendLine("সময়: ${java.text.SimpleDateFormat("dd/MM/yyyy HH:mm:ss", java.util.Locale.getDefault()).format(java.util.Date())}")
            appendLine()
            appendLine("ANDROID SYSTEM STATUS")
            appendLine(getSystemDiagnosticInfo())
            appendLine()
            appendLine("WEBVIEW STATUS")
            appendLine(diagnosticDom)
            appendLine()
            appendLine("ERROR COUNT: ${errors.size}")
            appendLine()
            appendLine("STARTUP / SYSTEM EVENT HISTORY")
            if (stages.isEmpty()) appendLine("কোনো stage record নেই।")
            else stages.forEach { appendLine(it) }
            appendLine()
            if (errors.isEmpty()) appendLine("এখনো কোনো error ধরা পড়েনি।")
            else errors.forEachIndexed { index, error ->
                appendLine("${index + 1}. $error")
            }
        }

        if (container.findViewWithTag<View>("diagnostic_report_panel") != null) {
            return
        }

        val panel = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(25, 25, 25))
            setPadding(dp(10), dp(8), dp(10), dp(8))
            tag = "diagnostic_report_panel"
            isFocusable = false
            isFocusableInTouchMode = false
        }

        val header = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val title = TextView(this).apply {
            text = "Keyboard ERROR Report"
            textSize = 16f
            setTextColor(Color.WHITE)
            layoutParams = android.widget.LinearLayout.LayoutParams(
                0, dp(44), 1f
            )
        }

        val copyButton = Button(this).apply {
            text = "COPY"
            isFocusable = false
            setOnClickListener {
                val clipboard = getSystemService(Context.CLIPBOARD_SERVICE)
                    as android.content.ClipboardManager
                clipboard.setPrimaryClip(
                    android.content.ClipData.newPlainText(
                        "Keyboard diagnostic", report
                    )
                )
                text = "COPIED"
            }
        }

        val closeButton = Button(this).apply {
            text = "CLOSE"
            isFocusable = false
            setOnClickListener {
                container.removeView(panel)
            }
        }

        header.addView(title)
        header.addView(copyButton, android.widget.LinearLayout.LayoutParams(dp(76), dp(44)))
        header.addView(closeButton, android.widget.LinearLayout.LayoutParams(dp(76), dp(44)))
        panel.addView(header)

        val reportText = TextView(this).apply {
            text = report
            textSize = 12f
            setTextColor(Color.WHITE)
            setTextIsSelectable(true)
            setPadding(dp(8), dp(8), dp(8), dp(12))
        }

        val scroll = ScrollView(this).apply {
            isFocusable = false
            isFocusableInTouchMode = false
            addView(reportText)
        }

        panel.addView(
            scroll,
            android.widget.LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
            )
        )

        container.addView(
            panel,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            ).apply {
                topMargin = dp(40)
            }
        )
        panel.bringToFront()
    }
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
    recordDiagnosticStage("INPUT VIEW CREATION STARTED")
    loadSettings()
    autoTranslateEnabled = false
    currentText = ""
    composingStart = -1
    composingEnd = -1
    handlingPaste = false

    val displayWidthDp =
        resources.displayMetrics.widthPixels /
            resources.displayMetrics.density

    val htmlKeyboardHeight =
        ceil(displayWidthDp * 874.0 / 1080.0).toInt() + 30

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
        settings.cacheMode = android.webkit.WebSettings.LOAD_DEFAULT
        settings.loadsImagesAutomatically = true
        settings.javaScriptCanOpenWindowsAutomatically = false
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
                val error =
                    "JS ${message.messageLevel()}: ${message.message()} | LINE=${message.lineNumber()} | SOURCE=${message.sourceId()}"

                addDiagnosticError(error)
                recordDiagnosticStage("JAVASCRIPT CONSOLE ERROR: $error")
                Log.e(diagnosticTag, error)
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
                recordDiagnosticStage("WEBVIEW PAGE START: $url")
            }

            override fun onPageFinished(
                view: WebView?,
                url: String?
            ) {
                recordDiagnosticStage("WEBVIEW PAGE FINISHED: $url")

                view?.evaluateJavascript("""
                    if (typeof window.restoreMainLayoutOnKeyboardOpen === "function") {
                        window.restoreMainLayoutOnKeyboardOpen();
                    }
                """.trimIndent(), null)

                view?.evaluateJavascript("""
                    (function() {
                        window.onerror = function(message, source, line, column) {
                            AndroidImeBridge.reportError(
                                'JS ERROR: ' + message + ' | ' +
                                source + ':' + line + ':' + column
                            );
                        };

                        window.addEventListener('unhandledrejection', function(e) {
                            AndroidImeBridge.reportError(
                                'PROMISE ERROR: ' + String(e.reason)
                            );
                        });

                        document.addEventListener('error', function(e) {
                            if (e.target && e.target.tagName === 'IMG') {
                                AndroidImeBridge.reportError(
                                    'IMAGE ERROR: ' + e.target.src
                                );
                            }
                        }, true);

                        const k = document.getElementById('keyboard');
                        const body = document.body;
                        const root = document.documentElement;
                        const keys = document.querySelectorAll('.key');
                        const imgs = document.querySelectorAll('.key img');

                        function measure(el) {
                            if (!el) return null;

                            const r = el.getBoundingClientRect();
                            const c = getComputedStyle(el);

                            return {
                                width: r.width,
                                height: r.height,
                                top: r.top,
                                left: r.left,
                                right: r.right,
                                bottom: r.bottom,
                                offsetWidth: el.offsetWidth,
                                offsetHeight: el.offsetHeight,
                                display: c.display,
                                visibility: c.visibility,
                                position: c.position,
                                cssWidth: c.width,
                                cssHeight: c.height,
                                aspectRatio: c.aspectRatio,
                                transform: c.transform
                            };
                        }

                        return JSON.stringify({
                            ready: document.readyState,
                            innerWidth: window.innerWidth,
                            innerHeight: window.innerHeight,
                            devicePixelRatio: window.devicePixelRatio,
                            rootWidth: root.clientWidth,
                            rootHeight: root.clientHeight,
                            body: measure(body),
                            keyboard: measure(k),
                            spacer: measure(document.getElementById('keyboardSpacer')),
                            firstKey: measure(document.querySelector('.key')),
                            totalKeys: keys.length,
                            images: imgs.length,
                            loadedImages: Array.from(imgs).filter(
                                i => i.complete && i.naturalWidth > 0
                            ).length
                        });
                    })();
                """.trimIndent()) { result ->
                    val nativeView = view
                    val parentView = nativeView?.parent as? View

                    val nativeInfo = """
                        NATIVE WEBVIEW:
                        widthPx=${nativeView?.width}
                        heightPx=${nativeView?.height}
                        measuredWidthPx=${nativeView?.measuredWidth}
                        measuredHeightPx=${nativeView?.measuredHeight}
                        parentWidthPx=${parentView?.width}
                        parentHeightPx=${parentView?.height}
                        density=${resources.displayMetrics.density}
                    """.trimIndent()

                    diagnosticDom = nativeInfo + "\nHTML LAYOUT:\n" +
                        (result ?: "DOM result unavailable")
                }
            }

            override fun onReceivedError(
                view: WebView?,
                request: WebResourceRequest?,
                error: android.webkit.WebResourceError?
            ) {
                recordDiagnosticStage("WEBVIEW RESOURCE ERROR")
                addDiagnosticError(
                    "WEBVIEW ERROR: ${error?.errorCode} ${error?.description} URL=${request?.url}"
                )
            }

            override fun onRenderProcessGone(
                view: WebView?,
                detail: android.webkit.RenderProcessGoneDetail?
            ): Boolean {
                recordDiagnosticStage("WEBVIEW RENDERER CRASHED")
                addDiagnosticError(
                    "WEBVIEW RENDER PROCESS GONE: crashed=${detail?.didCrash()}"
                )
                return true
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
            dp(finalHeight)
        )
    )

    // Native Android ERROR button, separate from HTML keyboard.
    val errorButton = Button(this).apply {
        text = "ERROR"
        textSize = 10f
        isAllCaps = true
        setTextColor(Color.WHITE)
        setBackgroundColor(Color.rgb(170, 35, 35))
        elevation = dp(8).toFloat()
        setOnClickListener {
            showDiagnosticReport(container)
        }
    }

    container.addView(
        errorButton,
        FrameLayout.LayoutParams(
            dp(68),
            dp(38),
            Gravity.TOP or Gravity.END
        ).apply {
            topMargin = dp(1)
            marginEnd = dp(5)
        }
    )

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


override fun onStartInputView(
    info: android.view.inputmethod.EditorInfo?,
    restarting: Boolean
) {
    super.onStartInputView(info, restarting)
    recordDiagnosticStage(
        "ANDROID onStartInputView | restarting=$restarting | connection=${currentInputConnection != null}"
    )

    webView?.post {
        webView?.evaluateJavascript("""
            if (typeof window.restoreMainLayoutOnKeyboardOpen === "function") {
                window.restoreMainLayoutOnKeyboardOpen();
            }
        """.trimIndent(), null)
    }
}

override fun onFinishInputView(finishingInput: Boolean) {
    recordDiagnosticStage("ANDROID onFinishInputView | finishing=$finishingInput")
    super.onFinishInputView(finishingInput)
}

override fun onWindowShown() {
    super.onWindowShown()
    recordDiagnosticStage("ANDROID KEYBOARD WINDOW SHOWN")
}

override fun onWindowHidden() {
    recordDiagnosticStage("ANDROID KEYBOARD WINDOW HIDDEN")
    super.onWindowHidden()
}

private fun updateComposition() {
        val connection = currentInputConnection ?: return

        val display = when {
            banglaLayout && isAutoTranslationActive -> currentText
            banglaLayout -> currentText
            isAutoTranslationActive ->
                DictionaryManager.transliterate(currentText)
            else -> currentText
        }

        // প্রথমবার লেখার আগে প্রকৃত selection position সংরক্ষণ।
        if (composingStart < 0) {
            val extracted = connection.getExtractedText(
                android.view.inputmethod.ExtractedTextRequest(),
                0
            )

            if (extracted != null &&
                extracted.selectionStart >= 0
            ) {
                composingStart =
                    extracted.startOffset + extracted.selectionStart
            }
        }

        connection.setComposingText(display, 1)

        // Android-এর প্রকৃত cursor position থেকে composition range নির্ণয়।
        val after = connection.getExtractedText(
            android.view.inputmethod.ExtractedTextRequest(),
            0
        )

        if (after != null &&
            after.selectionEnd >= 0 &&
            after.selectionStart == after.selectionEnd
        ) {
            val actualCursor =
                after.startOffset + after.selectionEnd

            composingEnd = actualCursor
            composingStart = actualCursor - display.length
        } else if (composingStart >= 0) {
            composingEnd = composingStart + display.length
        }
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
        composingStart = -1
        composingEnd = -1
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
            val extracted = connection.getExtractedText(
                android.view.inputmethod.ExtractedTextRequest(),
                0
            )

            val cursorStart = if (
                extracted != null && extracted.selectionStart >= 0
            ) {
                extracted.startOffset + extracted.selectionStart
            } else {
                -1
            }

            val cursorEnd = if (
                extracted != null && extracted.selectionEnd >= 0
            ) {
                extracted.startOffset + extracted.selectionEnd
            } else {
                -1
            }

            val cursorAtCompositionEnd =
                composingEnd >= 0 &&
                cursorStart == composingEnd &&
                cursorEnd == composingEnd

            if (cursorAtCompositionEnd) {
                // চলমান composition-এর শেষ Unicode code point মুছবে।
                val lastCodePointStart =
                    currentText.offsetByCodePoints(currentText.length, -1)

                currentText =
                    currentText.substring(0, lastCodePointStart)

                if (currentText.isEmpty()) {
                    connection.setComposingText("", 1)
                    connection.finishComposingText()
                    composingStart = -1
                    composingEnd = -1
                } else {
                    updateComposition()
                }
                return
            }

            // Cursor অন্য জায়গায় গেলে composition শেষ করে প্রকৃত cursor-এ মুছবে।
            connection.finishComposingText()
            currentText = ""
            composingStart = -1
            composingEnd = -1
        }

        val selected = connection.getSelectedText(0)

        if (!selected.isNullOrEmpty()) {
            connection.commitText("", 1)
            return
        }

        // UTF-16 surrogate pair থাকলে দুই ইউনিট একসঙ্গে মুছবে।
        val before = connection.getTextBeforeCursor(2, 0)?.toString()

        val deleteLength =
            if (
                before != null &&
                before.length >= 2 &&
                Character.isSurrogatePair(
                    before[before.length - 2],
                    before[before.length - 1]
                )
            ) {
                2
            } else {
                1
            }

        if (!before.isNullOrEmpty()) {
            connection.deleteSurroundingText(deleteLength, 0)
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
        composingStart = -1
        composingEnd = -1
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
        composingStart = -1
        composingEnd = -1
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
            updateComposition()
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

    if (handlingPaste) return

    val connection = currentInputConnection ?: return

    if (currentText.isNotEmpty()) {
        val cursorAtCompositionEnd =
            composingEnd >= 0 &&
            newSelStart == composingEnd &&
            newSelEnd == composingEnd

        if (composingEnd >= 0 && !cursorAtCompositionEnd) {
            connection.finishComposingText()
            currentText = ""
            composingStart = -1
            composingEnd = -1
            recordDiagnosticStage(
                "CURSOR MOVED: composition finished; actual cursor position preserved"
            )
        }

        return
    }

    if (!isAutoTranslationActive) return

    val insertedLength = newSelStart - oldSelStart

    if (insertedLength <= 1 || insertedLength > 1000) return

    val elapsed =
        SystemClock.uptimeMillis() - lastKeyboardActionAt

    if (elapsed < 400) return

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
        try {
            val currentConnection = currentInputConnection

            if (currentConnection != null) {
                currentConnection.deleteSurroundingText(
                    pastedText.length,
                    0
                )
                currentConnection.commitText(translated, 1)
            }

            lastKeyboardActionAt = SystemClock.uptimeMillis()
        } finally {
            handlingPaste = false
        }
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
        fun getMainLanguage(): String {
            val prefs = getSharedPreferences(
                "keyboard_settings",
                Context.MODE_PRIVATE
            )

            return if (
                prefs.getString("main_language", "bn") == "en"
            ) "en" else "bn"
        }

        @JavascriptInterface
        fun saveMainLanguage(language: String) {
            if (language != "bn" && language != "en") return

            getSharedPreferences(
                "keyboard_settings",
                Context.MODE_PRIVATE
            ).edit()
                .putString("main_language", language)
                .apply()
        }
        @JavascriptInterface
        fun reportError(message: String?) {
            addDiagnosticError(
                message ?: "Unknown JavaScript error"
            )
        }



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
        fun pressEnter() {
            mainHandler.post {
                val connection = currentInputConnection ?: return@post

                val action = currentInputEditorInfo
                    ?.imeOptions
                    ?.and(EditorInfo.IME_MASK_ACTION)
                    ?: EditorInfo.IME_ACTION_UNSPECIFIED

                commitComposition()

                when (action) {
                    EditorInfo.IME_ACTION_GO,
                    EditorInfo.IME_ACTION_SEARCH,
                    EditorInfo.IME_ACTION_SEND,
                    EditorInfo.IME_ACTION_DONE,
                    EditorInfo.IME_ACTION_NEXT,
                    EditorInfo.IME_ACTION_PREVIOUS -> {
                        val handled = connection.performEditorAction(action)

                        if (!handled) {
                            connection.sendKeyEvent(
                                android.view.KeyEvent(
                                    android.view.KeyEvent.ACTION_DOWN,
                                    android.view.KeyEvent.KEYCODE_ENTER
                                )
                            )
                            connection.sendKeyEvent(
                                android.view.KeyEvent(
                                    android.view.KeyEvent.ACTION_UP,
                                    android.view.KeyEvent.KEYCODE_ENTER
                                )
                            )
                        }
                    }

                    else -> {
                        connection.commitText("\n", 1)
                    }
                }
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
        attribute: EditorInfo?,
        restarting: Boolean
    ) {
        super.onStartInput(attribute, restarting)

        currentText = ""
        composingStart = -1
        composingEnd = -1
        handlingPaste = false

        val action = attribute?.imeOptions
            ?.and(EditorInfo.IME_MASK_ACTION)
            ?: EditorInfo.IME_ACTION_UNSPECIFIED

        val actionName = when (action) {
            EditorInfo.IME_ACTION_GO -> "GO"
            EditorInfo.IME_ACTION_SEARCH -> "SEARCH"
            EditorInfo.IME_ACTION_SEND -> "SEND"
            EditorInfo.IME_ACTION_DONE -> "DONE"
            EditorInfo.IME_ACTION_NEXT -> "NEXT"
            EditorInfo.IME_ACTION_PREVIOUS -> "PREVIOUS"
            EditorInfo.IME_ACTION_NONE -> "NONE"
            else -> "UNSPECIFIED"
        }

        Log.i(
            diagnosticTag,
            "INPUT onStartInput | action=$actionName | restarting=$restarting"
        )
    }

    override fun onFinishInput() {
        super.onFinishInput()
        Log.i(diagnosticTag, "INPUT onFinishInput")

        currentText = ""
        composingStart = -1
        composingEnd = -1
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
