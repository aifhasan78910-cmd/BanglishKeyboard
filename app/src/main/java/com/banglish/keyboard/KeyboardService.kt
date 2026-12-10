package com.banglish.keyboard

import android.inputmethodservice.InputMethodService
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.content.Context
import android.view.View
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.PopupWindow

class KeyboardService : InputMethodService() {

    private var currentText = ""
    private var convertMode = true
    private var numberMode = false
    private var shiftMode = false
    private var banglaLayout = true

    private lateinit var root: LinearLayout
    private lateinit var suggestionRow: LinearLayout

    private val backgroundColor = Color.rgb(27, 27, 27)
    private val keyColor = Color.rgb(85, 85, 85)
    private val specialKeyColor = Color.rgb(38, 38, 38)
    private val textColor = Color.WHITE

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    private fun rounded(color: Int): GradientDrawable {
        return GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(5).toFloat()
        }
    }

    private fun loadSettings() {
        val prefs = getSharedPreferences(
            "keyboard_settings",
            Context.MODE_PRIVATE
        )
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
            setBackgroundColor(backgroundColor)
            clipChildren = false
            clipToPadding = false
        }

        suggestionRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }

        root.addView(
            suggestionRow,
            LinearLayout.LayoutParams(-1, dp(42))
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
            addBottomRow(listOf("?ABC","🌐",",","space",".","↵"))
            return
        }

        if (banglaLayout) {
            addKeyboardRow(
                listOf("অ","আ","ই","ঈ","উ","ঊ","ঋ","এ","ঐ","ও","ঔ")
            )

            addKeyboardRow(
                listOf("ক","খ","গ","ঘ","ঙ","চ","ছ","জ","ঝ","ঞ")
            )

            if (shiftMode) {
                addKeyboardRow(
                    listOf("ড়","ঢ়","য়","ৎ","ক্ষ","জ্ঞ","ত্র","শ্র","ং","ঃ","ঁ","⌫")
                )
            } else {
                addKeyboardRow(
                    listOf("⇧","ট","ঠ","ড","ঢ","ণ","ত","থ","দ","ধ","ন","⌫")
                )
            }

            addKeyboardRow(
                listOf("প","ফ","ব","ভ","ম","য","র","ল","শ","ষ","স","হ")
            )

            if (shiftMode) {
                addKeyboardRow(
                    listOf("া","ি","ী","ু","ূ","ৃ","ে","ৈ","ো","ৌ","্","়")
                )
            }

            addBottomRow(listOf("?১২৩","🌐",",","space","।","↵"))
        } else {
            addKeyboardRow(
                listOf("q","w","e","r","t","y","u","i","o","p")
            )
            addKeyboardRow(
                listOf("a","s","d","f","g","h","j","k","l")
            )
            addKeyboardRow(
                listOf("⇧","z","x","c","v","b","n","m","⌫")
            )
            addBottomRow(listOf("?১২৩","🌐",",","space",".","↵"))
        }
    }

    private fun addBottomRow(keys: List<String>) {
        addKeyboardRow(keys)
    }

    private fun keyAlternatives(key: String): List<String> {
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
            "," -> listOf("।",";",":")
            "." -> listOf("।","…")
            "?" -> listOf("!","؟")
            " " -> listOf("।",",")
            else -> emptyList()
        }
    }

    private fun showAlternatives(anchor: View, key: String): Boolean {
        val alternatives = keyAlternatives(key)
        if (alternatives.isEmpty()) return false

        val popupContent = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(4), dp(4), dp(4), dp(4))
            background = rounded(Color.rgb(45, 45, 45))
        }

        val popup = PopupWindow(
            popupContent,
            -2,
            dp(48),
            true
        )

        alternatives.forEach { alternative ->
            val item = TextView(this).apply {
                text = alternative
                textSize = 20f
                gravity = Gravity.CENTER
                setTextColor(textColor)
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
        popup.showAsDropDown(
            anchor,
            0,
            -anchor.height - dp(48)
        )
        return true
    }

    private fun addKeyboardRow(keys: List<String>) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }

        keys.forEach { key ->
            val isSpecial = key in listOf(
                "⇧","⌫","↵","?১২৩","?ABC","🌐"
            )

            val button = Button(this).apply {
                text = when (key) {
                    "space" -> " "
                    else -> if (
                        shiftMode &&
                        !banglaLayout &&
                        key.length == 1 &&
                        key[0].isLetter()
                    ) key.uppercase() else key
                }

                textSize = when {
                    key == "space" -> 13f
                    key.length > 1 -> 14f
                    banglaLayout -> 20f
                    else -> 19f
                }

                typeface = Typeface.DEFAULT
                isAllCaps = false
                minHeight = 0
                minWidth = 0
                minimumHeight = 0
                minimumWidth = 0
                setPadding(0, 0, 0, 0)
                setTextColor(textColor)
                background = rounded(
                    if (isSpecial) specialKeyColor else keyColor
                )

                setOnClickListener {
                    handleKey(key)
                }

                setOnLongClickListener {
                    showAlternatives(this, key)
                }
            }

            val weight = when (key) {
                "space" -> 3.8f
                "⇧","⌫","↵","?১২৩","?ABC","🌐" -> 1.35f
                else -> 1f
            }

            val params = LinearLayout.LayoutParams(
                0,
                dp(if (key == "space") 48 else 48),
                weight
            )
            params.setMargins(dp(2), dp(2), dp(2), dp(2))
            row.addView(button, params)
        }

        root.addView(
            row,
            LinearLayout.LayoutParams(-1, dp(52))
        )
    }

    private fun toggleConvert() {
        commitComposition()
        convertMode = !convertMode

        getSharedPreferences(
            "keyboard_settings",
            Context.MODE_PRIVATE
        ).edit().putBoolean("convert_mode", convertMode).apply()

        updateSuggestions()
        buildKeyboard()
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
                convertOutput(currentText) +
                    if (addSpace) " " else "",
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

            "⇧" -> {
                shiftMode = !shiftMode
                buildKeyboard()
            }

            "?১২৩" -> {
                numberMode = true
                buildKeyboard()
            }

            "?ABC" -> {
                numberMode = false
                buildKeyboard()
            }

            "🌐" -> {
                commitComposition()
                banglaLayout = !banglaLayout
                numberMode = false
                shiftMode = false
                buildKeyboard()
                updateSuggestions()
            }

            else -> {
                currentText += if (
                    shiftMode &&
                    !banglaLayout &&
                    key.length == 1
                ) key.uppercase() else key

                updateComposition()

                if (shiftMode && !banglaLayout) {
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
            !banglaLayout &&
            !numberMode
        ) {
            DictionaryManager.getBanglaSuggestions(currentText)
        } else {
            emptyList()
        }

        if (candidates.isEmpty()) {
            val label = TextView(this).apply {
                text = when {
                    numberMode -> "Number / Symbols"
                    banglaLayout -> "বাংলা"
                    convertMode -> "Banglish → বাংলা"
                    else -> "English"
                }
                textSize = 15f
                gravity = Gravity.CENTER
                setTextColor(Color.LTGRAY)
            }

            suggestionRow.addView(
                label,
                LinearLayout.LayoutParams(0, -1, 1f)
            )
        } else {
            candidates.take(3).forEach { word ->
                val candidate = TextView(this).apply {
                    text = word
                    textSize = 19f
                    gravity = Gravity.CENTER
                    setTextColor(textColor)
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

        val convertButton = TextView(this).apply {
            text = if (convertMode) "⇄ ON" else "⇄ OFF"
            textSize = 13f
            gravity = Gravity.CENTER
            setTextColor(if (convertMode) Color.rgb(120, 190, 255) else Color.LTGRAY)
            setPadding(dp(8), 0, dp(8), 0)
            setOnClickListener {
                toggleConvert()
            }
        }

        suggestionRow.addView(
            convertButton,
            LinearLayout.LayoutParams(dp(62), -1)
        )
    }

    override fun onFinishInput() {
        super.onFinishInput()
        currentText = ""
        if (::suggestionRow.isInitialized) {
            updateSuggestions()
        }
    }
}
