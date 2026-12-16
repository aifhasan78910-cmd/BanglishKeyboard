from pathlib import Path

p = Path("app/src/main/java/com/banglish/keyboard/KeyboardService.kt")
s = p.read_text()

if "import android.util.Log" not in s:
    s = s.replace(
        "import android.os.SystemClock",
        "import android.os.SystemClock\nimport android.util.Log"
    )

if 'private val diagnosticTag = "BanglishIME"' not in s:
    s = s.replace(
        "class KeyboardService : InputMethodService() {",
        'class KeyboardService : InputMethodService() {\n\n    private val diagnosticTag = "BanglishIME"'
    )

s = s.replace(
    "super.onCreate()\n",
    'super.onCreate()\n        Log.i(diagnosticTag, "SERVICE onCreate")\n',
    1
)

s = s.replace(
    "override fun onCreateInputView(): View {",
    'override fun onCreateInputView(): View {\n        Log.i(diagnosticTag, "VIEW onCreateInputView START")'
)

s = s.replace(
    "super.onStartInput(attribute, restarting)\n",
    'super.onStartInput(attribute, restarting)\n        Log.i(diagnosticTag, "INPUT onStartInput")\n'
)

s = s.replace(
    "super.onFinishInput()\n",
    'super.onFinishInput()\n        Log.i(diagnosticTag, "INPUT onFinishInput")\n'
)

s = s.replace(
    "override fun onDestroy() {",
    'override fun onDestroy() {\n        Log.i(diagnosticTag, "SERVICE onDestroy")'
)

s = s.replace(
    'loadUrl(\n                "file:///android_asset/keyboard/index.html"\n            )',
    '''loadUrl(
                "file:///android_asset/keyboard/index.html"
            )

            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView?, url: String?) {
                    Log.i(diagnosticTag, "WEBVIEW page finished: $url")
                }
            }'''
)

# WebViewClient must be set before loadUrl.
s = s.replace(
    '''            loadUrl(
                "file:///android_asset/keyboard/index.html"
            )

            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView?, url: String?) {
                    Log.i(diagnosticTag, "WEBVIEW page finished: $url")
                }
            }''',
    '''            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView?, url: String?) {
                    Log.i(diagnosticTag, "WEBVIEW page finished: $url")
                }
            }

            loadUrl(
                "file:///android_asset/keyboard/index.html"
            )'''
)

p.write_text(s)
print("Diagnostic logging added.")
