package com.example.sesliceviriuygulamasi

class SignMotionInterpreter {

    fun update(features: MotionFeatures): CameraSignResult {
        return CameraSignResult(
            label = "bekleniyor",
            confidence = 0.0f,
            debugMessage = "Durum: İşaret bekleniyor"
        )
    }
}

data class CameraSignResult(
    val label: String,
    val confidence: Float,
    val debugMessage: String
)