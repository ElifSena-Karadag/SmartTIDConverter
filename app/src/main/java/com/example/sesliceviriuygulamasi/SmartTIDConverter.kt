package com.example.sesliceviriuygulamasi

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.util.Locale
import zemberek.morphology.TurkishMorphology
import zemberek.morphology.analysis.SingleAnalysis

class SmartTIDConverter(private val context: Context) {

    private val tr = Locale("tr", "TR")

    private val morphology: TurkishMorphology by lazy {
        System.setProperty("zemberek.disableCache", "true")
        TurkishMorphology.builder()
            .disableCache()
            .setLexicon()
            .build()
    }

    private fun loadJsonAsset(filename: String): JSONObject {
        return try {
            context.assets.open(filename).bufferedReader().use { br ->
                JSONObject(br.readText())
            }
        } catch (e: Exception) {
            JSONObject()
        }
    }


    private val gold = loadJsonAsset("tid_dictionary2.json")

    private val dict = loadJsonAsset("tid_dictionary.json")

    private fun bestOf(word: String): SingleAnalysis? {
        return try {
            val a = morphology.analyzeSentence(word)
            val d = morphology.disambiguate(word, a)
            d.bestAnalysis().firstOrNull()
        } catch (_: Exception) { null }
    }

    private fun lemmaOf(word: String): String {
        return bestOf(word)?.dictionaryItem?.lemma ?: word
    }

    private fun hasTag(word: String, tag: String): Boolean {
        return bestOf(word)?.formatLong()?.contains(tag) == true
    }

    private fun toMakMek(root: String): String {
        val kalin = "aıou"
        val lastVowel = root.lowercase(tr).lastOrNull { it in "aeıioöuü" } ?: 'a'
        return if (lastVowel in kalin) root + "mak" else root + "mek"
    }

    suspend fun convert(sentence: String): String = withContext(Dispatchers.Default) {

        val originalTokens = sentence.lowercase(tr)
            .split(Regex("\\s+"))
            .map { it.replace(Regex("[^a-zçğıöşü]"), "") }
            .filter { it.isNotBlank() }

        val normalizedRaw = originalTokens.map { w ->
            if (gold.has(w)) return@map gold.getString(w)
            if (dict.has(w)) return@map dict.getString(w)
            if (hasTag(w, "FIIL") || hasTag(w, "ISIM_FIIL")) {
                val lemma = lemmaOf(w)
                return@map toMakMek(lemma)
            }
            lemmaOf(w)
        }

        val normalized = normalizedRaw.flatMap { item ->
            item.split(Regex("\\s+")).filter { it.isNotBlank() }
        }

        val qPatterns = listOf(
            "musun", "mısın", "misin", "müsün",
            "musunuz", "mısınız", "misiniz", "müsünüz"
        )

        val normalizedQ = normalized.map { t ->
            when {
                qPatterns.any { pat -> t.contains(pat) } -> "<Q>"
                t in listOf("mı", "mi", "mu", "mü") -> "<Q>"
                else -> t
            }
        }

        val pronouns = setOf("ben", "sen", "o", "biz", "siz", "onlar")
        val specials = mutableListOf<String>()
        val isVerb = { s: String -> s.endsWith("mak") || s.endsWith("mek") }

        val explicitSubject = originalTokens.firstOrNull { it in pronouns }
        val morphSubject = detectSubject(sentence)

        val subject = mutableListOf<String>()
        if (!explicitSubject.isNullOrBlank()) {
            subject.add(explicitSubject)
        } else if (!morphSubject.isNullOrBlank()) {
            subject.add(morphSubject)
        }

        val verbs = mutableListOf<String>()
        val nouns = mutableListOf<String>()

        for (t in normalizedQ) {
            when {
                t == "<NEG>" || t == "<Q>" -> specials.add(t)
                isVerb(t) -> verbs.add(t)
                subject.size == 1 && t == subject[0] -> {}
                else -> nouns.add(t)
            }
        }

        val governing = setOf(
            "sevmek","istemek","öğrenmek","başlamak",
            "düşünmek","denemek","bitirmek","unutmak"
        )
        val mainVerb = verbs.lastOrNull { it in governing } ?: verbs.lastOrNull()
        val helpers = verbs.filter { it != mainVerb }
        val orderedVerbs = helpers + listOfNotNull(mainVerb)

        val base = subject + nouns + orderedVerbs
        val finalTokens = base + specials

        return@withContext finalTokens.joinToString(" ").trim()
    }

    private fun detectSubject(sentence: String): String {
        val s = sentence.lowercase(tr)

        val qPatterns = listOf(
            "musun", "mısın", "misin", "müsün",
            "musunuz", "mısınız", "misiniz", "müsünüz"
        )
        if (qPatterns.any { s.contains(it) }) {
            return ""
        }

        return when {
            Regex("(yorum|iyorum|uyorum|üyorum)\\b").containsMatchIn(s) -> "ben"
            Regex("(dım|dim|dum|düm|tım|tim|tum|tüm)\\b").containsMatchIn(s) -> "ben"
            Regex("(acağım|eceğim)\\b").containsMatchIn(s) -> "ben"

            Regex("(sın|sin|sun|sün)\\b").containsMatchIn(s) -> "sen"
            Regex("(yoruz|ıyoruz|uyoruz|üyoruz)\\b").containsMatchIn(s) -> "biz"
            Regex("(sınız|siniz|sunuz|sünüz)\\b").containsMatchIn(s) -> "siz"
            Regex("yorlar\\b").containsMatchIn(s) -> "onlar"

            else -> ""
        }
    }
}
