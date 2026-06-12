package com.example.sesliceviriuygulamasi

import android.content.Intent
import android.os.Bundle
import android.widget.LinearLayout
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private lateinit var btnVoice: LinearLayout
    private lateinit var btnText: LinearLayout
    private lateinit var btnCamera: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        btnVoice = findViewById(R.id.btnVoice)
        btnText = findViewById(R.id.btnText)
        btnCamera = findViewById(R.id.btnCamera)

        btnVoice.setOnClickListener {
            startActivity(Intent(this, VoiceActivity::class.java))
        }

        btnText.setOnClickListener {
            startActivity(Intent(this, TextActivity::class.java))
        }

        btnCamera.setOnClickListener {
            startActivity(Intent(this, CameraRecognitionActivity::class.java))
        }
    }
}
