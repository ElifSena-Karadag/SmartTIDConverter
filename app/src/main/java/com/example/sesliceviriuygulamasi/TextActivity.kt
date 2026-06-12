package com.example.sesliceviriuygulamasi

import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.VideoView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.addTextChangedListener
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import java.util.Locale

class TextActivity : AppCompatActivity() {

    private lateinit var etInput: EditText
    private lateinit var btnClear: ImageView
    private lateinit var btnConvertText: LinearLayout
    private lateinit var tvTypedText: TextView
    private lateinit var videoView: VideoView

    private val videoQueue: MutableList<Int> = mutableListOf()
    private var isPlayingQueue: Boolean = false

    private val tr = Locale("tr", "TR")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_text)

        etInput = findViewById(R.id.etInput)
        btnClear = findViewById(R.id.btnClear)
        btnConvertText = findViewById(R.id.btnConvertText)
        tvTypedText = findViewById(R.id.tvTypedText)
        videoView = findViewById(R.id.videoView)

        videoView.visibility = View.INVISIBLE

        etInput.addTextChangedListener {
            btnClear.visibility = if (it.isNullOrEmpty()) View.GONE else View.VISIBLE

            if (it.isNullOrEmpty()) {
                tvTypedText.text = "📝 Yazdığın: -"
                clearVideoQueue()
            }
        }

        btnClear.setOnClickListener {
            etInput.text.clear()
            tvTypedText.text = "📝 Yazdığın: -"
            clearVideoQueue()
        }

        btnConvertText.setOnClickListener {
            val input = etInput.text.toString().trim()

            if (input.isBlank()) {
                tvTypedText.text = "⚠️ Metin boş olamaz."
                clearVideoQueue()
                return@setOnClickListener
            }

            tvTypedText.text = "📝 Yazdığın: $input"

            val smart = SmartTIDConverter(this)

            lifecycleScope.launch {
                try {
                    val tid = smart.convert(input)
                    playVideosForTid(tid)
                } catch (e: Exception) {
                    clearVideoQueue()
                    e.printStackTrace()
                }
            }
        }

        videoView.setOnCompletionListener {
            playNextVideoInQueue()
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
}