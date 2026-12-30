package com.kanzz.editor

import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.airbnb.lottie.LottieAnimationView
import com.airbnb.lottie.LottieDrawable

/**
 * Milestone proof: import a standalone vector Lottie JSON and play it natively.
 * Timeline placement and export composition are deliberately left for the next stage.
 */
class MotionGraphicProofActivity : AppCompatActivity() {
    private lateinit var animationView: LottieAnimationView
    private lateinit var statusView: TextView

    private val openJson = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) loadAnimation(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(18), dp(18), dp(18), dp(18))
            setBackgroundColor(0xFF101010.toInt())
        }
        val title = TextView(this).apply {
            text = "MOTION GRAPHIC • LOTTIE"
            textSize = 17f
            setTextColor(0xFF18D58A.toInt())
            gravity = Gravity.CENTER
        }
        statusView = TextView(this).apply {
            text = "Pilih file Lottie JSON untuk menguji animasi."
            textSize = 12f
            setTextColor(0xFFCCCCCC.toInt())
            gravity = Gravity.CENTER
            setPadding(0, dp(8), 0, dp(10))
        }
        val choose = Button(this).apply {
            text = "PILIH LOTTIE JSON"
            setOnClickListener { openJson.launch(arrayOf("application/json", "text/*", "*/*")) }
        }
        val sample = Button(this).apply {
            text = "COBA ANIMASI CONTOH"
            setOnClickListener {
                animationView.cancelAnimation()
                animationView.setAnimation("motion_graphic_sample.json")
                animationView.repeatCount = LottieDrawable.INFINITE
                animationView.playAnimation()
                statusView.text = "Contoh animasi bawaan sedang diputar."
            }
        }
        animationView = LottieAnimationView(this).apply {
            repeatCount = LottieDrawable.INFINITE
            repeatMode = LottieDrawable.RESTART
            setBackgroundColor(0xFF222222.toInt())
        }
        animationView.addLottieOnCompositionLoadedListener {
            animationView.progress = 0f
            animationView.playAnimation()
            statusView.text = "Lottie berhasil dimuat dan sedang diputar."
        }
        animationView.setFailureListener { error ->
            statusView.text = "Gagal memuat Lottie: ${error.message ?: "format tidak didukung"}"
        }

        root.addView(title, LinearLayout.LayoutParams(-1, dp(42)))
        root.addView(statusView, LinearLayout.LayoutParams(-1, -2))
        root.addView(choose, LinearLayout.LayoutParams(-1, dp(48)))
        root.addView(sample, LinearLayout.LayoutParams(-1, dp(48)))
        root.addView(animationView, LinearLayout.LayoutParams(-1, 0, 1f).apply {
            topMargin = dp(14)
        })
        setContentView(root)
    }

    private fun loadAnimation(uri: Uri) {
        statusView.text = "Memuat: ${uri.lastPathSegment ?: "Lottie JSON"}"
        runCatching {
            val json = contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                ?: error("File tidak dapat dibaca.")
            require(json.trimStart().startsWith("{")) { "File bukan Lottie JSON yang valid." }
            animationView.cancelAnimation()
            animationView.setAnimationFromJson(json, uri.toString())
        }.onFailure { error ->
            animationView.cancelAnimation()
            statusView.text = "Gagal memuat Lottie: ${error.message ?: "format tidak didukung"}"
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
