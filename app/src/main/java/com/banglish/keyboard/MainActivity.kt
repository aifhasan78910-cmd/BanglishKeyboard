package com.banglish.keyboard

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView

class MainActivity : Activity() {

    private val prefsName = "keyboard_settings"
    private val sizeKey = "keyboard_height"
    private val defaultSize = 270
    private val minSize = 200
    private val maxSize = 420

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        DictionaryManager.load(this)

        val prefs = getSharedPreferences(prefsName, Context.MODE_PRIVATE)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(24), dp(24), dp(24), dp(24))
            setBackgroundColor(Color.WHITE)
        }

        val title = TextView(this).apply {
            text = "Banglish Keyboard"
            textSize = 27f
            gravity = Gravity.CENTER
            setTextColor(Color.BLACK)
        }

        val description = TextView(this).apply {
            text = "বাংলা ও English টাইপ করুন\n\n" +
                "Convert ON: ami → আমি\n" +
                "Convert OFF: Normal English typing\n\n" +
                "Dictionary words: ${DictionaryManager.getWordCount()}"
            textSize = 16f
            gravity = Gravity.CENTER
            setTextColor(Color.DKGRAY)
            setPadding(0, dp(18), 0, dp(22))
        }

        val sizeTitle = TextView(this).apply {
            text = "Keyboard Size"
            textSize = 21f
            gravity = Gravity.CENTER
            setTextColor(Color.BLACK)
        }

        val sizeValue = TextView(this).apply {
            textSize = 18f
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(30, 100, 190))
            setPadding(0, dp(8), 0, dp(8))
        }

        val seekBar = SeekBar(this).apply {
            max = maxSize - minSize
            progress = (
                prefs.getInt(sizeKey, defaultSize) - minSize
            ).coerceIn(0, max)
        }

        fun updateSizeText(value: Int) {
            sizeValue.text = "কিবোর্ডের উচ্চতা: $value dp"
        }

        updateSizeText(minSize + seekBar.progress)

        seekBar.setOnSeekBarChangeListener(
            object : SeekBar.OnSeekBarChangeListener {

                override fun onProgressChanged(
                    seekBar: SeekBar?,
                    progress: Int,
                    fromUser: Boolean
                ) {
                    val value = minSize + progress
                    updateSizeText(value)

                    if (fromUser) {
                        prefs.edit().putInt(sizeKey, value).apply()
                    }
                }

                override fun onStartTrackingTouch(seekBar: SeekBar?) {}

                override fun onStopTrackingTouch(seekBar: SeekBar?) {}
            }
        )

        val sizeInfo = TextView(this).apply {
            text = "ছোট: $minSize dp                 বড়: $maxSize dp"
            textSize = 13f
            gravity = Gravity.CENTER
            setTextColor(Color.DKGRAY)
        }

        val resetButton = Button(this).apply {
            text = "Default Size"
            setOnClickListener {
                seekBar.progress = defaultSize - minSize
                prefs.edit().putInt(sizeKey, defaultSize).apply()
                updateSizeText(defaultSize)
            }
        }

        val enableButton = Button(this).apply {
            text = "১. Enable Keyboard"
            setOnClickListener {
                startActivity(
                    Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)
                )
            }
        }

        val selectButton = Button(this).apply {
            text = "২. Select Keyboard"
            setOnClickListener {
                val manager = getSystemService(
                    Context.INPUT_METHOD_SERVICE
                ) as InputMethodManager

                manager.showInputMethodPicker()
            }
        }

        layout.addView(title)
        layout.addView(description)
        layout.addView(sizeTitle)
        layout.addView(sizeValue)
        layout.addView(seekBar)
        layout.addView(sizeInfo)
        layout.addView(resetButton)
        layout.addView(enableButton)
        layout.addView(selectButton)

        setContentView(layout)
    }
}
