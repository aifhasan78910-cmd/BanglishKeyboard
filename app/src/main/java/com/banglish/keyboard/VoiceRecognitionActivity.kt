package com.banglish.keyboard

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import android.speech.RecognizerIntent
import android.widget.Toast

class VoiceRecognitionActivity : Activity() {

    companion object {
        const val EXTRA_LANGUAGE_CODE = "voice_language_code"
        private const val REQUEST_RECOGNIZE_SPEECH = 4107
    }

    private var languageCode: String = "bn"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        languageCode = intent.getStringExtra(EXTRA_LANGUAGE_CODE) ?: "bn"

        val languageTag = if (languageCode == "bn") "bn-BD" else "en-US"

        val recognizeIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, languageTag)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            putExtra(
                RecognizerIntent.EXTRA_PROMPT,
                if (languageCode == "bn") "বাংলায় কথা বলুন" else "Speak now"
            )
        }

        try {
            startActivityForResult(
                recognizeIntent,
                REQUEST_RECOGNIZE_SPEECH
            )
        } catch (error: ActivityNotFoundException) {
            Toast.makeText(
                this,
                "এই ডিভাইসে Speech Recognition সার্ভিস পাওয়া যায়নি।",
                Toast.LENGTH_LONG
            ).show()
            finish()
        } catch (error: Exception) {
            Toast.makeText(
                this,
                "Voice Recognition চালু করা যায়নি।",
                Toast.LENGTH_LONG
            ).show()
            finish()
        }
    }

    @Deprecated("Deprecated by Android; retained for broad device compatibility.")
    override fun onActivityResult(
        requestCode: Int,
        resultCode: Int,
        data: Intent?
    ) {
        super.onActivityResult(requestCode, resultCode, data)

        if (requestCode == REQUEST_RECOGNIZE_SPEECH &&
            resultCode == RESULT_OK
        ) {
            val results = data?.getStringArrayListExtra(
                RecognizerIntent.EXTRA_RESULTS
            )
            val recognizedText = results?.firstOrNull().orEmpty()

            if (recognizedText.isNotBlank()) {
                KeyboardService.deliverVoiceResult(
                    recognizedText,
                    languageCode
                )
            }
        }

        finish()
    }
}
