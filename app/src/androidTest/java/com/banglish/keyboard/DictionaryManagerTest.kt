package com.banglish.keyboard

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DictionaryManagerTest {

    @Before
    fun loadDictionary() {
        val context = InstrumentationRegistry
            .getInstrumentation()
            .targetContext

        DictionaryManager.load(context)

        assertTrue(
            "Dictionary did not load",
            DictionaryManager.isLoaded()
        )
    }

    @Test
    fun dictionaryContainsWords() {
        assertTrue(
            "Dictionary is empty",
            DictionaryManager.getWordCount() > 0
        )
    }

    @Test
    fun dictionaryCountMatchesAsset() {
        val context = InstrumentationRegistry
            .getInstrumentation()
            .targetContext

        val json = context.assets.open("dictionary.js")
            .bufferedReader(Charsets.UTF_8)
            .use { it.readText() }

        val dictionary = JSONObject(json)

        assertEquals(
            "Dictionary word count mismatch",
            dictionary.length(),
            DictionaryManager.getWordCount()
        )
    }

    @Test
    fun everyDictionaryEntryHasValidMappings() {
        val context = InstrumentationRegistry
            .getInstrumentation()
            .targetContext

        val json = context.assets.open("dictionary.js")
            .bufferedReader(Charsets.UTF_8)
            .use { it.readText() }

        val dictionary = JSONObject(json)
        val reverse = HashMap<String, MutableSet<String>>()
        val keys = dictionary.keys()

        while (keys.hasNext()) {
            val bangla = keys.next()
            val array = dictionary.getJSONArray(bangla)

            assertTrue(
                "Empty Banglish list for: $bangla",
                array.length() > 0
            )

            val expectedSpellings = ArrayList<String>()

            for (i in 0 until array.length()) {
                val spelling = array.getString(i).trim().lowercase()

                assertTrue(
                    "Blank spelling for: $bangla",
                    spelling.isNotBlank()
                )

                expectedSpellings.add(spelling)

                reverse.getOrPut(spelling) {
                    mutableSetOf()
                }.add(bangla)
            }

            assertEquals(
                "Banglish suggestions mismatch for: $bangla",
                expectedSpellings.distinct(),
                DictionaryManager.getBanglishSuggestions(bangla)
            )
        }

        for ((spelling, expectedWords) in reverse) {
            val actual = DictionaryManager.transliterate(spelling)

            assertTrue(
                "Wrong reverse mapping for '$spelling': got '$actual', expected one of $expectedWords",
                actual in expectedWords
            )
        }
    }

    @Test
    fun amiConvertsToBangla() {
        assertEquals("আমি", DictionaryManager.transliterate("ami"))
    }

    @Test
    fun bhaloConvertsToBangla() {
        assertEquals("ভালো", DictionaryManager.transliterate("bhalo"))
    }

    @Test
    fun valoConvertsToBangla() {
        assertEquals("ভালো", DictionaryManager.transliterate("valo"))
    }

    @Test
    fun uppercaseInputIsNormalized() {
        assertEquals("আমি", DictionaryManager.transliterate("AMI"))
    }

    @Test
    fun engineConvertsToBanglish() {
        assertEquals("engine", DictionaryManager.toBanglish("ইঞ্জিন"))
    }

    @Test
    fun helloConvertsToBanglish() {
        assertEquals("hello", DictionaryManager.toBanglish("হ্যালো"))
    }

    @Test
    fun suggestionsContainExpectedWord() {
        assertTrue(
            "ami suggestions missing আমি",
            DictionaryManager.getBanglaSuggestions("ami").contains("আমি")
        )
    }

    @Test
    fun banglishSuggestionsExist() {
        assertTrue(
            "ভালো suggestions missing",
            DictionaryManager.getBanglishSuggestions("ভালো").contains("bhalo")
        )
    }

    @Test
    fun emptyInputIsHandled() {
        assertEquals("", DictionaryManager.transliterate(""))
        assertTrue(DictionaryManager.getBanglaSuggestions("").isEmpty())
    }
}
