package com.example.sesliceviriuygulamasi

import android.content.Context
import org.tensorflow.lite.Interpreter
import java.io.FileInputStream
import java.nio.MappedByteBuffer
import java.nio.channels.FileChannel
import kotlin.math.exp

class SignClassifier(private val context: Context) {

    private val labels: List<String> = context.assets.open("labels.txt")
        .bufferedReader(Charsets.UTF_8)
        .readLines()
        .filter { it.isNotBlank() }

    private val mean: FloatArray = loadFloatArrayFromAsset("norm_mean.txt")
    private val std: FloatArray = loadFloatArrayFromAsset("norm_std.txt")

    private val interpreter: Interpreter by lazy {
        Interpreter(loadModelFile("sign_model.tflite"))
    }

    fun predict(flattened: FloatArray): RecognitionResult? {
        if (flattened.size != 30 * 126) {
            return RecognitionResult("hata", 0f, "flattened size=${flattened.size}")
        }

        if (mean.size != flattened.size || std.size != flattened.size) {
            return RecognitionResult("hata", 0f, "mean=${mean.size}, std=${std.size}, input=${flattened.size}")
        }
        return try {
            val normalized = FloatArray(flattened.size)

            for (i in flattened.indices) {
                normalized[i] = (flattened[i] - mean[i]) / std[i]
            }

            val input = Array(1) { Array(30) { FloatArray(126) } }

            var idx = 0
            for (t in 0 until 30) {
                for (f in 0 until 126) {
                    input[0][t][f] = normalized[idx++]
                }
            }

            val output = Array(1) { FloatArray(labels.size) }
            interpreter.run(input, output)

            val scores = normalizeOutput(output[0])

            val ranked = scores.indices.sortedByDescending { scores[it] }
            val bestIdx = ranked.firstOrNull() ?: return null
            val secondIdx = ranked.getOrNull(1) ?: bestIdx

            val confidence = scores[bestIdx]
            val secondConfidence = scores[secondIdx]
            val margin = confidence - secondConfidence
            val label = labels.getOrNull(bestIdx) ?: "bilinmiyor"

            val top3 = ranked
                .take(3)
                .joinToString(" | ") { i ->
                    "${labels.getOrNull(i) ?: i}:${"%.2f".format(scores[i])}"
                }

            val minConfidence = 0.75f
            val minMargin = 0.25f

            if (confidence < minConfidence || margin < minMargin) {
                RecognitionResult(
                    "bekleniyor",
                    confidence,
                    "Emin değil: top3=$top3, fark=${"%.2f".format(margin)}"
                )
            } else {
                RecognitionResult(
                    label,
                    confidence,
                    "TFLite top3=$top3, fark=${"%.2f".format(margin)}"
                )
            }

        } catch (e: Exception) {
            RecognitionResult("hata", 0f, "TFLite: ${e.message}")
        }
    }

    private fun loadFloatArrayFromAsset(assetName: String): FloatArray {
        return context.assets.open(assetName)
            .bufferedReader()
            .readText()
            .split(Regex("[,\\s]+"))
            .filter { it.isNotBlank() }
            .map { it.toFloat() }
            .toFloatArray()
    }

    private fun normalizeOutput(raw: FloatArray): FloatArray {
        val min = raw.minOrNull() ?: 0f
        val max = raw.maxOrNull() ?: 0f
        val sum = raw.sum()

        return if (min >= 0f && max <= 1f && sum in 0.90f..1.10f) {
            raw
        } else {
            softmax(raw)
        }
    }

    private fun softmax(x: FloatArray): FloatArray {
        val max = x.maxOrNull() ?: 0f
        val exps = x.map { exp((it - max).toDouble()).toFloat() }
        val sum = exps.sum().takeIf { it > 0f } ?: 1f
        return exps.map { it / sum }.toFloatArray()
    }

    private fun loadModelFile(assetName: String): MappedByteBuffer {
        val afd = context.assets.openFd(assetName)
        FileInputStream(afd.fileDescriptor).use { input ->
            val channel = input.channel
            return channel.map(FileChannel.MapMode.READ_ONLY, afd.startOffset, afd.declaredLength)
        }
    }
}