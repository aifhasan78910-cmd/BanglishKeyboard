package com.banglish.keyboard

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.inputmethod.InputMethodManager
import android.content.Context
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        DictionaryManager.load(this)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(28, 28, 28, 28)
        }

        val title = TextView(this).apply {
            text = "Banglish Keyboard"
            textSize = 26f
            gravity = Gravity.CENTER
        }

        val description = TextView(this).apply {
            text = "বাংলা ও Banglish টাইপ করার কিবোর্ড\n\n" +
                "Dictionary words: ${DictionaryManager.getWordCount()}\n\n" +
                "প্রথমে কিবোর্ডটি চালু করুন, তারপর ব্যবহার করুন।"
            textSize = 17f
            gravity = Gravity.CENTER
            setPadding(0, 30, 0, 30)
        }

        val enableButton = Button(this).apply {
            text = "১. Enable Keyboard"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
            }
        }

        val selectButton = Button(this).apply {
            text = "২. Select Keyboard"
            setOnClickListener {
                val manager = getSystemService(Context.INPUT_METHOD_SERVICE)
                    as InputMethodManager
                manager.showInputMethodPicker()
            }
        }

        layout.addView(title)
        layout.addView(description)
        layout.addView(enableButton)
        layout.addView(selectButton)

        setContentView(layout)
    }
}
