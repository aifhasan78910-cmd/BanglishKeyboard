package com.banglish.keyboard

import android.content.Context
import org.json.JSONObject
import java.util.Locale

object DictionaryManager {

    private val reverseMap =
        mutableMapOf<String, MutableList<String>>()

    private val forwardMap =
        mutableMapOf<String, List<String>>()

    private var loaded = false

    @Synchronized
    fun load(context: Context) {
        if (loaded) return

        try {
            val json = context.assets
                .open("dictionary.js")
                .bufferedReader()
                .use { it.readText() }

            val data = JSONObject(json)
            val keys = data.keys()

            while (keys.hasNext()) {
                val bangla = keys.next()
                val array = data.getJSONArray(bangla)

                val spellings = mutableListOf<String>()

                for (i in 0 until array.length()) {
                    val spelling =
                        normalize(array.getString(i))

                    if (spelling.isBlank()) continue

                    if (!spellings.contains(spelling)) {
                        spellings.add(spelling)
                    }

                    val words = reverseMap.getOrPut(spelling) {
                        mutableListOf()
                    }

                    if (!words.contains(bangla)) {
                        words.add(bangla)
                    }
                }

                forwardMap[bangla] = spellings
            }

            loaded = true

        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun normalize(text: String): String {
        return text.trim().lowercase(Locale.ROOT)
    }

    fun getBanglaSuggestions(text: String): List<String> {
        return reverseMap[normalize(text)] ?: emptyList()
    }

    fun getBanglishSuggestions(text: String): List<String> {
        return forwardMap[text.trim()] ?: emptyList()
    }

    fun getWordCount(): Int {
        return forwardMap.size
    }

    fun isLoaded(): Boolean {
        return loaded
    }
}
