package com.banglish.keyboard

import android.inputmethodservice.InputMethodService
import android.graphics.Color
import android.graphics.Typeface
import android.view.View
import android.view.Gravity
import android.content.Context
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class KeyboardService : InputMethodService() {

    private var currentText = ""
    private var convertMode = true
    private var numberMode = false
    private var shiftMode = false
    private var sizeScale = 1f

    private lateinit var root: LinearLayout
    private lateinit var suggestionRow: LinearLayout

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    private fun loadSettings() {
        val prefs = getSharedPreferences(
            "keyboard_settings",
            Context.MODE_PRIVATE
        )

        val height = prefs.getInt(
            "keyboard_height",
            270
        ).coerceIn(200, 420)

        sizeScale = height / 270f
        convertMode = prefs.getBoolean("convert_mode", true)
    }

    override fun onCreate() {
        super.onCreate()
        DictionaryManager.load(this)
    }

    override fun onCreateInputView(): View {
        loadSettings()

        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(3), dp(3), dp(3), dp(3))
            setBackgroundColor(Color.rgb(225, 230, 238))
        }

        suggestionRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }

        root.addView(
            suggestionRow,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp((40 * sizeScale).toInt())
            )
        )

        buildKeyboard()
        updateSuggestions()

        return root
    }

    private fun buildKeyboard() {
        if (root.childCount > 1) {
            root.removeViews(1, root.childCount - 1)
        }

        if (numberMode) {
            addKeyboardRow(
                listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0")
            )
            addKeyboardRow(
                listOf("@", "#", "$", "%", "&", "-", "+", "(", ")", "/")
            )
            addKeyboardRow(
                listOf("=", "*", "\"", "'", ":", ";", "!", "?", "⌫")
            )
            addKeyboardRow(
                listOf("ABC", "🌐", "Convert", "space", "↵")
            )
        } else {
            addKeyboardRow(
                listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p")
            )
            addKeyboardRow(
                listOf("a", "s", "d", "f", "g", "h", "j", "k", "l")
            )
            addKeyboardRow(
                listOf("⇧", "z", "x", "c", "v", "b", "n", "m", "⌫")
            )
            addKeyboardRow(
                listOf("123", "🌐", "Convert", "space", "↵")
            )
        }
    }

    private fun addKeyboardRow(keys: List<String>) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }

        for (key in keys) {
            val button = Button(this).apply {
                text = when (key) {
                    "Convert" ->
                        if (convertMode) "বাংলা ON" else "বাংলা OFF"

                    else ->
                        if (
                            shiftMode &&
                            key.length == 1 &&
                            key[0].isLetter()
                        ) {
                            key.uppercase()
                        } else {
                            key
                        }
                }

                textSize = when {
                    key == "space" -> 12f * sizeScale
                    key == "Convert" -> 10f * sizeScale
                    key.length > 1 -> 11f * sizeScale
                    else -> 18f * sizeScale
                }

                isAllCaps = false
                minHeight = 0
                minWidth = 0
                minimumHeight = 0
                minimumWidth = 0

                setPadding(0, 0, 0, 0)
                setTextColor(Color.BLACK)

                setBackgroundColor(
                    if (key == "Convert" && convertMode) {
                        Color.rgb(174, 205, 245)
                    } else {
                        Color.WHITE
                    }
                )

                setOnClickListener {
                    handleKey(key)
                }
            }

            val weight = when (key) {
                "space" -> 2.4f
                "Convert" -> 1.5f
                "123", "ABC", "🌐", "↵", "⇧", "⌫" -> 1.1f
                else -> 1f
            }

            val params = LinearLayout.LayoutParams(
                0,
                dp((49 * sizeScale).toInt()),
                weight
            )

            params.setMargins(
                dp(2),
                dp(2),
                dp(2),
                dp(2)
            )

            row.addView(button, params)
        }

        root.addView(
            row,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp((53 * sizeScale).toInt())
            )
        )
    }

    private fun commitComposition(addSpace: Boolean = false) {
        val connection = currentInputConnection ?: return

        if (currentText.isNotEmpty()) {
            val result = if (convertMode) {
                DictionaryManager.transliterate(currentText)
            } else {
                currentText
            }

            connection.commitText(
                result + if (addSpace) " " else "",
                1
            )
        } else if (addSpace) {
            connection.commitText(" ", 1)
        }

        currentText = ""
        updateSuggestions()
    }

    private fun selectSuggestion(word: String) {
        val connection = currentInputConnection ?: return

        // বর্তমান composing শব্দটি নির্বাচিত শব্দ দিয়ে প্রতিস্থাপন
        connection.setComposingText(word, 1)
        connection.finishComposingText()

        currentText = ""
        updateSuggestions()
    }

    private fun handleKey(key: String) {
        val connection = currentInputConnection ?: return

        when (key) {
            "⌫" -> {
                if (currentText.isNotEmpty()) {
                    currentText = currentText.dropLast(1)

                    if (currentText.isEmpty()) {
                        connection.setComposingText("", 1)
                        connection.finishComposingText()
                    } else {
                        updateComposition()
                    }
                } else {
                    connection.deleteSurroundingText(1, 0)
                }

                updateSuggestions()
            }

            "space" -> {
                commitComposition(true)
            }

            "↵" -> {
                commitComposition()
                connection.commitText("\n", 1)
                updateSuggestions()
            }

            "Convert" -> {
                commitComposition()

                convertMode = !convertMode

                getSharedPreferences(
                    "keyboard_settings",
                    Context.MODE_PRIVATE
                ).edit()
                    .putBoolean("convert_mode", convertMode)
                    .apply()

                buildKeyboard()
                updateSuggestions()
            }

            "123" -> {
                numberMode = true
                buildKeyboard()
                updateSuggestions()
            }

            "ABC" -> {
                numberMode = false
                buildKeyboard()
                updateSuggestions()
            }

            "⇧" -> {
                shiftMode = !shiftMode
                buildKeyboard()
            }

            "🌐" -> {
                requestShowSelf(0)
            }

            else -> {
                val value = if (
                    shiftMode &&
                    key.length == 1
                ) {
                    key.uppercase()
                } else {
                    key
                }

                if (convertMode && !numberMode) {
                    currentText += value.lowercase()
                    updateComposition()
                } else {
                    connection.commitText(value, 1)
                }

                if (shiftMode) {
                    shiftMode = false
                    buildKeyboard()
                }

                updateSuggestions()
            }
        }
    }

    private fun updateComposition() {
        val connection = currentInputConnection ?: return

        val text = if (convertMode) {
            DictionaryManager.transliterate(currentText)
        } else {
            currentText
        }

        connection.setComposingText(text, 1)
    }

    private fun updateSuggestions() {
        if (!::suggestionRow.isInitialized) return

        suggestionRow.removeAllViews()

        val candidates = if (
            convertMode &&
            currentText.isNotBlank()
        ) {
            DictionaryManager.getBanglaSuggestions(currentText)
        } else {
            emptyList()
        }

        if (candidates.isEmpty()) {
            val label = TextView(this).apply {
                text = when {
                    numberMode -> "Number / Symbol"
                    convertMode -> "Banglish লিখুন"
                    else -> "English typing"
                }

                textSize = 14f * sizeScale
                gravity = Gravity.CENTER
                setTextColor(Color.DKGRAY)
            }

            suggestionRow.addView(
                label,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.MATCH_PARENT
                )
            )
        } else {
            candidates.take(4).forEach { word ->
                val candidate = TextView(this).apply {
                    text = word
                    textSize = 19f * sizeScale
                    typeface = Typeface.DEFAULT
                    gravity = Gravity.CENTER
                    setTextColor(Color.BLACK)

                    setOnClickListener {
                        selectSuggestion(word)
                    }
                }

                suggestionRow.addView(
                    candidate,
                    LinearLayout.LayoutParams(
                        0,
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        1f
                    )
                )
            }
        }
    }

    override fun onFinishInput() {
        super.onFinishInput()

        currentText = ""
        if (::suggestionRow.isInitialized) {
            updateSuggestions()
        }
    }
}
