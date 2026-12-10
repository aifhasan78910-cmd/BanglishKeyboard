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
import android.widget.PopupWindow

class KeyboardService : InputMethodService() {

    private var currentText = ""
    private var convertMode = true
    private var numberMode = false
    private var shiftMode = false
    private var banglaLayout = false
    private var sizeScale = 1f

    private lateinit var root: LinearLayout
    private lateinit var suggestionRow: LinearLayout

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    private fun loadSettings() {
        val prefs = getSharedPreferences("keyboard_settings", Context.MODE_PRIVATE)
        val height = prefs.getInt("keyboard_height", 270).coerceIn(200, 420)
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
            clipChildren = false
            clipToPadding = false
        }

        suggestionRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }

        root.addView(
            suggestionRow,
            LinearLayout.LayoutParams(-1, dp(34))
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
            addKeyboardRow(listOf("1","2","3","4","5","6","7","8","9","0"))
            addKeyboardRow(listOf("@","#","$","%","&","-","+","(",")","/"))
            addKeyboardRow(listOf("=","*","\"","'",":",";","!","?","⌫"))
            addKeyboardRow(listOf("ABC","বাংলা","Convert","space","↵"))
            return
        }

        if (banglaLayout) {
            // স্বরবর্ণ
            addKeyboardRow(
                listOf("অ","আ","ই","ঈ","উ","ঊ","ঋ","এ","ঐ","ও","ঔ")
            )

            // ক থেকে ঞ
            addKeyboardRow(
                listOf("ক","খ","গ","ঘ","ঙ","চ","ছ","জ","ঝ","ঞ")
            )

            // ট থেকে ন
            addKeyboardRow(
                listOf("ট","ঠ","ড","ঢ","ণ","ত","থ","দ","ধ","ন")
            )

            // প থেকে ষ
            addKeyboardRow(
                listOf("প","ফ","ব","ভ","ম","য","র","ল","শ","ষ")
            )

            // বাকি ব্যঞ্জনবর্ণ ও যুক্তবর্ণ
            addKeyboardRow(
                listOf("স","হ","ড়","ঢ়","য়","ৎ","ক্ষ","জ্ঞ","ত্র","শ্র")
            )

            // কারচিহ্ন
            addKeyboardRow(
                listOf("া","ি","ী","ু","ূ","ৃ","ে","ৈ","ো","ৌ")
            )

            // অন্যান্য চিহ্ন ও যতিচিহ্ন
            addKeyboardRow(
                listOf("ং","ঃ","ঁ","্","়",",","।","?","!","⌫")
            )

            addKeyboardRow(
                listOf("English","🌐","Convert","space","↵")
            )
        } else {
            addKeyboardRow(listOf("q","w","e","r","t","y","u","i","o","p"))
            addKeyboardRow(listOf("a","s","d","f","g","h","j","k","l"))
            addKeyboardRow(listOf("⇧","z","x","c","v","b","n","m","⌫"))
            addKeyboardRow(listOf("123","বাংলা","Convert","space","↵"))
        }
    }

    private fun getAlternatives(key: String): List<String> {
        return when (key) {
            "অ" -> listOf("আ","ই","ঈ","উ","ঊ","ঋ","এ","ঐ","ও","ঔ")
            "ক" -> listOf("খ","গ","ঘ","ঙ","ক্ষ")
            "চ" -> listOf("ছ","জ","ঝ","ঞ")
            "ট" -> listOf("ঠ","ড","ঢ","ণ")
            "ত" -> listOf("থ","দ","ধ","ন","ত্র")
            "প" -> listOf("ফ","ব","ভ","ম")
            "য" -> listOf("য়","জ্ঞ")
            "র" -> listOf("ড়","ঢ়","্র")
            "শ" -> listOf("ষ","স","শ্র")
            "া" -> listOf("ি","ী","ু","ূ","ৃ","ে","ৈ","ো","ৌ")
            "ি" -> listOf("ী","ে","ৈ")
            "ু" -> listOf("ূ","ৃ")
            "ে" -> listOf("ৈ","ো","ৌ")
            "ং" -> listOf("ঃ","ঁ")
            "্" -> listOf("্য","্র","্ব","্ম","্ল")
            "়" -> listOf("ড়","ঢ়","য়")
            "," -> listOf("।",";"," :")
            "." -> listOf("।","…")
            "?" -> listOf("!","؟")
            " " -> listOf("।",",")
            else -> emptyList()
        }
    }

    private fun showAlternatives(anchor: View, key: String): Boolean {
        val alternatives = getAlternatives(key)
        if (alternatives.isEmpty()) return false

        val popupContent = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(4), dp(4), dp(4), dp(4))
            setBackgroundColor(Color.WHITE)
        }

        val popup = PopupWindow(
            popupContent,
            -2,
            dp(46),
            true
        )

        alternatives.forEach { alternative ->
            val item = TextView(this).apply {
                text = alternative
                textSize = 19f
                gravity = Gravity.CENTER
                setTextColor(Color.BLACK)
                setPadding(dp(9), 0, dp(9), 0)
                setOnClickListener {
                    popup.dismiss()
                    handleKey(alternative)
                }
            }
            popupContent.addView(
                item,
                LinearLayout.LayoutParams(-2, -1)
            )
        }

        popup.elevation = dp(8).toFloat()
        popup.showAsDropDown(anchor, 0, -anchor.height - dp(48))
        return true
    }

    private fun addKeyboardRow(keys: List<String>) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }

        keys.forEach { key ->
            val label = when (key) {
                "Convert" -> if (convertMode) "বাংলা ON" else "বাংলা OFF"
                else -> key
            }

            val button = Button(this).apply {
                text = if (shiftMode && key.length == 1 && key[0].isLetter()) {
                    key.uppercase()
                } else label

                textSize = when {
                    key == "space" -> 11f
                    key == "Convert" -> 10f
                    key.length > 1 -> 11f
                    else -> if (banglaLayout) 16f else 17f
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

                setOnLongClickListener {
                    showAlternatives(this, key)
                }
            }

            val weight = when (key) {
                "space" -> 2.2f
                "Convert", "English", "বাংলা" -> 1.5f
                "⌫", "↵", "⇧", "123", "ABC", "🌐" -> 1.1f
                else -> 1f
            }

            val keyHeight = if (banglaLayout) 34 else 42

            val params = LinearLayout.LayoutParams(
                0,
                dp((keyHeight * sizeScale).toInt().coerceAtLeast(30)),
                weight
            )

            params.setMargins(dp(2), dp(2), dp(2), dp(2))
            row.addView(button, params)
        }

        root.addView(
            row,
            LinearLayout.LayoutParams(
                -1,
                dp(if (banglaLayout) 38 else 46)
            )
        )
    }

    private fun convertOutput(text: String): String {
        if (!convertMode) return text

        return if (banglaLayout) {
            DictionaryManager.toBanglish(text)
        } else {
            DictionaryManager.transliterate(text)
        }
    }

    private fun commitComposition(addSpace: Boolean = false) {
        val connection = currentInputConnection ?: return

        if (currentText.isNotEmpty()) {
            connection.commitText(
                convertOutput(currentText) + if (addSpace) " " else "",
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

        val selected = if (banglaLayout && convertMode) {
            DictionaryManager.toBanglish(word)
        } else {
            word
        }

        connection.setComposingText(selected, 1)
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

            "space" -> commitComposition(true)

            "↵" -> {
                commitComposition()
                connection.commitText("\n", 1)
            }

            "Convert" -> {
                commitComposition()
                convertMode = !convertMode

                getSharedPreferences(
                    "keyboard_settings",
                    Context.MODE_PRIVATE
                ).edit().putBoolean("convert_mode", convertMode).apply()

                buildKeyboard()
                updateSuggestions()
            }

            "বাংলা" -> {
                commitComposition()
                banglaLayout = true
                numberMode = false
                buildKeyboard()
                updateSuggestions()
            }

            "English", "ABC" -> {
                commitComposition()
                banglaLayout = false
                numberMode = false
                buildKeyboard()
                updateSuggestions()
            }

            "123" -> {
                numberMode = true
                buildKeyboard()
            }

            "⇧" -> {
                shiftMode = !shiftMode
                buildKeyboard()
            }

            "🌐" -> requestShowSelf(0)

            else -> {
                val value = if (shiftMode && key.length == 1) {
                    key.uppercase()
                } else {
                    key
                }

                currentText += value
                updateComposition()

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

        val display = if (banglaLayout) {
            currentText
        } else if (convertMode) {
            DictionaryManager.transliterate(currentText)
        } else {
            currentText
        }

        connection.setComposingText(display, 1)
    }

    private fun updateSuggestions() {
        if (!::suggestionRow.isInitialized) return

        suggestionRow.removeAllViews()

        val candidates = if (
            currentText.isNotBlank() &&
            convertMode &&
            !banglaLayout
        ) {
            DictionaryManager.getBanglaSuggestions(currentText)
        } else {
            emptyList()
        }

        if (candidates.isEmpty()) {
            val label = TextView(this).apply {
                text = when {
                    banglaLayout -> "বাংলা বর্ণমালা"
                    numberMode -> "Number / Symbol"
                    convertMode -> "Banglish লিখুন"
                    else -> "English typing"
                }
                textSize = 14f
                gravity = Gravity.CENTER
                setTextColor(Color.DKGRAY)
            }

            suggestionRow.addView(
                label,
                LinearLayout.LayoutParams(-1, -1)
            )
        } else {
            candidates.take(4).forEach { word ->
                val candidate = TextView(this).apply {
                    text = word
                    textSize = 19f
                    typeface = Typeface.DEFAULT
                    gravity = Gravity.CENTER
                    setTextColor(Color.BLACK)
                    setOnClickListener {
                        selectSuggestion(word)
                    }
                }

                suggestionRow.addView(
                    candidate,
                    LinearLayout.LayoutParams(0, -1, 1f)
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
