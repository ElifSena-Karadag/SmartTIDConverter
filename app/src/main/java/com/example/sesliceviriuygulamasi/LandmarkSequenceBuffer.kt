package com.example.sesliceviriuygulamasi

import kotlin.math.roundToInt

class LandmarkSequenceBuffer(
    private val modelFrames: Int = 30,
    private val minFramesForPrediction: Int = 15,
    private val featureSize: Int = 126
) {
    private val frames = ArrayDeque<FloatArray>()

    fun add(frame: FloatArray) {
        if (frame.size != featureSize) return
        if (frames.size >= modelFrames) frames.removeFirst()
        frames.addLast(frame.copyOf())
    }

    fun clear() = frames.clear()

    fun size(): Int = frames.size

    fun isReady(): Boolean = frames.size >= minFramesForPrediction

    /**
     * Model 30 frame bekliyor ama kullanıcıyı 30 frame boyunca işaret yaptırmak yoruyor.
     * Bu yüzden 24+ frame toplanınca mevcut hareketi 30 frame'e eşit aralıklı örnekleyerek
     * genişletiyoruz. Böylece tek işaret daha erken tahmin edilir.
     */
    fun flatten(): FloatArray {
        val source = frames.toList()
        val out = FloatArray(modelFrames * featureSize)
        if (source.isEmpty()) return out

        var idx = 0
        for (t in 0 until modelFrames) {
            val srcIndex = if (source.size == 1) {
                0
            } else {
                ((t.toFloat() / (modelFrames - 1)) * (source.size - 1)).roundToInt()
                    .coerceIn(0, source.size - 1)
            }
            val frame = source[srcIndex]
            for (v in frame) out[idx++] = v
        }
        return out
    }
}
