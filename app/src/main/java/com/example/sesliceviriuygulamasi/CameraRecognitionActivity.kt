package com.example.sesliceviriuygulamasi

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.SystemClock
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import kotlin.math.abs

class CameraRecognitionActivity : AppCompatActivity() {

    private lateinit var previewView: PreviewView
    private lateinit var tvDetectedLabel: TextView
    private lateinit var tvDetectedConfidence: TextView
    private lateinit var tvDebugState: TextView
    private lateinit var tvSentence: TextView
    private lateinit var btnClearSentence: Button

    private lateinit var cameraExecutor: ExecutorService
    private lateinit var extractor: MediaPipeLandmarkExtractor
    private lateinit var sequenceBuffer: LandmarkSequenceBuffer
    private lateinit var signClassifier: SignClassifier

    private val predictionHistory = ArrayDeque<String>()
    private val maxHistorySize = 8
    private val stableNeeded = 3

    private val allowedWords = setOf(

        "alisveris",
        "bahce",
        "ev",
        "selam",
        "sen",
        "yemek_pisirmek",

    )

    private val sentenceWords = mutableListOf<String>()
    private var currentStableWord: String? = null
    private var lastCommittedWord: String? = null
    private var lastCommitTime = 0L
    private var previousFeatures: FloatArray? = null
    private var lowMotionFrameCount = 0

    private val commitCooldownMs = 1800L
    private val lowMotionNeededForCommit = 6
    private val noHandNeededForCommit = 3
    private val motionStopThreshold = 0.010f
    private var noHandFrameCount = 0

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) startCamera()
            else {
                Toast.makeText(this, "Kamera izni gerekli.", Toast.LENGTH_SHORT).show()
                tvDebugState.text = "Durum: Kamera izni verilmedi"
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_camera_recognition)

        previewView = findViewById(R.id.previewView)
        tvDetectedLabel = findViewById(R.id.tvDetectedLabel)
        tvDetectedConfidence = findViewById(R.id.tvDetectedConfidence)
        tvDebugState = findViewById(R.id.tvDebugState)
        tvSentence = findViewById(R.id.tvSentence)
        btnClearSentence = findViewById(R.id.btnClearSentence)

        extractor = MediaPipeLandmarkExtractor(this)
        sequenceBuffer = LandmarkSequenceBuffer()
        signClassifier = SignClassifier(this)
        cameraExecutor = Executors.newSingleThreadExecutor()

        tvSentence.text = "Cümle: "
        btnClearSentence.setOnClickListener { resetSentence() }

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            startCamera()
        } else {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    private fun prettifyWord(word: String): String {
        return when (word.lowercase()) {

            "alisveris" -> "Alışveriş"
            "bahce" -> "Bahçe"
            "ev" -> "Ev"
            "selam" -> "Selam"
            "sen" -> "Sen"
            "yemek_pisirmek" -> "Yemek Pişirmek"

            else -> word
        }
    }

    private fun startCamera() {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(this)

        cameraProviderFuture.addListener({
            val cameraProvider = cameraProviderFuture.get()

            val preview = Preview.Builder().build().also {
                it.surfaceProvider = previewView.surfaceProvider
            }

            val imageAnalysis = ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()
                .also { analysis ->
                    analysis.setAnalyzer(cameraExecutor) { imageProxy ->
                        try {
                            val features = extractor.extract(imageProxy)
                            val hasHand = features.any { abs(it) > 0.0001f }
                            val motionAmount = estimateMovement(features)

                            if (hasHand) {
                                sequenceBuffer.add(features)
                            }

                            val modelResult = if (hasHand && sequenceBuffer.isReady()) {
                                signClassifier.predict(sequenceBuffer.flatten())
                            } else {
                                null
                            }

                            val chosenLabel = modelResult?.label ?: "bekleniyor"
                            val chosenConfidence = modelResult?.confidence ?: 0f
                            val stableWord = updateStablePrediction(chosenLabel)

                            runOnUiThread {
                                val displayLabel =
                                    if (chosenLabel.lowercase() in allowedWords)
                                        (stableWord ?: chosenLabel)
                                    else
                                        "Bekleniyor"

                                val prettyLabel = prettifyWord(displayLabel)

                                tvDetectedLabel.text = "Algılanan: $prettyLabel"
                                tvDetectedConfidence.text = "Güven: %${(chosenConfidence * 100).toInt()}"
                                tvDebugState.text = when {
                                    !hasHand -> "Durum: El bekleniyor"
                                    modelResult == null -> "Durum: Hareket toplanıyor (${sequenceBuffer.size()}/15)"
                                    modelResult.label == "hata" -> "Durum: Model hatası - ${modelResult.source}"
                                    chosenLabel.lowercase() !in allowedWords -> "Durum: Bu kelime şu an kapalı."
                                    else -> "Durum: ${modelResult.source}. Kelime kilitlenince dur/elini çek."
                                }

                                handleSentenceCommit(stableWord, hasHand, motionAmount)
                            }
                        } catch (e: Exception) {
                            runOnUiThread {
                                tvDebugState.text = "Durum: Analiz hatası - ${e.message}"
                            }
                        } finally {
                            imageProxy.close()
                        }
                    }
                }

            val cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA

            try {
                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(this, cameraSelector, preview, imageAnalysis)
                tvDebugState.text = "Durum: Arka kamera hazır. İşareti yap, bitince elini sabit tut veya çek."
            } catch (e: Exception) {
                tvDebugState.text = "Durum: Kamera başlatılamadı - ${e.message}"
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun estimateMovement(features: FloatArray): Float {
        val prev = previousFeatures
        previousFeatures = features.copyOf()

        if (prev == null || prev.size != features.size) {
            return 1f
        }

        var total = 0f
        for (i in features.indices) {
            total += abs(features[i] - prev[i])
        }

        return total / features.size
    }

    private fun updateStablePrediction(label: String): String? {
        if (label == "bekleniyor" || label == "bilinmiyor" || label == "hata") {
            return null
        }

        val normalizedLabel = label.lowercase()

        if (normalizedLabel !in allowedWords) {
            return null
        }

        if (predictionHistory.size >= maxHistorySize) {
            predictionHistory.removeFirst()
        }

        predictionHistory.addLast(normalizedLabel)

        val best =
            predictionHistory
                .groupingBy { it }
                .eachCount()
                .maxByOrNull { it.value }
                ?: return null

        return if (best.value >= stableNeeded) {
            currentStableWord = best.key
            best.key
        } else {
            null
        }
    }

    private fun handleSentenceCommit(stableWord: String?, hasHand: Boolean, motionAmount: Float) {
        if (stableWord != null) {
            currentStableWord = stableWord
        }

        if (!hasHand) {
            noHandFrameCount++
            lowMotionFrameCount++
        } else {
            noHandFrameCount = 0

            if (motionAmount < motionStopThreshold) {
                lowMotionFrameCount++
            } else {
                lowMotionFrameCount = 0
            }
        }

        val now = SystemClock.elapsedRealtime()
        val wordToCommit = currentStableWord ?: return

        val shouldCommit =
            noHandFrameCount >= noHandNeededForCommit ||
                    lowMotionFrameCount >= lowMotionNeededForCommit

        if (shouldCommit && now - lastCommitTime >= commitCooldownMs) {
            if (wordToCommit != lastCommittedWord || now - lastCommitTime > 2500L) {
                sentenceWords.add(prettifyWord(wordToCommit))
                tvSentence.text = "Cümle: " + sentenceWords.joinToString(" ")
                lastCommittedWord = wordToCommit
            }

            lastCommitTime = now
            currentStableWord = null
            predictionHistory.clear()
            sequenceBuffer.clear()
            lowMotionFrameCount = 0
        }
    }

    private fun resetSentence() {
        sentenceWords.clear()
        tvSentence.text = "Cümle: "
        currentStableWord = null
        lastCommittedWord = null
        predictionHistory.clear()
        sequenceBuffer.clear()
        lowMotionFrameCount = 0
        noHandFrameCount = 0
    }

    override fun onDestroy() {
        super.onDestroy()
        cameraExecutor.shutdown()
    }
}