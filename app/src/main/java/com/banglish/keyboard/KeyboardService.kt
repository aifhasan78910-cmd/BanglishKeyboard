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
import android.widget.Toast

class KeyboardService : InputMethodService() {

    private var currentText = ""
    private var englishMode = false
    private var sizeScale = 1f

    private lateinit var root: LinearLayout
    private lateinit var suggestionRow: LinearLayout

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }

    private fun loadKeyboardSize() {
        val prefs = getSharedPreferences(
            "keyboard_settings",
            Context.MODE_PRIVATE
        )

        val height = prefs.getInt("keyboard_height", 270)
            .coerceIn(200, 420)

        sizeScale = height / 270f
    }

    override fun onCreate() {
        super.onCreate()
        DictionaryManager.load(this)
    }

    override fun onCreateInputView(): View {
        loadKeyboardSize()

        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(
                dp((3 * sizeScale).toInt()),
                dp((4 * sizeScale).toInt()),
                dp((3 * sizeScale).toInt()),
                dp((4 * sizeScale).toInt())
            )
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
                dp((42 * sizeScale).toInt())
            )
        )

        addKeyboardRow(listOf("q","w","e","r","t","y","u","i","o","p"))
        addKeyboardRow(listOf("a","s","d","f","g","h","j","k","l"))
        addKeyboardRow(listOf("⇧","z","x","c","v","b","n","m","⌫"))
        addKeyboardRow(listOf("123","🌐","English","বাংলা","space","↵"))

        updateSuggestions()
        return root
    }

    private fun addKeyboardRow(keys: List<String>) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }

        val keyHeight = (50 * sizeScale).toInt()
        val rowHeight = (54 * sizeScale).toInt()

        for (key in keys) {
            val button = Button(this).apply {
                text = key

                textSize = when {
                    key == "space" -> 13f * sizeScale
                    key.length > 1 -> 12f * sizeScale
                    else -> 19f * sizeScale
                }

                isAllCaps = false
                minHeight = 0
                minWidth = 0
                minimumHeight = 0
                minimumWidth = 0

                setPadding(0, 0, 0, 0)
                setTextColor(Color.BLACK)
                setOnClickListener {
                    handleKey(key)
                }
            }

            val weight = when (key) {
                "space" -> 3.5f
                "English", "বাংলা" -> 1.5f
                "123", "🌐", "↵", "⇧", "⌫" -> 1.1f
                else -> 1f
            }

            val params = LinearLayout.LayoutParams(
                0,
                dp(keyHeight),
                weight
            )

            params.setMargins(
                dp((2 * sizeScale).toInt()),
                dp((2 * sizeScale).toInt()),
                dp((2 * sizeScale).toInt()),
                dp((2 * sizeScale).toInt())
            )

            row.addView(button, params)
        }

        root.addView(
            row,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(rowHeight)
            )
        )
    }

    private fun handleKey(key: String) {
        val connection = currentInputConnection ?: return

        when (key) {
            "⌫" -> {
                if (currentText.isNotEmpty()) {
                    currentText = currentText.dropLast(1)
                    connection.setComposingText(currentText, 1)
                } else {
                    connection.deleteSurroundingText(1, 0)
                }

                updateSuggestions()
            }

            "space" -> {
                if (englishMode) {
                    connection.commitText(" ", 1)
                } else {
                    val suggestions =
                        DictionaryManager.getBanglaSuggestions(currentText)

                    if (suggestions.isNotEmpty()) {
                        connection.commitText(suggestions.first() + " ", 1)
                    } else {
                        connection.commitText(currentText + " ", 1)
                    }
                }

                currentText = ""
                updateSuggestions()
            }

            "↵" -> {
                if (currentText.isNotEmpty()) {
                    connection.commitText(currentText, 1)
                    currentText = ""
                }

                connection.commitText("\n", 1)
                updateSuggestions()
            }

            "English" -> {
                englishMode = true
                currentText = ""
                updateSuggestions()
                showToast("English mode")
            }

            "বাংলা" -> {
                englishMode = false
                currentText = ""
                updateSuggestions()
                showToast("Banglish to Bangla mode")
            }

            "🌐" -> {
                requestShowSelf(0)
            }

            "123" -> {
                showToast("Number layout coming soon")
            }

            "⇧" -> {
                showToast("Shift coming soon")
            }

            else -> {
                currentText += key

                if (englishMode) {
                    connection.commitText(key, 1)
                    currentText = ""
                } else {
                    connection.setComposingText(currentText, 1)
                }

                updateSuggestions()
            }
        }
    }

    private fun updateSuggestions() {
        if (!::suggestionRow.isInitialized) return

        suggestionRow.removeAllViews()

        val candidates = if (englishMode || currentText.isBlank()) {
            emptyList()
        } else {
            DictionaryManager.getBanglaSuggestions(currentText)
        }

        if (candidates.isEmpty()) {
            val label = TextView(this).apply {
                text = if (englishMode) {
                    "English mode"
                } else {
                    "Banglish লিখুন"
                }

                textSize = 15f * sizeScale
                gravity = Gravity.CENTER
                setTextColor(Color.DKGRAY)
                setPadding(dp(8), 0, dp(8), 0)
            }

            suggestionRow.addView(
                label,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.MATCH_PARENT
                )
            )
        } else {
            for (word in candidates.take(4)) {
                val candidate = TextView(this).apply {
                    text = word
                    textSize = 20f * sizeScale
                    typeface = Typeface.DEFAULT
                    gravity = Gravity.CENTER
                    setTextColor(Color.BLACK)
                    setPadding(dp(8), 0, dp(8), 0)

                    setOnClickListener {
                        currentInputConnection?.commitText(word, 1)
                        currentText = ""
                        updateSuggestions()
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

    private fun showToast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    override fun onFinishInput() {
        super.onFinishInput()
        currentText = ""
    }
}
