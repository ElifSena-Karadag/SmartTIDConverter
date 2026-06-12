package com.example.sesliceviriuygulamasi

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import android.widget.VideoView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import java.util.Locale

class VoiceActivity : AppCompatActivity() {

    private lateinit var btnStartVoice: LinearLayout
    private lateinit var tvHeardText: TextView

    private lateinit var videoView: VideoView

    private var recognizer: SpeechRecognizer? = null
    private lateinit var recognizerIntent: Intent
    private var isListening = false

    private val videoQueue: MutableList<Int> = mutableListOf()
    private var isPlayingQueue = false
    private val tr = Locale("tr", "TR")

    private val requestPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) startListening()
            else Toast.makeText(this, "Mikrofon izni gerekli!", Toast.LENGTH_SHORT).show()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_voice)

        btnStartVoice = findViewById(R.id.btnStartVoice)
        tvHeardText = findViewById(R.id.tvHeardText)
        videoView = findViewById(R.id.videoViewVoice)

        videoView.visibility = View.INVISIBLE

        recognizerIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "tr-TR")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }

        btnStartVoice.setOnClickListener {
            if (isListening) return@setOnClickListener

            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED

            if (!granted) {
                requestPermission.launch(Manifest.permission.RECORD_AUDIO)
            } else {
                tvHeardText.text = "🎤 Başlat’a bastın, ilk cümleni söyle."

                clearVideoQueue()
                startListening()
            }
        }

        videoView.setOnCompletionListener {
            playNextVideoInQueue()
        }
    }

    private fun ensureRecognizer() {
        if (recognizer != null) return

        recognizer = SpeechRecognizer.createSpeechRecognizer(this)

        recognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}

            override fun onResults(results: Bundle?) {
                isListening = false

                val list = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val text = list?.firstOrNull().orEmpty()

                if (text.isNotBlank()) {
                    tvHeardText.text = "🎤 Algılanan Cümle: $text"
                    convertToTid(text)
                } else {
                    tvHeardText.text = "⚠️ Ses algılanamadı, tekrar deneyebilirsin."
                    clearVideoQueue()
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {}

            override fun onError(error: Int) {
                isListening = false
                tvHeardText.text = "⚠️ Seni duyamadım, tekrar deneyebilirsin. (Hata: $error)"
                clearVideoQueue()
                Toast.makeText(this@VoiceActivity, "Dinleme hatası: $error", Toast.LENGTH_SHORT).show()
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
    }

    private fun startListening() {
        ensureRecognizer()
        try {
            recognizer?.startListening(recognizerIntent)
            isListening = true
        } catch (e: Exception) {
            isListening = false
            tvHeardText.text = "⚠️ Dinleme başlatılamadı: ${e.message}"
            clearVideoQueue()
        }
    }

    private fun convertToTid(text: String) {
        val smart = SmartTIDConverter(this)

        lifecycleScope.launch {
            try {
                val tid = smart.convert(text)

                playVideosForTid(tid)
            } catch (e: Exception) {
                clearVideoQueue()
            }
        }
    }

    private fun playVideosForTid(tid: String) {
        val words = tid
            .lowercase(tr)
            .split("\\s+".toRegex())
            .map { normalizeForResource(it) }
            .filter { it.isNotBlank() }

        val videoIds = mutableListOf<Int>()

        for (word in words) {
            val resId = resources.getIdentifier(word, "raw", packageName)
            if (resId != 0) {
                videoIds.add(resId)
            }
        }

        if (videoIds.isEmpty()) {
            clearVideoQueue()
            return
        }

        startVideoQueue(videoIds)
    }

    private fun normalizeForResource(raw: String): String {
        val lower = raw.lowercase(tr)

        val replaced = lower
            .replace("ı", "i")
            .replace("ş", "s")
            .replace("ğ", "g")
            .replace("ç", "c")
            .replace("ö", "o")
            .replace("ü", "u")

        return replaced.replace("[^a-z0-9]".toRegex(), "")
    }

    private fun startVideoQueue(videos: List<Int>) {
        videoQueue.clear()
        videoQueue.addAll(videos)
        isPlayingQueue = false
        playNextVideoInQueue()
    }

    private fun playNextVideoInQueue() {
        if (videoQueue.isEmpty()) {
            isPlayingQueue = false
            videoView.visibility = View.INVISIBLE
            return
        }

        val nextResId = videoQueue.removeAt(0)
        val uri = Uri.parse("android.resource://$packageName/$nextResId")

        videoView.visibility = View.VISIBLE
        videoView.setVideoURI(uri)
        videoView.start()
        isPlayingQueue = true
    }

    private fun clearVideoQueue() {
        videoQueue.clear()
        isPlayingQueue = false
        videoView.stopPlayback()
        videoView.visibility = View.INVISIBLE
    }

    override fun onDestroy() {
        super.onDestroy()
        clearVideoQueue()
        try {
            recognizer?.destroy()
        } catch (_: Exception) {}
        recognizer = null
    }
}