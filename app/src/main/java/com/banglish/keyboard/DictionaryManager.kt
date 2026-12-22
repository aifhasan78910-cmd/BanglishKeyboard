package com.banglish.keyboard

import android.content.Context
import org.json.JSONObject
import java.util.Locale

object DictionaryManager {

    private val reverseMap = HashMap<String, MutableList<String>>()
    private val forwardMap = HashMap<String, List<String>>()
    private val prefixMap = HashMap<String, MutableList<String>>()

    @Volatile
    private var loaded = false

    private val specialSuggestions = mapOf(
        "ami" to listOf("আমি"),
        "amii" to listOf("আমিই"),
        "aami" to listOf("আমি"),
        "aamii" to listOf("আমিই"),
        "amio" to listOf("আমিও"),
        "tumi" to listOf("তুমি"),
        "tumii" to listOf("তুমিই"),
        "tumio" to listOf("তুমিও"),
        "amader" to listOf("আমাদের"),
        "tomar" to listOf("তোমার"),
        "tomake" to listOf("তোমাকে"),
        "valo" to listOf("ভালো"),
        "bhalo" to listOf("ভালো"),
        "bhalobashi" to listOf("ভালোবাসি"),
        "valobashi" to listOf("ভালোবাসি"),
        "achi" to listOf("আছি"),
        "acho" to listOf("আছো"),
        "ache" to listOf("আছে"),
        "kemon" to listOf("কেমন"),
        "keno" to listOf("কেন"),
        "ki" to listOf("কি", "কী"),
        "kee" to listOf("কী"),
        "hoy" to listOf("হয়"),
        "hoye" to listOf("হয়ে")
    )

    private val consonants = linkedMapOf(
        "chh" to "ছ", "kh" to "খ", "gh" to "ঘ",
        "ch" to "চ", "jh" to "ঝ", "th" to "থ",
        "dh" to "ধ", "ph" to "ফ", "bh" to "ভ",
        "sh" to "শ", "ng" to "ঙ", "ny" to "ঞ",
        "tt" to "ট", "dd" to "ড", "rr" to "ড়",
        "k" to "ক", "g" to "গ", "j" to "জ",
        "t" to "ত", "d" to "দ", "n" to "ন",
        "p" to "প", "f" to "ফ", "b" to "ব",
        "m" to "ম", "r" to "র", "l" to "ল",
        "s" to "স", "h" to "হ", "y" to "য়",
        "w" to "ও", "v" to "ভ", "z" to "জ",
        "q" to "ক", "c" to "ক", "x" to "ক্স"
    )

    private val independentVowels = linkedMapOf(
        "aa" to "আ", "ee" to "ঈ", "ii" to "ঈ",
        "oo" to "ঊ", "uu" to "ঊ", "oi" to "ঐ",
        "ou" to "ঔ", "au" to "ঔ",
        "a" to "আ", "i" to "ই", "u" to "উ",
        "e" to "এ", "o" to "ও"
    )

    private val vowelSigns = mapOf(
        "aa" to "া", "ee" to "ী", "ii" to "ী",
        "oo" to "ূ", "uu" to "ূ", "oi" to "ৈ",
        "ou" to "ৌ", "au" to "ৌ",
        "a" to "া", "i" to "ি", "u" to "ু",
        "e" to "ে", "o" to "ো"
    )

    private val tokens: List<String> by lazy {
        (consonants.keys + independentVowels.keys)
            .distinct()
            .sortedByDescending { it.length }
    }

    // প্রচলিত শব্দের সঠিক Banglish বানান
    private val specialBanglish = mapOf(
        "ইঞ্জিন" to "engine",
        "ইঞ্জিনিয়ার" to "engineer",
        "ইঞ্জিনিয়ার" to "engineer",
        "ইঞ্জিনিয়ারিং" to "engineering",
        "ইঞ্জিনিয়ারিং" to "engineering",
        "হ্যালো" to "hello"
    )

    // বাংলা অক্ষর থেকে Banglish
    private val banglaConsonants = mapOf(
        'ক' to "k", 'খ' to "kh", 'গ' to "g", 'ঘ' to "gh", 'ঙ' to "ng",
        'চ' to "ch", 'ছ' to "chh", 'জ' to "j", 'ঝ' to "jh", 'ঞ' to "ny",
        'ট' to "t", 'ঠ' to "th", 'ড' to "d", 'ঢ' to "dh", 'ণ' to "n",
        'ত' to "t", 'থ' to "th", 'দ' to "d", 'ধ' to "dh", 'ন' to "n",
        'প' to "p", 'ফ' to "ph", 'ব' to "b", 'ভ' to "bh", 'ম' to "m",
        'য' to "j", 'র' to "r", 'ল' to "l", 'শ' to "sh", 'ষ' to "sh",
        'স' to "s", 'হ' to "h", 'ড়' to "r", 'ঢ়' to "rh", 'য়' to "y",
        'ৎ' to "t", 'ং' to "ng"
    )

    private val banglaVowels = mapOf(
        'অ' to "o", 'আ' to "a", 'ই' to "i", 'ঈ' to "i",
        'উ' to "u", 'ঊ' to "u", 'ঋ' to "ri",
        'এ' to "e", 'ঐ' to "oi", 'ও' to "o", 'ঔ' to "ou"
    )

    private val banglaSigns = mapOf(
        'া' to "a", 'ি' to "i", 'ী' to "i",
        'ু' to "u", 'ূ' to "u", 'ৃ' to "ri",
        'ে' to "e", 'ৈ' to "oi", 'ো' to "o", 'ৌ' to "ou"
    )

    @Synchronized
    fun load(context: Context) {
        if (loaded) return

        try {
            reverseMap.clear()
            forwardMap.clear()
            prefixMap.clear()

            val json = context.assets.open("dictionary.js")
                .bufferedReader(Charsets.UTF_8)
                .use { it.readText() }

            val data = JSONObject(json)
            val keys = data.keys()

            while (keys.hasNext()) {
                val bangla = keys.next()
                val array = data.getJSONArray(bangla)
                val spellings = ArrayList<String>()

                for (i in 0 until array.length()) {
                    val spelling = normalize(array.getString(i))
                    if (spelling.isBlank()) continue

                    if (spelling !in spellings) spellings.add(spelling)

                    val words = reverseMap.getOrPut(spelling) {
                        ArrayList()
                    }
                    if (bangla !in words) words.add(bangla)

                    val maxPrefix = minOf(12, spelling.length)

                    for (length in 2..maxPrefix) {
                        val prefix = spelling.substring(0, length)
                        val suggestions = prefixMap.getOrPut(prefix) {
                            ArrayList()
                        }
                        if (bangla !in suggestions) suggestions.add(bangla)
                    }
                }

                forwardMap[bangla] = spellings
            }

            loaded = true
        } catch (e: Exception) {
            loaded = false
            reverseMap.clear()
            forwardMap.clear()
            prefixMap.clear()
            e.printStackTrace()
        }
    }

    fun normalize(text: String): String =
        text.trim().lowercase(Locale.ROOT)

    fun transliterate(input: String): String {
        val text = normalize(input)
        if (text.isEmpty()) return ""

        specialSuggestions[text]?.firstOrNull()?.let { return it }
        reverseMap[text]?.firstOrNull()?.let { return it }

        val output = StringBuilder()
        var index = 0
        var previousWasConsonant = false

        while (index < text.length) {
            val token = tokens.firstOrNull {
                text.regionMatches(index, it, 0, it.length)
            }

            if (token == null) {
                output.append(text[index])
                previousWasConsonant = false
                index++
                continue
            }

            if (independentVowels.containsKey(token)) {
                output.append(
                    if (previousWasConsonant) vowelSigns[token] ?: ""
                    else independentVowels[token] ?: ""
                )
                previousWasConsonant = false
            } else {
                if (previousWasConsonant) output.append("্")
                output.append(consonants[token] ?: "")
                previousWasConsonant = true
            }

            index += token.length
        }

        return output.toString()
    }

    // যেকোনো বাংলা বাক্যকে অক্ষরভিত্তিক Banglish করা
    fun toBanglish(text: String): String {
        if (text.isEmpty()) return ""

        specialBanglish[text.trim()]?.let { return it }

        val output = StringBuilder()
        var index = 0

        while (index < text.length) {
            val ch = text[index]

            when {
                banglaVowels.containsKey(ch) -> {
                    output.append(banglaVowels[ch])
                }

                banglaConsonants.containsKey(ch) -> {
                    val roman = banglaConsonants[ch] ?: ""
                    output.append(roman)

                    val next = text.getOrNull(index + 1)

                    when {
                        next == '্' -> {
                            index++
                        }
                        next != null && banglaSigns.containsKey(next) -> {
                            // পরের স্বরচিহ্ন পরের ধাপে যোগ হবে
                        }
                        next == 'ং' || next == 'ঃ' || next == 'ঁ' -> {
                            // পরের চিহ্ন আলাদাভাবে যোগ হবে
                        }
                        next == null || next == ' ' ||
                            (next != null && next in ".,!?;:।") -> {
                            // শব্দের শেষে অতিরিক্ত স্বর যোগ হবে না
                        }
                        else -> {
                            output.append("o")
                        }
                    }
                }

                banglaSigns.containsKey(ch) -> {
                    output.append(banglaSigns[ch])
                }

                ch == '্' -> {
                    // হসন্তে আগের ব্যঞ্জনের অন্তর্নিহিত স্বর বন্ধ
                }

                ch == 'ং' -> output.append("ng")
                ch == 'ঃ' -> output.append("h")
                ch == 'ঁ' -> output.append("n")

                ch == '।' -> output.append(".")
                else -> output.append(ch)
            }

            index++
        }

        return output.toString()
    }

    private fun getPrefixRank(word: String, key: String): Int {
        val spellings = forwardMap[word] ?: return Int.MAX_VALUE

        return spellings
            .filter { it.startsWith(key) }
            .minOfOrNull { it.length - key.length }
            ?: Int.MAX_VALUE
    }

    fun getBanglaSuggestions(text: String): List<String> {
        val key = normalize(text)
        if (key.isBlank()) return emptyList()

        val results = LinkedHashSet<String>()

        specialSuggestions[key]?.let { results.addAll(it) }
        reverseMap[key]?.let { results.addAll(it) }

        if (key.length in 2..12) {
            val ranked = prefixMap[key]
                .orEmpty()
                .sortedBy { getPrefixRank(it, key) }

            results.addAll(ranked)
        }

        if (results.isEmpty()) {
            val converted = transliterate(key)
            if (converted.isNotBlank()) results.add(converted)
        }

        return results.take(12)
    }

    fun getBanglishSuggestions(text: String): List<String> =
        forwardMap[text.trim()] ?: emptyList()

    fun getWordCount(): Int = forwardMap.size

    fun isLoaded(): Boolean = loaded
}
