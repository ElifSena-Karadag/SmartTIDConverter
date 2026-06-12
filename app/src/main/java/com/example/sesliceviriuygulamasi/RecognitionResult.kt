package com.example.sesliceviriuygulamasi

data class RecognitionResult(
    val label: String,
    val confidence: Float,
    val source: String
)
