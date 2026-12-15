package com.fonayyr.app

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import java.nio.FloatBuffer

/** Bundled U2-Net(P) ONNX model: assets/model.onnx, 320x320 input. */
class Segmenter(context: Context) {
    private val S = 320
    private val env = OrtEnvironment.getEnvironment()
    private val session: OrtSession
    private val inputName: String

    init {
        val bytes = context.assets.open("model.onnx").use { it.readBytes() }
        val opts = OrtSession.SessionOptions().apply { setIntraOpNumThreads(4) }
        session = env.createSession(bytes, opts)
        inputName = session.inputNames.first()
    }

    private fun smooth(a: Float, b: Float, x: Float): Float {
        val t = ((x - a) / (b - a)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    fun cutout(src: Bitmap): Bitmap {
        val w = src.width
        val h = src.height

        // 1) preprocess
        val small = Bitmap.createScaledBitmap(src, S, S, true)
        val px = IntArray(S * S)
        small.getPixels(px, 0, S, 0, 0, S, S)
        var maxV = 1e-6f
        for (p in px) {
            maxV = maxOf(maxV, Color.red(p).toFloat(), Color.green(p).toFloat(), Color.blue(p).toFloat())
        }
        val mean = floatArrayOf(0.485f, 0.456f, 0.406f)
        val std = floatArrayOf(0.229f, 0.224f, 0.225f)
        val data = FloatArray(3 * S * S)
        val plane = S * S
        for (i in px.indices) {
            val p = px[i]
            data[i] = (Color.red(p) / maxV - mean[0]) / std[0]
            data[plane + i] = (Color.green(p) / maxV - mean[1]) / std[1]
            data[2 * plane + i] = (Color.blue(p) / maxV - mean[2]) / std[2]
        }

        // 2) inference
        val mask = FloatArray(plane)
        val tensor = OnnxTensor.createTensor(env, FloatBuffer.wrap(data), longArrayOf(1, 3, S.toLong(), S.toLong()))
        tensor.use {
            session.run(mapOf(inputName to tensor)).use { res ->
                val buf = (res[0] as OnnxTensor).floatBuffer
                buf.rewind()
                buf.get(mask)
            }
        }

        // 3) min-max normalize
        var mn = Float.MAX_VALUE
        var mx = -Float.MAX_VALUE
        for (v in mask) { if (v < mn) mn = v; if (v > mx) mx = v }
        val range = (mx - mn).coerceAtLeast(1e-6f)
        val maskPx = IntArray(plane)
        for (i in mask.indices) {
            val g = (((mask[i] - mn) / range) * 255f).toInt().coerceIn(0, 255)
            maskPx[i] = Color.rgb(g, g, g)
        }
        val maskSmall = Bitmap.createBitmap(S, S, Bitmap.Config.ARGB_8888)
        maskSmall.setPixels(maskPx, 0, S, 0, 0, S, S)

        // 4) upscale mask to original size (bilinear) and use as alpha
        val maskFull = Bitmap.createScaledBitmap(maskSmall, w, h, true)
        val mp = IntArray(w * h)
        maskFull.getPixels(mp, 0, w, 0, 0, w, h)
        val sp = IntArray(w * h)
        src.getPixels(sp, 0, w, 0, 0, w, h)
        for (i in sp.indices) {
            val m = (mp[i] and 0xFF) / 255f
            val a = (smooth(0.25f, 0.75f, m) * 255f).toInt()
            sp[i] = (a shl 24) or (sp[i] and 0x00FFFFFF)
        }
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(sp, 0, w, 0, 0, w, h)
        return out
    }
}
