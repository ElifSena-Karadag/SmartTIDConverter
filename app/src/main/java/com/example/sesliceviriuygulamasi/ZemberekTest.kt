
package com.example.sesliceviriuygulamasi

import zemberek.morphology.TurkishMorphology
import zemberek.morphology.analysis.SingleAnalysis



fun main() {
    val morphology = TurkishMorphology.createWithDefaults()
    val word = "okuyorum"
    val analysis = morphology.analyzeSentence(word)
    val disambiguation = morphology.disambiguate(word, analysis)
    val best = disambiguation.bestAnalysis().firstOrNull()
    println(best?.dictionaryItem?.lemma)
}
