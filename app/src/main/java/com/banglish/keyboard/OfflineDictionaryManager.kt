package com.banglish.keyboard

import android.content.Context
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.LinkedHashMap
import java.util.Locale
import java.util.zip.GZIPInputStream

object OfflineDictionaryManager {

    private var appContext: Context? = null
    private var manifest: JSONObject? = null

    private val cache = object : LinkedHashMap<String, JSONObject>(4, 0.75f, true) {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<String, JSONObject>?
        ): Boolean = size > 3
    }

    private val spellCache = object :
        LinkedHashMap<String, JSONObject>(4, 0.75f, true) {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<String, JSONObject>?
        ): Boolean = size > 4
    }

    @Synchronized
    private fun getSpellShard(first: String): JSONObject? {
        spellCache[first]?.let { return it }
        return try {
            val input = appContext?.assets?.open(
                "offline_dictionary/english_spell_index/$first.json.gz"
            ) ?: return null

            val json = GZIPInputStream(input).use { gzip ->
                BufferedReader(
                    InputStreamReader(gzip, Charsets.UTF_8)
                ).use { it.readText() }
            }

            JSONObject(json).also { spellCache[first] = it }
        } catch (e: Exception) {
            null
        }
    }

    private fun editDistance(a: String, b: String): Int {
        val rows = a.length + 1
        val cols = b.length + 1
        val dp = Array(rows) { IntArray(cols) }

        for (i in 0 until rows) dp[i][0] = i
        for (j in 0 until cols) dp[0][j] = j

        for (i in 1 until rows) {
            for (j in 1 until cols) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1

                dp[i][j] = minOf(
                    dp[i - 1][j] + 1,
                    dp[i][j - 1] + 1,
                    dp[i - 1][j - 1] + cost
                )

                if (i > 1 && j > 1 &&
                    a[i - 1] == b[j - 2] &&
                    a[i - 2] == b[j - 1]
                ) {
                    dp[i][j] = minOf(
                        dp[i][j],
                        dp[i - 2][j - 2] + 1
                    )
                }
            }
        }
        return dp[a.length][b.length]
    }

    private fun getEnglishSpellSuggestions(word: String, limit: Int): List<String> {
        if (word.length < 3 || !word.matches(Regex("[a-z]{3,24}"))) {
            return emptyList()
        }

        val keys = linkedSetOf(word)
        for (i in word.indices) {
            keys.add(word.removeRange(i, i + 1))
        }

        val candidates = linkedSetOf<String>()

        for (key in keys) {
            if (key.isEmpty()) continue
            val shard = getSpellShard(key.substring(0, 1)) ?: continue
            val array = shard.optJSONArray(key) ?: continue

            for (i in 0 until array.length()) {
                val candidate = array.optString(i)
                if (candidate.length in (word.length - 2)..(word.length + 2)) {
                    candidates.add(candidate)
                }
                if (candidates.size >= 1200) break
            }
            if (candidates.size >= 1200) break
        }

        return candidates.mapNotNull { candidate ->
            val distance = editDistance(word, candidate)
            if (distance in 1..2) candidate to distance else null
        }.sortedWith(
            compareBy<Pair<String, Int>> { it.second }
                .thenBy { kotlin.math.abs(it.first.length - word.length) }
                .thenBy { it.first }
        ).take(limit).map { it.first }
    }

    private val commonCorrections = mapOf(
        "en" to mapOf(
            "helo" to "hello",
            "injin" to "engine"
        ),
        "bn" to mapOf(
            "হেলো" to "হ্যালো",
            "ইনজিন" to "ইঞ্জিন"
        )
    )

    @Synchronized
    fun load(context: Context) {
        if (appContext != null && manifest != null) return

        appContext = context.applicationContext

        try {
            val json = context.assets.open(
                "offline_dictionary/manifest.json"
            ).bufferedReader(Charsets.UTF_8).use { it.readText() }

            manifest = JSONObject(json)
        } catch (e: Exception) {
            manifest = null
        }
    }

    @Synchronized
    private fun getShard(language: String, first: String): JSONObject? {
        val key = "$language:$first"
        cache[key]?.let { return it }

        return try {
            val info = manifest
                ?.optJSONObject(language)
                ?.optJSONObject(first) ?: return null

            val file = info.optString("file")
            if (file.isBlank()) return null

            val input = appContext?.assets?.open(
                "offline_dictionary/$file"
            ) ?: return null

            val json = GZIPInputStream(input).use { gzip ->
                BufferedReader(
                    InputStreamReader(gzip, Charsets.UTF_8)
                ).use { it.readText() }
            }

            JSONObject(json).also { cache[key] = it }
        } catch (e: Exception) {
            null
        }
    }

    fun getSuggestions(
        language: String,
        text: String,
        limit: Int = 8
    ): List<String> {
        val word = if (language == "en") {
            text.trim().lowercase(Locale.ROOT)
        } else {
            text.trim()
        }

        if (word.isBlank()) return emptyList()

        commonCorrections[language]?.get(word)?.let {
            return listOf(it)
        }

        val shard = getShard(language, word.substring(0, 1))
        val prefixResults = mutableListOf<String>()

        if (shard != null) {
            val iterator = shard.keys()
            while (iterator.hasNext()) {
                val candidate = iterator.next()
                if (candidate.startsWith(
                    word,
                    ignoreCase = language == "en"
                )) {
                    prefixResults.add(candidate)
                }
            }
        }

        if (language != "en") {
            return prefixResults.sortedWith(
                compareBy<String> { it.length }.thenBy { it }
            ).take(limit)
        }

        if (shard?.has(word) == true) {
            return prefixResults
                .filter { it != word }
                .sortedWith(compareBy<String> { it.length }.thenBy { it })
                .take(limit)
        }

        val typoResults = getEnglishSpellSuggestions(word, limit * 3)

        return (prefixResults + typoResults)
            .distinct()
            .sortedWith(
                compareBy<String> { editDistance(word, it) }
                    .thenBy { kotlin.math.abs(it.length - word.length) }
                    .thenBy { it }
            )
            .take(limit)
    }

    fun getEntry(language: String, word: String): String? {
        val key = if (language == "en") {
            word.trim().lowercase(Locale.ROOT)
        } else {
            word.trim()
        }

        if (key.isBlank()) return null

        return getShard(language, key.substring(0, 1))
            ?.optJSONObject(key)
            ?.toString()
    }

    fun isLoaded(): Boolean = manifest != null
}
