package com.example.sesliceviriuygulamasi

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageFormat
import android.graphics.Matrix
import android.graphics.Rect
import android.graphics.YuvImage
import androidx.camera.core.ImageProxy
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarker
import java.io.ByteArrayOutputStream

class MediaPipeLandmarkExtractor(private val context: Context) {

    companion object {
        const val FEATURE_SIZE = 126
    }

    private val handLandmarker: HandLandmarker by lazy {
        val baseOptions = BaseOptions.builder()
            .setModelAssetPath("hand_landmarker.task")
            .build()

        val options = HandLandmarker.HandLandmarkerOptions.builder()
            .setBaseOptions(baseOptions)
            .setNumHands(2)
            .setMinHandDetectionConfidence(0.45f)
            .setMinHandPresenceConfidence(0.45f)
            .setMinTrackingConfidence(0.45f)
            .setRunningMode(RunningMode.IMAGE)
            .build()

        HandLandmarker.createFromOptions(context, options)
    }

    fun extract(imageProxy: ImageProxy): FloatArray {
        val bitmap = imageProxy.toBitmap() ?: return FloatArray(FEATURE_SIZE)
        val mpImage = BitmapImageBuilder(bitmap).build()
        val handResult = handLandmarker.detect(mpImage)

        val rightHand = FloatArray(63)
        val leftHand = FloatArray(63)

        val handLandmarks = handResult.landmarks()
        val handednesses = handResult.handednesses()

        for (i in handLandmarks.indices) {
            val label = handednesses
                .getOrNull(i)
                ?.firstOrNull()
                ?.categoryName()
                ?.lowercase()
                ?: ""

            val target = if (label == "left") leftHand else rightHand
            var k = 0
            for (lm in handLandmarks[i]) {
                if (k + 2 < target.size) {
                    target[k++] = lm.x()
                    target[k++] = lm.y()
                    target[k++] = lm.z()
                }
            }
        }

        val full = FloatArray(FEATURE_SIZE)
// 5 kelimelik yeni modelin eğitim CSV sırası: left hand + right hand
        System.arraycopy(leftHand, 0, full, 0, 63)
        System.arraycopy(rightHand, 0, full, 63, 63)
        return full
    }

    private fun ImageProxy.toBitmap(): Bitmap? {
        val nv21 = yuv420888ToNv21(this)
        val yuvImage = YuvImage(nv21, ImageFormat.NV21, width, height, null)
        val out = ByteArrayOutputStream()
        yuvImage.compressToJpeg(Rect(0, 0, width, height), 90, out)
        val bytes = out.toByteArray()
        var bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null

        val matrix = Matrix().apply {
            postRotate(imageInfo.rotationDegrees.toFloat())
            // Model eğitim verisi arka kamera / aynasız görüntüye daha yakın olduğu için
            // burada ayna dönüşümü yapılmıyor. Ön kamera aynalama left/right etiketlerini
            // ters yorumlatıp yanlış kelimeye sebep olabiliyordu.
        }

        bitmap = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        return bitmap
    }

    private fun yuv420888ToNv21(image: ImageProxy): ByteArray {
        val yBuffer = image.planes[0].buffer
        val uBuffer = image.planes[1].buffer
        val vBuffer = image.planes[2].buffer

        val ySize = yBuffer.remaining()
        val uSize = uBuffer.remaining()
        val vSize = vBuffer.remaining()

        val nv21 = ByteArray(ySize + uSize + vSize)
        yBuffer.get(nv21, 0, ySize)
        vBuffer.get(nv21, ySize, vSize)
        uBuffer.get(nv21, ySize + vSize, uSize)
        return nv21
    }
}
