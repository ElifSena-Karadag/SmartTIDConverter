package com.example.sesliceviriuygulamasi

class SignSequenceBuffer(
    private val maxFrames: Int = 12
) {
    private val frames = ArrayDeque<FloatArray>()

    fun add(features: MotionFeatures) {
        val arr = floatArrayOf(
            features.motionAmount,
            features.centroidX,
            features.centroidY,
            features.changedCells.toFloat()
        )
        if (frames.size >= maxFrames) frames.removeFirst()
        frames.addLast(arr)
    }

    fun isReady(): Boolean = frames.size == maxFrames

    fun clear() = frames.clear()

    fun flatten(): FloatArray {
        val out = FloatArray(maxFrames * 4)
        var idx = 0
        for (f in frames) {
            for (v in f) out[idx++] = v
        }
        return out
    }
}
