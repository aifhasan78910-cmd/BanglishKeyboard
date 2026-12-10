package com.banglish.keyboard

import android.inputmethodservice.InputMethodService
import android.graphics.Color
import android.graphics.Typeface
import android.view.View
import android.view.Gravity
import android.view.inputmethod.InputConnection
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class KeyboardService : InputMethodService() {

    private var currentText = ""
    private var englishMode = false
    private lateinit var root: LinearLayout
    private lateinit var suggestionRow: LinearLayout

    override fun onCreate() {
        super.onCreate()
        DictionaryManager.load(this)
    }

    override fun onCreateInputView(): View {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(3, 5, 3, 5)
            setBackgroundColor(Color.rgb(225, 230, 238))
        }

        suggestionRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }

        root.addView(suggestionRow)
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

        for (key in keys) {
            val button = Button(this).apply {
                text = key
                textSize = if (key.length > 1) 12f else 18f
                isAllCaps = false
                setPadding(0, 0, 0, 0)
                setTextColor(Color.BLACK)
                setOnClickListener { handleKey(key) }
            }

            val weight = if (key == "space") 4f else 1f
            val params = LinearLayout.LayoutParams(
                0,
                if (key == "space") 48 else 48,
                weight
            )
            params.setMargins(2, 2, 2, 2)
            row.addView(button, params)
        }

        root.addView(row)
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
                    val suggestions = DictionaryManager.getBanglaSuggestions(currentText)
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
                text = if (englishMode) "English mode" else "Banglish লিখুন"
                textSize = 14f
                gravity = Gravity.CENTER
                setTextColor(Color.DKGRAY)
                setPadding(8, 8, 8, 8)
            }
            suggestionRow.addView(label)
        } else {
            for (word in candidates.take(4)) {
                val candidate = TextView(this).apply {
                    text = word
                    textSize = 19f
                    typeface = Typeface.DEFAULT
                    gravity = Gravity.CENTER
                    setTextColor(Color.BLACK)
                    setPadding(12, 8, 12, 8)
                    setOnClickListener {
                        currentInputConnection?.commitText(word, 1)
                        currentText = ""
                        updateSuggestions()
                    }
                }
                suggestionRow.addView(
                    candidate,
                    LinearLayout.LayoutParams(0, 48, 1f)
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
