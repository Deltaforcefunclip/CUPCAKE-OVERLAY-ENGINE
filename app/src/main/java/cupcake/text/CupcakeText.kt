package cupcake.text

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import java.text.BreakIterator
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

object CupcakeText {

    data class ItemDaftar(
        val id: String,
        val nama: String,
        val fase: String? = null
    )

    data class Daftar(
        val masuk: List<ItemDaftar>,
        val keseluruhan: List<ItemDaftar>,
        val keluar: List<ItemDaftar>,
        val opsional: List<ItemDaftar>
    )

    data class StrokeConfig(
        val warna: String = "#ffffff",
        val tebal: Float = 0f
    )

    data class GayaConfig(
        val isi: String = "solid",
        val warna: String = "#ff5d8f",
        val warna2: String = "#ffb000",
        val stroke: StrokeConfig = StrokeConfig(),
        val ukuran: Float = 120f,
        val jarakHuruf: Float = 0f,
        val jarakKata: Float = 0f,
        val jarakBaris: Float = 1.2f,
        val lengkung: Float = 0f
    )

    data class BayanganConfig(
        val x: Float = 10f,
        val y: Float = 10f,
        val opasitas: Float = 100f,
        val buram: Float = 0f,
        val warna: String = "#000000",
        val ukuran: Float = 5f
    )

    data class FaseConfig(
        val preset: String = "none",
        val durasi: Double? = 1.5,
        val per: String = "huruf"
    )

    data class KeseluruhanConfig(
        val preset: String = "none",
        val kecepatan: Double = 1.0,
        val intensitas: Double = 1.0
    )

    data class ClipConfig(
        val teks: String = "Halo CUPCAKE",
        val font: String = "system-ui,sans-serif",
        val durasi: Double = 5.0,
        val masuk: FaseConfig = FaseConfig("none", 1.5, "huruf"),
        val keseluruhan: KeseluruhanConfig = KeseluruhanConfig("none", 1.0, 1.0),
        val keluar: FaseConfig = FaseConfig("none", 1.5, "huruf"),
        val opsional: String = "none",
        val gaya: GayaConfig = GayaConfig(),
        val bayangan: BayanganConfig = BayanganConfig(),
        val typeface: Typeface? = null
    )

    val contoh: ClipConfig = ClipConfig()

    fun durasiBawaan(durasiClip: Double): Double = min(durasiClip * 0.3, 1.5)

    private data class Transform(
        val x: Double = 0.0,
        val y: Double = 0.0,
        val r: Double = 0.0,
        val sx: Double? = null,
        val sy: Double? = null,
        val a: Double? = null,
        val iris: Double = 0.0,
        val glitch: Double = 0.0,
        val gl: Double = 0.0,
        val f: Int = 0,
        val sorot: Boolean = false,
        val p: Double? = null,
        val ef: String? = null,
        val ep: Double = 0.0
    )

    private data class KhususStyle(
        val nama: String,
        val isi: List<String> = listOf("#fff"),
        val glow: String? = null,
        val st: Pair<String, Float>? = null,
        val dalam: Pair<String, Float>? = null,
        val kotak: String? = null,
        val unsur: String? = null,
        val bentuk: String? = null,
        val game: String? = null,
        val fase: String? = null,
        val fnIn: ((Double) -> Transform)? = null,
        val fnMid: ((Double, Int, Int) -> Transform)? = null
    )

    private data class Huruf(
        val c: String,
        var x: Double,
        val w: Double,
        var y: Double,
        val huruf: Int,
        val kata: Int,
        val kalimat: Int,
        var rot: Double = 0.0
    )

    private data class PusatData(
        val n: Int,
        val urut: Map<Int, Int>,
        val c: Map<Int, Pair<Double, Double>>
    )

    private data class SelPeta(val x: Float, val y: Float, val nx: Int, val ny: Int)

    private data class PetaHuruf(
        val bitmap: Bitmap,
        val n: Int,
        val e: Float,
        val sel: List<SelPeta>,
        var warna: Bitmap? = null
    )

    private var W = 1280.0
    private var H = 720.0
    private var K = 1.0
    private var D = 10.0
    private var FONT = "system-ui,sans-serif"
    private var waktu = 0.0

    private var V = mutableMapOf<String, Any>()
    private fun num(key: String): Double = (V[key] as? Number)?.toDouble() ?: 0.0
    private fun str(key: String): String = V[key]?.toString() ?: ""

    private data class Pilihan(
        var `in`: String = "none",
        var mid: String = "none",
        var out: String = "none",
        var opsional: String = "none"
    )
    private var pilih = Pilihan()

    private fun clamp(v: Double): Double = min(1.0, max(0.0, v))
    private fun ease(p: Double): Double {
        val t = 1.0 - p
        return 1.0 - t * t * t
    }
    private fun jelly(p: Double): Double = if (p >= 1.0) 0.0 else exp(-5.0 * p) * cos(14.0 * p)
    private fun acak(a: Double, b: Double = 0.0): Double {
        val v = sin(a * 127.1 + b * 311.7) * 43758.5453
        return v - floor(v)
    }

    private fun parseColor(hex: String): Int {
        val s = hex.trim()
        return when (s.lowercase(Locale.ROOT)) {
            "#fff" -> Color.WHITE
            "#111", "#111111" -> Color.parseColor("#111111")
            else -> try {
                Color.parseColor(s)
            } catch (_: Exception) {
                Color.WHITE
            }
        }
    }

    private fun buatTypeface(font: String): Typeface {
        val lower = font.lowercase(Locale.ROOT)
        val base = when {
            "mono" in lower -> Typeface.MONOSPACE
            "serif" in lower && "sans" !in lower -> Typeface.SERIF
            "cursive" in lower -> Typeface.create(Typeface.SERIF, Typeface.ITALIC)
            else -> Typeface.SANS_SERIF
        }
        return Typeface.create(base, Typeface.BOLD)
    }

    private fun pecah(s: String): List<String> {
        if (Regex("[\\u0590-\\u08ff]").containsMatchIn(s)) {
            return Regex("(\\s+)").split(s).filter { it.isNotEmpty() }
        }
        val bi = BreakIterator.getCharacterInstance(Locale.getDefault())
        bi.setText(s)
        val out = mutableListOf<String>()
        var start = bi.first()
        var end = bi.next()
        while (end != BreakIterator.DONE) {
            out.add(s.substring(start, end))
            start = end
            end = bi.next()
        }
        return out
    }

    private fun naikTurun(arah: Double): (Double, Int, Int, Huruf?) -> Transform = { p, _, _, _ ->
        if (p >= 1.0) Transform()
        else {
            val j = jelly(clamp((p - 0.3) / 0.7))
            Transform(
                y = arah * (1.0 - ease(clamp(p * 2.0))) * 110.0,
                sx = 1.0 + (if (p > 0.3) 0.4 * j else 0.0),
                sy = 1.0 - (if (p > 0.3) 0.4 * j else 0.0),
                a = clamp(p * 4.0)
            )
        }
    }

    private fun efek(ef: String): (Double, Int, Int, Huruf?) -> Transform = { p, _, _, _ ->
        if (p >= 1.0) Transform() else Transform(ef = ef, ep = p, a = if (p > 0.0) 1.0 else 0.0)
    }

    private val MASUK: LinkedHashMap<String, Pair<String, (Double, Int, Int, Huruf?) -> Transform>> =
        linkedMapOf(
            "jelly" to ("Jelly pop" to { p, _, _, _ ->
                val j = jelly(p)
                val s = ease(clamp(p * 3.0))
                Transform(sx = s * (1.0 + 0.35 * j), sy = s * (1.0 - 0.35 * j), a = clamp(p * 5.0))
            }),
            "fade" to ("Fade" to { p, _, _, _ -> Transform(a = p) }),
            "naik" to ("Naik" to { p, _, _, _ -> Transform(y = (1.0 - ease(p)) * 80.0, a = p) }),
            "putar" to ("Putar" to { p, _, _, _ ->
                val e = ease(p)
                Transform(r = (1.0 - e) * -3.0, sx = e, sy = e, a = p)
            }),
            "ketik" to ("Mengetik" to { p, _, _, _ -> Transform(a = if (p > 0.0) 1.0 else 0.0) }),
            "turun" to ("Turun" to { p, _, _, _ -> Transform(y = (ease(p) - 1.0) * 80.0, a = p) }),
            "zoom" to ("Fade Zoom Out" to { p, _, _, _ ->
                val s = 2.0 - ease(p)
                Transform(sx = s, sy = s, a = p)
            }),
            "balik" to ("Balik" to { p, _, _, _ -> Transform(sx = ease(p), a = p) }),
            "glitch" to ("Glitch" to { p, _, _, _ ->
                if (p >= 1.0) Transform()
                else {
                    val f = floor(p * 30.0).toInt()
                    val u = when {
                        p < 0.6 -> 1.0 - p / 0.6
                        p > 0.75 && p < 0.95 -> 0.6
                        else -> 0.0
                    }
                    val r = { n: Int -> acak((f + 1).toDouble(), n.toDouble()) - 0.5 }
                    val a = if (p <= 0.0) 0.0 else if (r(4) + 0.5 < 0.45 * u) 0.15 else 1.0
                    Transform(
                        x = r(1) * 90.0 * u,
                        sx = 1.0 + r(2) * 0.7 * u,
                        iris = r(3) * 200.0 * u,
                        glitch = 26.0 * u,
                        gl = u,
                        f = f,
                        a = a
                    )
                }
            }),
            "zoomin" to ("Fade Zoom In" to { p, _, _, _ ->
                val s = 0.2 + 0.8 * ease(p)
                Transform(sx = s, sy = s, a = p)
            }),
            "kanan" to ("Swipe Kanan" to { p, _, _, _ -> Transform(x = (ease(p) - 1.0) * 260.0, a = p) }),
            "kiri" to ("Swipe Kiri" to { p, _, _, _ -> Transform(x = (1.0 - ease(p)) * 260.0, a = p) }),
            "rapat" to ("Renggang Merapat" to { p, i, n, _ ->
                Transform(x = (i - (n - 1) / 2.0) * 55.0 * (1.0 - ease(p)), a = p)
            }),
            "naikjelly" to ("Naik Jelly" to naikTurun(1.0)),
            "turunjelly" to ("Turun Jelly" to naikTurun(-1.0)),
            "pembuka" to ("Huruf Pembuka" to { p, i, _, h ->
                if (p >= 1.0) Transform()
                else if (i == 0) {
                    val s = ease(clamp(p / 0.3))
                    val tx = (h?.let { W / 2.0 - it.x } ?: 150.0) * (1.0 - ease(clamp((p - 0.45) / 0.4)))
                    Transform(x = tx, sx = s, sy = s, a = if (p > 0.0) 1.0 else 0.0)
                } else {
                    val q = clamp((p - 0.55) / 0.45)
                    Transform(x = (1.0 - ease(q)) * 420.0, a = q)
                }
            }),
            "lipat" to ("Lipat Engsel" to efek("lipat")),
            "cair" to ("Isi Cairan" to efek("cair")),
            "garis" to ("Gambar Garis" to efek("garis")),
            "selang" to ("Atas Bawah" to { p, i, _, _ ->
                Transform(y = (if (i % 2 != 0) 1.0 else -1.0) * (1.0 - ease(p)) * 140.0, a = p)
            }),
            "zoomselang" to ("Zoom Selang" to { p, i, _, _ ->
                val s = if (i % 2 != 0) 1.0 + (1.0 - ease(p)) * 1.6 else ease(p)
                Transform(sx = s, sy = s, a = p)
            }),
            "abjad" to ("Acak Abjad" to efek("abjad")),
            "none" to ("Tanpa Animasi" to { _, _, _, _ -> Transform() })
        )

    private fun bising2(t: Double, i: Int, k: Int): Double =
        acak((floor(t * 22.0) + 1.0), (i * 7 + k).toDouble()) - 0.5

    private val TENGAH: LinkedHashMap<String, Pair<String, (Double, Int, Int) -> Transform>> =
        linkedMapOf(
            "wave" to ("Gelombang" to { t, i, _ -> Transform(y = sin(t * 5.0 - i * 0.6) * 14.0) }),
            "denyut" to ("Denyut" to { t, _, _ ->
                val s = 1.0 + sin(t * 6.0) * 0.07
                Transform(sx = s, sy = s)
            }),
            "kenyal" to ("Kenyal" to { t, i, _ ->
                val w = sin(t * 6.0 - i * 0.7) * 0.14
                Transform(sx = 1.0 + w, sy = 1.0 - w)
            }),
            "goyang" to ("Goyang" to { t, i, _ -> Transform(r = sin(t * 7.0 + i) * 0.12) }),
            "lompat" to ("Lompat" to { t, i, _ -> Transform(y = -abs(sin(t * 5.0 - i * 0.5)) * 20.0) }),
            "kedip" to ("Kedip" to { t, _, _ -> Transform(a = 0.65 + 0.35 * cos(t * 8.0)) }),
            "gempa" to ("Gempa" to { t, i, _ ->
                Transform(x = bising2(t, i, 1) * 26.0, y = bising2(t, i, 2) * 26.0, r = bising2(t, i, 3) * 0.5)
            }),
            "kejang" to ("Kesetrum" to { t, i, _ ->
                if (t % 1.2 < 0.5) {
                    Transform(
                        x = bising2(t * 2.0, i, 4) * 14.0,
                        sx = 1.0 + bising2(t * 2.0, i, 5) * 0.7,
                        sy = 1.0 + bising2(t * 2.0, i, 6) * 0.7,
                        a = if (bising2(t, 0, 7) > 0.2) 0.3 else 1.0
                    )
                } else Transform()
            }),
            "ledak" to ("Ledak Kumpul" to { t, i, _ ->
                val v = sin(clamp((t % 2.0) / 1.2) * PI)
                val s = acak(i.toDouble(), 3.0) * 6.3
                Transform(
                    x = cos(s) * 170.0 * v,
                    y = sin(s) * 150.0 * v,
                    r = (acak(i.toDouble(), 5.0) - 0.5) * 9.0 * v
                )
            }),
            "pusaran" to ("Pusaran" to { t, i, _ ->
                Transform(x = cos(t * 6.0 + i * 0.9) * 24.0, y = sin(t * 6.0 + i * 0.9) * 24.0, r = sin(t * 3.0 + i) * 0.4)
            }),
            "putar3d" to ("Putar 3D" to { t, i, _ -> Transform(sx = abs(cos(t * 3.0 - i * 0.45))) }),
            "detak" to ("Detak Jantung" to { t, _, _ ->
                val u = t % 1.1
                val v = when {
                    u < 0.15 -> sin(u / 0.15 * PI)
                    u > 0.22 && u < 0.37 -> sin((u - 0.22) / 0.15 * PI) * 0.7
                    else -> 0.0
                }
                Transform(sx = 1.0 + 0.35 * v, sy = 1.0 + 0.35 * v)
            }),
            "bendera" to ("Bendera" to { t, i, _ ->
                Transform(
                    y = sin(t * 7.0 - i * 0.55) * 22.0,
                    r = cos(t * 7.0 - i * 0.55) * 0.25,
                    sy = 1.0 + sin(t * 7.0 - i * 0.55) * 0.15
                )
            }),
            "pental" to ("Pental Gila" to { t, i, _ ->
                val u = (t * 1.4 + i * 0.17) % 1.0
                val v = 4.0 * u * (1.0 - u)
                val g = clamp(1.0 - v * 4.0)
                Transform(
                    y = -80.0 * v + g * 14.0,
                    sx = 1.0 + 0.45 * g,
                    sy = 1.0 - 0.4 * g,
                    r = if (i % 3 == 0) u * 6.283 else 0.0
                )
            }),
            "none" to ("Tanpa Animasi" to { _, _, _ -> Transform() })
        )

    private val WARNA_UNSUR = mapOf(
        "debu" to listOf("#f3dfb0", "#b08a52", "#6e5230"),
        "api" to listOf("#fff6a0", "#ff8a00", "#c11500"),
        "kaca" to listOf("#ffffff", "#9fd8ee", "#4a86a8"),
        "es" to listOf("#ffffff", "#a6e4ff", "#2f7fc4"),
        "petir" to listOf("#ffffff", "#bfa8ff", "#5b2fd6"),
        "batu" to listOf("#b9b3aa", "#77716a", "#3d3934")
    )

    private val KHUSUS: LinkedHashMap<String, KhususStyle> = linkedMapOf(
        "none" to KhususStyle("Tanpa Animasi"),
        "neon" to KhususStyle("Neon", isi = listOf("#fff"), glow = "#ff2fa0"),
        "komik" to KhususStyle("Komik", isi = listOf("#ffe23d"), st = "#111" to 10f, dalam = "#ff3355" to 10f),
        "tiga" to KhususStyle("3D", isi = listOf("#fff"), dalam = "#7a4bd1" to 16f),
        "emas" to KhususStyle("Emas", isi = listOf("#fff3b0", "#d99a1e"), st = "#5a3300" to 5f, dalam = "#3a2000" to 6f),
        "blok" to KhususStyle("Blok", isi = listOf("#fff"), kotak = "#ff5d8f"),
        "retro" to KhususStyle("Retro", isi = listOf("#2ec4b6", "#4d96ff"), st = "#fff" to 6f, dalam = "#ff6b4a" to 12f),
        "potong" to KhususStyle(
            nama = "Potong Film",
            isi = listOf("#fff", "#2ec4b6"),
            st = "#111" to 4f,
            fase = "in",
            fnIn = { p -> Transform(iris = (1.0 - ease(p)) * 170.0, a = clamp(p * 3.0)) }
        ),
        "tetes" to KhususStyle(
            nama = "Tetes Krim",
            isi = listOf("#fff0f5", "#ff8fb3"),
            st = "#7a2348" to 5f,
            fase = "in",
            fnIn = { p ->
                if (p < 0.5) {
                    val q = p * 2.0
                    Transform(y = -(1.0 - q * q) * 280.0, sx = 0.65, sy = 1.5, a = if (p > 0.0) 1.0 else 0.0)
                } else {
                    val j = jelly(p * 2.0 - 1.0)
                    Transform(y = j * 24.0, sx = 1.0 + 0.55 * j, sy = 1.0 - 0.45 * j)
                }
            }
        ),
        "himpit" to KhususStyle(
            nama = "Himpit Jelly",
            isi = listOf("#ffb000", "#ff5d8f"),
            st = "#fff" to 4f,
            fase = "mid",
            fnMid = { t, i, n ->
                val k = (floor(t * 2.5).toInt()) % max(1, n)
                val v = sin((t * 2.5 % 1.0) * PI)
                val d = i - k
                if (d != 0) {
                    val absD = abs(d).toDouble()
                    Transform(x = -kotlin.math.sign(d.toDouble()) * 34.0 * v / absD, sx = 1.0 - 0.25 * v / absD)
                } else {
                    Transform(sx = 1.0 - 0.5 * v, sy = 1.0 + 0.45 * v)
                }
            }
        ),
        "sorot" to KhususStyle(
            nama = "Sorot Playhead",
            isi = listOf("#8a63d2", "#4d96ff"),
            fase = "mid",
            fnMid = { t, i, n ->
                val w = clamp(1.0 - abs(i.toDouble() / max(1, n - 1) - (t * 0.6 % 1.3 - 0.15)) * 6.0)
                Transform(y = -34.0 * w, sx = 1.0 + 0.2 * w, sy = 1.0 + 0.2 * w, sorot = w > 0.4)
            }
        ),
        "glitch" to KhususStyle(
            nama = "Glitch Rekaman",
            isi = listOf("#fff"),
            fase = "mid",
            fnMid = { t, i, _ ->
                if (t % 1.4 < 0.3) Transform(glitch = 12.0 * sin(t * 70.0 + i * 3.0), x = 5.0 * sin(t * 90.0 + i))
                else Transform(glitch = 2.0)
            }
        )
    ).apply {
        val unsurList = listOf(
            "debu" to "Debu Pasir", "api" to "Kobaran Api", "kaca" to "Pecahan Kaca",
            "es" to "Bongkah Es", "petir" to "Sambaran Petir", "batu" to "Bongkah Batu"
        )
        for ((k, n) in unsurList) {
            put(k, KhususStyle(n, isi = listOf("#fff"), unsur = k, fase = "in", fnIn = { p -> Transform(p = p, a = if (p > 0.0) 1.0 else 0.0) }))
        }
        val bentukList = listOf(
            "leleh" to "Cokelat Leleh", "balon" to "Balon Gendut", "piksel" to "Piksel Runtuh",
            "duri" to "Monster Duri", "lendir" to "Lendir Goyah", "gunting" to "Guntingan Majalah"
        )
        for ((k, n) in bentukList) {
            put(k, KhususStyle(n, isi = listOf("#fff"), bentuk = k, fase = "in", fnIn = { p -> Transform(p = p, a = if (p > 0.0) 1.0 else 0.0) }))
        }
        val gameList = listOf(
            "voxel" to "Voxel Meledak", "mecha" to "Mecha Rakit", "boss" to "Boss Muncul",
            "laser" to "Laser Arena", "tulang" to "Dungeon Tulang", "portal" to "Portal Warp"
        )
        for ((k, n) in gameList) {
            put(k, KhususStyle(n, isi = listOf("#fff"), game = k, fase = "in", fnIn = { p -> Transform(p = p, a = if (p > 0.0) 1.0 else 0.0) }))
        }
    }

    private val HURUF = mapOf(
        'A' to "04 01 10 21 24,02 22", 'B' to "00 04 14 23 12 02,12 21 10 00",
        'C' to "21 10 01 03 14 23", 'D' to "00 04 14 23 21 10 00",
        'E' to "20 00 04 24,02 12", 'F' to "20 00 04,02 12",
        'G' to "21 10 01 03 14 23 22 12", 'H' to "00 04,20 24,02 22",
        'I' to "00 20,10 14,04 24", 'J' to "20 23 14 03",
        'K' to "00 04,20 02 24", 'L' to "00 04 24",
        'M' to "04 00 12 20 24", 'N' to "04 00 24 20",
        'O' to "10 21 23 14 03 01 10", 'P' to "04 00 10 21 12 02",
        'Q' to "10 21 23 14 03 01 10,13 24", 'R' to "04 00 10 21 12 02,12 24",
        'S' to "21 10 01 12 23 14 03", 'T' to "00 20,10 14",
        'U' to "00 03 14 23 20", 'V' to "00 14 20",
        'W' to "00 04 12 24 20", 'X' to "00 24,20 04",
        'Y' to "00 12 20,12 14", 'Z' to "00 20 04 24",
        '0' to "00 20 24 04 00,03 21", '1' to "01 10 14,04 24",
        '2' to "01 10 21 04 24", '3' to "00 20 12 23 14 03",
        '4' to "14 10 02 22", '5' to "20 00 02 12 23 14 04",
        '6' to "20 01 03 14 23 12 02", '7' to "00 20 14",
        '8' to "12 01 10 21 12 23 14 03 12", '9' to "22 02 01 10 21 23 04",
        '!' to "10 12,14 14", '?' to "01 10 21 12 13,14 14",
        '.' to "14 14", ',' to "13 04"
    )

    private val cetakan = HashMap<String, Bitmap>()
    private val petaHuruf = HashMap<String, PetaHuruf>()

    private var bantuBitmap: Bitmap? = null
    private var bantuCanvas: Canvas? = null

    private fun codePoint(s: String): Int = s.codePointAt(0)

    private fun sprite(k: String, c: String, size: Float): Bitmap {
        val id = "$FONT$k$c${size.roundToInt()}"
        cetakan[id]?.let { return it }
        if (cetakan.size > 300) cetakan.clear()
        val dim = max(1, (size * 1.5).toInt())
        val v = Bitmap.createBitmap(dim, dim, Bitmap.Config.ARGB_8888)
        val g = Canvas(v)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = buatTypeface(FONT)
            textSize = size
            textAlign = Paint.Align.CENTER
        }
        val fm = paint.fontMetrics
        val baseY = dim / 2f - (fm.ascent + fm.descent) / 2f
        val (a, b, d) = WARNA_UNSUR[k] ?: listOf("#fff", "#fff", "#000")
        paint.shader = LinearGradient(0f, dim * 0.2f, 0f, dim * 0.8f, parseColor(a), parseColor(d), Shader.TileMode.CLAMP)
        g.drawText(c, dim / 2f, baseY, paint)
        paint.shader = null

        val cp = codePoint(c).toDouble()
        val r = { n: Int -> acak(cp, n.toDouble()) }
        val overlayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
        }
        if (k == "debu" || k == "batu") {
            val count = if (k == "batu") 260 else 700
            for (i in 0 until count) {
                overlayPaint.color = if (r(i) < 0.5) Color.argb(76, 0, 0, 0) else Color.argb(76, 255, 255, 255)
                val sz = (r(i + 900) * size * (if (k == "batu") 0.04 else 0.015) + 1.0).toFloat()
                val px = (r(i + 1) * dim).toFloat()
                val py = (r(i + 2000) * dim).toFloat()
                g.drawRect(px, py, px + sz, py + sz, overlayPaint)
            }
        }
        if (k == "batu" || k == "es" || k == "kaca") {
            overlayPaint.style = Paint.Style.STROKE
            overlayPaint.strokeWidth = max(1f, size * 0.015f)
            for (i in 0 until 9) {
                overlayPaint.color = if (k == "batu") Color.argb(166, 20, 15, 10) else Color.argb(204, 255, 255, 255)
                var px = (r(i) * dim).toFloat()
                var py = (r(i + 20) * dim).toFloat()
                val path = Path().apply { moveTo(px, py) }
                for (j in 0 until 3) {
                    px += ((r(i * 7 + j) - 0.5) * size * 0.4).toFloat()
                    py += ((r(i * 11 + j) - 0.5) * size * 0.4).toFloat()
                    path.lineTo(px, py)
                }
                g.drawPath(path, overlayPaint)
            }
            overlayPaint.style = Paint.Style.FILL
        }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = buatTypeface(FONT)
            textSize = size
            textAlign = Paint.Align.CENTER
            style = Paint.Style.STROKE
            strokeWidth = size * 0.07f
            strokeJoin = Paint.Join.ROUND
            color = parseColor(d)
            xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OVER)
        }
        g.drawText(c, dim / 2f, baseY, strokePaint)
        cetakan[id] = v
        return v
    }

    private fun unsur(g: Canvas, k: String, h: Huruf, size: Float, p: Double) {
        val v = sprite(k, h.c, size)
        val bw = v.width.toFloat()
        val bh = v.height.toFloat()
        val x0 = (h.x - bw / 2.0).toFloat()
        val y0 = (h.y - bh / 2.0).toFloat()
        val u = 1.0 - ease(p)
        val benih = (codePoint(h.c) + h.x.roundToInt()).toDouble()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        when (k) {
            "debu" -> {
                if (p >= 1.0) g.drawBitmap(v, x0, y0, paint)
                else {
                    val n = 14
                    val cw = bw / n
                    val ch = bh / n
                    for (i in 0 until n * n) {
                        val a = i % n
                        val b = i / n
                        val q = clamp(p * 1.6 - acak(benih, i.toDouble()) * 0.6)
                        val r = 1.0 - ease(q)
                        val src = android.graphics.Rect((a * cw).toInt(), (b * ch).toInt(), ((a + 1) * cw).toInt(), ((b + 1) * ch).toInt())
                        val scale = if (q < 1.0) 0.6f else 1f
                        val dst = RectF(
                            x0 + a * cw - (r * size * (1.0 + acak(i.toDouble(), 3.0) * 2.0)).toFloat(),
                            y0 + b * ch + (r * (acak(i.toDouble(), 7.0) - 0.5) * size * 1.6).toFloat(),
                            0f, 0f
                        ).apply { right = left + cw * scale; bottom = top + ch * scale }
                        g.drawBitmap(v, src, dst, paint)
                    }
                }
            }
            "kaca", "es", "batu" -> {
                if (p >= 1.0) g.drawBitmap(v, x0, y0, paint)
                else {
                    val n = 3
                    val cw = bw / n
                    val ch = bh / n
                    fun titik(a: Int, b: Int): Pair<Float, Float> {
                        val ox = if (a % n != 0) ((acak(a.toDouble(), b + benih) - 0.5) * cw * 0.6).toFloat() else 0f
                        val oy = if (b % n != 0) ((acak(b + 9.0, a + benih) - 0.5) * ch * 0.6).toFloat() else 0f
                        return (x0 + a * cw + ox) to (y0 + b * ch + oy)
                    }
                    for (i in 0 until n * n * 2) {
                        val a = (i ushr 1) % n
                        val b = (i ushr 1) / n
                        val t = if (i % 2 != 0) listOf(titik(a + 1, b), titik(a + 1, b + 1), titik(a, b + 1))
                        else listOf(titik(a, b), titik(a + 1, b), titik(a, b + 1))
                        val cx = (t[0].first + t[1].first + t[2].first) / 3f
                        val cy = (t[0].second + t[1].second + t[2].second) / 3f
                        var dx = 0.0
                        var dy = 0.0
                        var rot = 0.0
                        when (k) {
                            "kaca" -> {
                                dx = (cx - h.x) * u * 5.0
                                dy = (cy - h.y) * u * 5.0
                                rot = (acak(i.toDouble(), benih) - 0.5) * 7.0 * u
                            }
                            "es" -> {
                                dx = (if (acak(i.toDouble(), 1.0) < 0.5) -1.0 else 1.0) * u * size * 1.5
                                dy = (cy - h.y) * u * 2.0
                                rot = (acak(i.toDouble(), 2.0) - 0.5) * u
                            }
                            else -> {
                                val q = clamp(p * 1.7 - (2 - b) * 0.3 - acak(i.toDouble(), 4.0) * 0.1)
                                dy = -(1.0 - q * q) * size * 4.0
                                rot = (acak(i.toDouble(), 5.0) - 0.5) * (1.0 - q) * 3.0
                            }
                        }
                        g.save()
                        g.translate((cx + dx).toFloat(), (cy + dy).toFloat())
                        g.rotate(Math.toDegrees(rot).toFloat())
                        g.translate(-cx, -cy)
                        val tri = Path().apply {
                            moveTo(t[0].first, t[0].second)
                            lineTo(t[1].first, t[1].second)
                            lineTo(t[2].first, t[2].second)
                            close()
                        }
                        g.clipPath(tri)
                        g.drawBitmap(v, x0, y0, paint)
                        g.restore()
                    }
                }
                if (k != "batu") {
                    val kil = (waktu * 0.8 + h.x / 1500.0) % 1.6
                    if (p >= 1.0 && kil < 0.15) {
                        paint.color = Color.WHITE
                        val kx = (h.x - size * 0.2).toFloat()
                        val ky = (h.y - size * 0.4 + kil * size * 4.0).toFloat()
                        val ks = size * 0.05f
                        g.drawRect(kx, ky, kx + ks, ky + ks, paint)
                    }
                }
            }
            "api" -> {
                val topClip = (h.y + size * 0.55 - ease(p) * size * 1.2).toFloat()
                g.save()
                g.clipRect(x0, topClip, x0 + bw, y0 + bh * 2f)
                paint.maskFilter = BlurMaskFilter(max(1f, size * 0.25f), BlurMaskFilter.Blur.OUTER)
                g.drawBitmap(v, x0, y0, paint)
                paint.maskFilter = null
                g.restore()
                for (i in 0 until 14) {
                    val f = (waktu * 1.6 + acak(i.toDouble(), benih)) % 1.0
                    val px = (h.x + (acak(i.toDouble(), benih + 1.0) - 0.5) * h.w * 0.9 + sin(waktu * 9.0 + i) * size * 0.04).toFloat()
                    val py = ((if (p < 1.0) topClip.toDouble() else h.y - size * 0.3) - f * size * 0.55).toFloat()
                    val r = ((1.0 - f) * size * 0.07).toFloat()
                    paint.color = when {
                        f < 0.3 -> Color.parseColor("#ffe066")
                        f < 0.65 -> Color.parseColor("#ff8a00")
                        else -> Color.argb(153, 200, 30, 0)
                    }
                    val flame = Path().apply {
                        moveTo(px, py - r * 2.4f)
                        quadTo(px + r * 1.6f, py, px, py + r)
                        quadTo(px - r * 1.6f, py, px, py - r * 2.4f)
                        close()
                    }
                    g.drawPath(flame, paint)
                }
            }
            else -> {
                // petir
                fun kilat(n: Int, x1: Double, y1: Double, x2: Double, y2: Double) {
                    val path = Path().apply { moveTo(x1.toFloat(), y1.toFloat()) }
                    for (i in 1..7) {
                        val f = i / 7.0
                        val ox = if (i < 7) (acak((i + n).toDouble(), benih) - 0.5) * size * 0.4 else 0.0
                        path.lineTo((x1 + (x2 - x1) * f + ox).toFloat(), (y1 + (y2 - y1) * f).toFloat())
                    }
                    val lp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.STROKE
                        color = Color.parseColor("#e9e0ff")
                        strokeWidth = size * 0.04f
                        maskFilter = BlurMaskFilter(max(1f, size * 0.25f), BlurMaskFilter.Blur.NORMAL)
                    }
                    g.drawPath(path, lp)
                }
                g.save()
                if (p > 0.25) {
                    val alpha = if (p < 0.6 && ((p * 30.0).toInt() % 2 != 0)) 0.45f else 1f
                    paint.alpha = (alpha * 255).toInt()
                    g.drawBitmap(v, x0, y0, paint)
                }
                if (p < 0.55) kilat((p * 16.0).toInt(), h.x + (acak(benih, 2.0) - 0.5) * size, h.y - size * 3.0, h.x, h.y)
                else if (p >= 1.0 && (waktu * 1.3 + acak(benih, 8.0)) % 1.0 < 0.12) {
                    kilat((waktu * 20.0).toInt(), h.x - h.w * 0.4, h.y - size * 0.4, h.x + h.w * 0.4, h.y + size * 0.4)
                }
                g.restore()
            }
        }
    }

    private fun peta(c: String, size: Float): PetaHuruf {
        val id = "$FONT$c${size.roundToInt()}"
        petaHuruf[id]?.let { return it }
        if (petaHuruf.size > 300) petaHuruf.clear()
        val n = max(1, (size * 1.5).toInt())
        val cv = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888)
        val g = Canvas(cv)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = buatTypeface(FONT)
            textSize = size
            textAlign = Paint.Align.CENTER
            color = Color.WHITE
        }
        val fm = paint.fontMetrics
        g.drawText(c, n / 2f, n / 2f - (fm.ascent + fm.descent) / 2f, paint)
        val pixels = IntArray(n * n)
        cv.getPixels(pixels, 0, n, 0, 0, n, n)
        val e = max(2f, size / 14f)
        fun isi(x: Float, y: Float): Boolean {
            val xi = x.roundToInt().coerceIn(0, n - 1)
            val yi = y.roundToInt().coerceIn(0, n - 1)
            return Color.alpha(pixels[yi * n + xi]) > 100
        }
        val sel = mutableListOf<SelPeta>()
        var y = e / 2f
        while (y < n - 1f) {
            var x = e / 2f
            while (x < n - 1f) {
                if (isi(x, y)) {
                    var nx = 0
                    var ny = 0
                    for ((a, b) in listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)) {
                        if (!isi(x + a * e, y + b * e)) {
                            nx += a
                            ny += b
                        }
                    }
                    sel.add(SelPeta(x - n / 2f, y - n / 2f, nx, ny))
                }
                x += e
            }
            y += e
        }
        val res = PetaHuruf(cv, n, e, sel)
        petaHuruf[id] = res
        return res
    }

    private fun bentuk(g: Canvas, k: String, h: Huruf, size: Float, p: Double) {
        val m = peta(h.c, size)
        val n = m.n.toFloat()
        val e = m.e
        val u = 1.0 - ease(p)
        val seed = (codePoint(h.c) + h.x.roundToInt()).toDouble()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = buatTypeface(FONT)
            textSize = size
            textAlign = Paint.Align.CENTER
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
        }
        val fm = paint.fontMetrics
        val baseOffset = -(fm.ascent + fm.descent) / 2f

        fun teks(warna: String, tebal: Float, dx: Float = 0f, dy: Float = 0f) {
            val c = parseColor(warna)
            if (tebal > 0f) {
                paint.style = Paint.Style.STROKE
                paint.color = c
                paint.strokeWidth = tebal
                g.drawText(h.c, dx, baseOffset + dy, paint)
            }
            paint.style = Paint.Style.FILL
            paint.color = c
            g.drawText(h.c, dx, baseOffset + dy, paint)
        }

        g.save()
        g.translate(h.x.toFloat(), h.y.toFloat())
        when (k) {
            "leleh" -> {
                val lp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#6b3a1e")
                    strokeWidth = size * 0.09f
                    strokeCap = Paint.Cap.ROUND
                }
                m.sel.filter { it.ny > 0 }.forEachIndexed { i, q ->
                    if (i % 3 != 0) return@forEachIndexed
                    val len = (size * (0.08 + acak(i.toDouble(), seed) * 0.4) * clamp(p * 1.6 - 0.5) * (1.0 + 0.12 * sin(waktu * 2.0 + i))).toFloat()
                    g.drawLine(q.x, q.y, q.x, q.y + len, lp)
                }
                g.save()
                g.clipRect(-n, -n / 2f, n * 2f, (-n / 2f + n * ease(clamp(p * 1.4))).toFloat())
                teks("#6b3a1e", size * 0.12f)
                teks("#a5663a", 0f, -size * 0.02f, -size * 0.025f)
                g.restore()
            }
            "balon" -> {
                val j = (1.0 - jelly(p)).toFloat()
                g.translate(0f, (u * size * 2.0).toFloat())
                g.scale(j, j)
                g.rotate(Math.toDegrees(sin(waktu * 2.0 + seed) * 0.06).toFloat())
                teks("#c2185b", size * 0.24f)
                teks("#ff5d9e", size * 0.16f)
                teks("#ff8fc0", size * 0.04f, -size * 0.02f, -size * 0.03f)
                paint.style = Paint.Style.FILL
                paint.color = Color.argb(217, 255, 255, 255)
                m.sel.filter { it.nx < 0 && it.y < 0f }.forEachIndexed { i, q ->
                    if (i % 2 == 0) g.drawCircle(q.x + e * 0.5f, q.y, e * 0.4f, paint)
                }
            }
            "piksel" -> {
                val pal = listOf("#00e5ff", "#ffe23d", "#ff5d8f", "#7cff6b")
                paint.style = Paint.Style.FILL
                m.sel.forEachIndexed { i, q ->
                    val t = clamp(p * 1.8 - (0.5 - q.y / n) * 0.7 - acak(i.toDouble(), seed) * 0.1)
                    if (t <= 0.0) return@forEachIndexed
                    paint.color = parseColor(pal[(acak(seed, 0.0) * 4.0).toInt().coerceIn(0, 3)])
                    val y = q.y - ((1.0 - t * t) * size * 3.0).toFloat()
                    g.drawRect(q.x - e / 2f, y - e / 2f, q.x - e / 2f + e * 0.86f, y - e / 2f + e * 0.86f, paint)
                }
            }
            "duri" -> {
                val tumbuh = clamp(p * 2.0 - 0.8).toFloat()
                paint.style = Paint.Style.FILL
                paint.color = Color.parseColor("#7cff6b")
                m.sel.forEachIndexed { i, q ->
                    if ((q.nx == 0 && q.ny == 0) || i % 2 != 0) return@forEachIndexed
                    val mag = hypot(q.nx.toDouble(), q.ny.toDouble()).toFloat()
                    val ax = q.nx / mag
                    val ay = q.ny / mag
                    val len = (size * (0.1 + acak(i.toDouble(), seed) * 0.12) * tumbuh * (1.0 + 0.2 * sin(waktu * 8.0 + i))).toFloat()
                    val spike = Path().apply {
                        moveTo(q.x - ay * e, q.y + ax * e)
                        lineTo(q.x + ax * len, q.y + ay * len)
                        lineTo(q.x + ay * e, q.y - ax * e)
                        close()
                    }
                    g.drawPath(spike, paint)
                }
                paint.alpha = (clamp(p * 2.0) * 255).toInt()
                teks("#1f7a35", size * 0.08f)
                teks("#2fbf57", 0f)
                paint.color = Color.WHITE
                g.drawCircle(0f, -size * 0.08f, size * 0.1f * tumbuh, paint)
                paint.color = Color.parseColor("#111111")
                g.drawCircle((sin(waktu * 2.0 + seed) * size * 0.035).toFloat(), -size * 0.08f, size * 0.045f * tumbuh, paint)
            }
            "lendir" -> {
                val count = 18
                val slice = n / count
                if (m.warna == null) {
                    val wc = Bitmap.createBitmap(m.n, m.n, Bitmap.Config.ARGB_8888)
                    val q = Canvas(wc)
                    q.drawBitmap(m.bitmap, 0f, 0f, null)
                    val wp = Paint().apply {
                        xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
                        shader = LinearGradient(0f, n * 0.2f, 0f, n * 0.8f, Color.parseColor("#d4ff3d"), Color.parseColor("#00b894"), Shader.TileMode.CLAMP)
                    }
                    q.drawRect(0f, 0f, n, n, wp)
                    m.warna = wc
                }
                val wb = m.warna!!
                for (i in 0 until count) {
                    val dx = (sin(i * 0.7 + waktu * 5.0 + seed) * size * (0.035 + u * 0.8)).toFloat()
                    val src = android.graphics.Rect(0, (i * slice).toInt(), m.n, ((i + 1) * slice).toInt())
                    val dst = RectF(
                        -n / 2f + dx,
                        (-n / 2f + i * slice * (1.0 + u * 1.5)).toFloat(),
                        n / 2f + dx,
                        (-n / 2f + (i + 1) * slice * (1.0 + u * 1.5) + 1f).toFloat()
                    )
                    g.drawBitmap(wb, src, dst, null)
                }
            }
            else -> {
                // gunting
                val z = (1.0 + u * 3.0).toFloat()
                g.scale(z, z)
                g.rotate(Math.toDegrees((acak(seed, 0.0) - 0.5) * 0.3 + u * 2.0).toFloat())
                val bw = (h.w * 0.96).toFloat()
                val bh = size * 1.15f
                val kertas = listOf("#f4ecd8", "#ffd23f", "#ef476f", "#111111", "#4cc9f0")
                val idx = (acak(seed, 3.0) * 5.0).toInt().coerceIn(0, 4)
                paint.style = Paint.Style.FILL
                paint.color = parseColor(kertas[idx])
                val pts = listOf(-1f to -1f, 0f to -1.08f, 1f to -0.96f, 0.94f to 0f, 1.04f to 1f, 0f to 0.93f, -1f to 1.05f, -0.93f to 0f)
                val poly = Path().apply {
                    pts.forEachIndexed { j, (a, b) ->
                        val px = a * bw / 2f + ((acak(j.toDouble(), seed) - 0.5) * size * 0.08).toFloat()
                        val py = b * bh / 2f
                        if (j == 0) moveTo(px, py) else lineTo(px, py)
                    }
                    close()
                }
                g.drawPath(poly, paint)
                val fonts = listOf(Typeface.SERIF, Typeface.MONOSPACE, Typeface.SANS_SERIF, Typeface.create(Typeface.SERIF, Typeface.ITALIC))
                paint.typeface = Typeface.create(fonts[(acak(seed, 9.0) * 4.0).toInt().coerceIn(0, 3)], Typeface.BOLD)
                paint.textSize = size * 0.82f
                paint.color = if (idx == 3 || idx == 2) Color.WHITE else Color.parseColor("#111111")
                val fm2 = paint.fontMetrics
                g.drawText(h.c, 0f, -(fm2.ascent + fm2.descent) / 2f, paint)
            }
        }
        g.restore()
    }

    private fun rusuk(c: String, w: Double, h: Double): List<FloatArray>? {
        val key = c.uppercase(Locale.ROOT).firstOrNull() ?: return null
        val r = HURUF[key] ?: return null
        val seg = mutableListOf<FloatArray>()
        for (jalur in r.split(",")) {
            val pts = jalur.split(" ").map { v ->
                val gx = (v[0] - '0') - 1.0
                val gy = (v[1] - '0') - 2.0
                (gx * w / 2.0).toFloat() to (gy * h / 4.0).toFloat()
            }
            for (i in 1 until pts.size) {
                seg.add(floatArrayOf(pts[i - 1].first, pts[i - 1].second, pts[i].first, pts[i].second))
            }
        }
        return seg
    }

    private fun game(g: Canvas, k: String, h: Huruf, size: Float, p: Double) {
        val w = min(h.w * 0.72, size * 0.62)
        val bh = size * 0.92
        val seed = (codePoint(h.c) + h.x.roundToInt()).toDouble()
        val seg = rusuk(h.c, w, bh)
        val tSize = size * 0.15
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        g.save()
        g.translate(h.x.toFloat(), h.y.toFloat())
        if (seg == null) {
            paint.color = Color.WHITE
            paint.textSize = size
            paint.textAlign = Paint.Align.CENTER
            g.drawText(h.c, 0f, 0f, paint)
            g.restore()
            return
        }

        fun garis(a: Float, b: Float, c: Float, d: Float, lw: Float, warna: String) {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = lw
            paint.color = parseColor(warna)
            g.drawLine(a, b, c, d, paint)
        }
        fun bidang(warna: String, vararg pts: Pair<Float, Float>) {
            paint.style = Paint.Style.FILL
            paint.color = parseColor(warna)
            val path = Path().apply {
                pts.forEachIndexed { idx, (a, b) -> if (idx == 0) moveTo(a, b) else lineTo(a, b) }
                close()
            }
            g.drawPath(path, paint)
        }
        fun bulat(a: Float, b: Float, r: Float, warna: String) {
            paint.style = Paint.Style.FILL
            paint.color = parseColor(warna)
            g.drawCircle(a, b, max(0f, r), paint)
        }
        fun cincin(t: Double, warna: String) {
            if (t > 0.0 && t < 1.0) {
                val rp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    color = parseColor(warna)
                    alpha = ((1.0 - t) * 255).toInt()
                    strokeWidth = (size * 0.08 * (1.0 - t) + 1.0).toFloat()
                }
                val oval = RectF(
                    (-size * 1.3 * t).toFloat(),
                    (bh / 2.0 - size * 0.3 * t).toFloat(),
                    (size * 1.3 * t).toFloat(),
                    (bh / 2.0 + size * 0.3 * t).toFloat()
                )
                g.drawOval(oval, rp)
            }
        }

        when (k) {
            "voxel" -> {
                val e = size * 0.13
                val titik = LinkedHashMap<String, DoubleArray>()
                for (s in seg) {
                    val (a, b, c, d) = s
                    val n = max(1, kotlin.math.ceil(hypot((c - a).toDouble(), (d - b).toDouble()) / e).toInt())
                    for (i in 0..n) {
                        val x = kotlin.math.round((a + (c - a) * i / n) / e) * e
                        val y = kotlin.math.round((b + (d - b) * i / n) / e) * e
                        titik["${x}_${y}"] = doubleArrayOf(x, y)
                    }
                }
                titik.values.sortedWith(compareByDescending<DoubleArray> { it[1] }.thenBy { it[0] }).forEachIndexed { i, xy ->
                    val (x, y) = xy
                    val q = clamp(p * 1.5 - acak(i.toDouble(), seed) * 0.5)
                    val r = 1.0 - ease(q)
                    val s0 = acak(seed, i.toDouble()) * 6.3 + r * 9.0
                    val j = r * size * (2.0 + acak(i.toDouble(), 2.0) * 3.0)
                    val xv = x + cos(s0) * j
                    val yv = y + sin(s0) * j
                    val z = e * (1.0 + r * 2.0)
                    val d = z * 0.35
                    bidang("#5be04a", (xv - z / 2).toFloat() to (yv - z / 2).toFloat(), (xv - z / 2 + d).toFloat() to (yv - z / 2 - d).toFloat(), (xv + z / 2 + d).toFloat() to (yv - z / 2 - d).toFloat(), (xv + z / 2).toFloat() to (yv - z / 2).toFloat())
                    bidang("#1c6b25", (xv + z / 2).toFloat() to (yv - z / 2).toFloat(), (xv + z / 2 + d).toFloat() to (yv - z / 2 - d).toFloat(), (xv + z / 2 + d).toFloat() to (yv + z / 2 - d).toFloat(), (xv + z / 2).toFloat() to (yv + z / 2).toFloat())
                    paint.style = Paint.Style.FILL
                    paint.color = if (acak(i.toDouble(), seed + 4.0) < 0.5) Color.parseColor("#9a6236") else Color.parseColor("#80502b")
                    g.drawRect((xv - z / 2).toFloat(), (yv - z / 2).toFloat(), (xv + z / 2 + 0.5).toFloat(), (yv + z / 2 + 0.5).toFloat(), paint)
                    paint.color = Color.parseColor("#3fae36")
                    g.drawRect((xv - z / 2).toFloat(), (yv - z / 2).toFloat(), (xv + z / 2 + 0.5).toFloat(), (yv - z / 2 + z * 0.3).toFloat(), paint)
                }
            }
            "mecha" -> {
                seg.forEachIndexed { i, s ->
                    val (a, b, c, d) = s
                    val q = clamp(p * 1.6 - i * 0.12)
                    val r = 1.0 - ease(q)
                    val sd = acak(i.toDouble(), seed) * 6.3
                    val len = hypot((c - a).toDouble(), (d - b).toDouble()) / 2.0
                    val t = tSize * 0.8
                    g.save()
                    g.translate(((a + c) / 2.0 + cos(sd) * r * size * 4.0).toFloat(), ((b + d) / 2.0 + sin(sd) * r * size * 4.0).toFloat())
                    g.rotate(Math.toDegrees(kotlin.math.atan2((d - b).toDouble(), (c - a).toDouble()) + r * 8.0).toFloat())
                    bidang("#10202e", (-len - t).toFloat() to 0f, (-len).toFloat() to (-t).toFloat(), len.toFloat() to (-t).toFloat(), (len + t).toFloat() to 0f, len.toFloat() to t.toFloat(), (-len).toFloat() to t.toFloat())
                    bidang(if (i % 2 != 0) "#ff9f1c" else "#dfe8f0", (-len - t * 0.5).toFloat() to 0f, (-len).toFloat() to (-t * 0.65).toFloat(), len.toFloat() to (-t * 0.65).toFloat(), (len + t * 0.5).toFloat() to 0f, len.toFloat() to (t * 0.2).toFloat(), (-len).toFloat() to (t * 0.2).toFloat())
                    garis((-len * 0.6).toFloat(), (t * 0.55).toFloat(), (len * 0.6).toFloat(), (t * 0.55).toFloat(), (t * 0.3).toFloat(), "#00f0ff")
                    bulat((-len).toFloat(), 0f, (t * 0.3).toFloat(), "#10202e")
                    bulat(len.toFloat(), 0f, (t * 0.3).toFloat(), "#10202e")
                    g.restore()
                    if (q > 0.9 && p < 1.0) {
                        for (j in 0 until 6) {
                            val s0 = acak(j.toDouble(), i + seed) * 6.3
                            garis(c, d, (c + cos(s0) * size * 0.3).toFloat(), (d + sin(s0) * size * 0.3).toFloat(), 2f, "#ffe23d")
                        }
                    }
                }
            }
            "boss" -> {
                val q = clamp(p / 0.55)
                val z = (1.0 + (1.0 - q * q * q) * 7.0).toFloat()
                val getar = if (p > 0.55 && p < 1.0) (1.0 - p) * size * 0.35 else 0.0
                cincin((p - 0.55) / 0.45, "#ff2a2a")
                g.translate((sin(p * 190.0) * getar).toFloat(), (cos(p * 150.0) * getar).toFloat())
                g.scale(z, z)
                g.rotate(Math.toDegrees((1.0 - q) * (acak(seed, 0.0) - 0.5) * 3.0).toFloat())
                paint.maskFilter = BlurMaskFilter(max(1f, (size * (0.2 + 0.1 * sin(waktu * 9.0))).toFloat()), BlurMaskFilter.Blur.NORMAL)
                for ((lw, warna) in listOf(tSize * 1.25 to "#ff2a3c", tSize * 0.8 to "#14070a")) {
                    for (s in seg) {
                        val (a, b, c, d) = s
                        val len = hypot((c - a).toDouble(), (d - b).toDouble()).takeIf { it > 0.0 } ?: 1.0
                        val ux = (c - a) / len
                        val uy = (d - b) / len
                        val m = lw / 2.0
                        val t = lw * 1.5
                        bidang(
                            warna,
                            (a - ux * t).toFloat() to (b - uy * t).toFloat(),
                            (a - uy * m).toFloat() to (b + ux * m).toFloat(),
                            (c - uy * m * 1.6).toFloat() to (d + ux * m * 1.6).toFloat(),
                            (c + ux * t).toFloat() to (d + uy * t).toFloat(),
                            (c + uy * m).toFloat() to (d - ux * m).toFloat()
                        )
                    }
                }
                paint.maskFilter = null
                bulat((-w * 0.14).toFloat(), (-bh * 0.12).toFloat(), (size * 0.035).toFloat(), "#ffe23d")
                bulat((w * 0.14).toFloat(), (-bh * 0.12).toFloat(), (size * 0.035).toFloat(), "#ffe23d")
            }
            "laser" -> {
                val tot = seg.size
                val maju = clamp(p * 1.15) * tot
                paint.maskFilter = BlurMaskFilter(max(1f, size * 0.3f), BlurMaskFilter.Blur.NORMAL)
                seg.forEachIndexed { i, s ->
                    val f = clamp(maju - i)
                    if (f <= 0.0) return@forEachIndexed
                    val (a, b, c, d) = s
                    val x = (a + (c - a) * f).toFloat()
                    val y = (b + (d - b) * f).toFloat()
                    garis((a - size * 0.06).toFloat(), b, x - (size * 0.06).toFloat(), y, (tSize * 0.35).toFloat(), "#ff2fd0")
                    garis(a, b, x, y, (tSize * 0.55).toFloat(), "#00f0ff")
                    garis(a, b, x, y, (tSize * 0.18).toFloat(), "#fff")
                    if (f < 1.0) {
                        garis(x, y, (x + (acak(i.toDouble(), seed) - 0.5) * size * 3.0).toFloat(), (-size * 4f), (size * 0.03f), "#ff2fd0")
                        bulat(x, y, (size * 0.09f), "#fff")
                    }
                }
                paint.maskFilter = null
                if (p >= 1.0 && (waktu + acak(seed, 0.0)) % 1.1 < 0.08) {
                    for (i in -2..2) garis((-w).toFloat(), (i * bh / 6.0).toFloat(), w.toFloat(), (i * bh / 6.0).toFloat(), 2f, "#00f0ff")
                }
            }
            "tulang" -> {
                cincin(p, "#8f7a5a")
                seg.forEachIndexed { i, s ->
                    val (a, b, c, d) = s
                    val q = clamp(p * 1.5 - (1.0 - (b + d) / bh) * 0.25 - i * 0.04)
                    val r = 1.0 - ease(q)
                    val naik = sin(q * PI) * size * (0.4 + acak(i.toDouble(), seed) * 0.8)
                    val mx = (a + c) / 2.0
                    val my = (b + d) / 2.0
                    g.save()
                    g.translate((mx + (acak(i.toDouble(), 3.0) - 0.5) * r * size * 2.0).toFloat(), (my + r * (bh / 2.0 - my + size * 0.3) - naik).toFloat())
                    g.rotate(Math.toDegrees(r * (acak(i.toDouble(), 5.0) - 0.5) * 14.0 + sin(waktu * 7.0 + i + seed) * 0.03).toFloat())
                    val x = (c - a) / 2.0
                    val y = (d - b) / 2.0
                    val len = hypot(x, y).takeIf { it > 0.0 } ?: 1.0
                    val ox = -y / len * tSize * 0.32
                    val oy = x / len * tSize * 0.32
                    for ((lw, warna) in listOf(5.0 to "#3a2c1c", 0.0 to "#f3e9cf")) {
                        garis((-x).toFloat(), (-y).toFloat(), x.toFloat(), y.toFloat(), (tSize * 0.5 + lw).toFloat(), warna)
                        for (m in listOf(-1.0, 1.0)) for (n in listOf(-1.0, 1.0)) {
                            bulat((m * x + n * ox).toFloat(), (m * y + n * oy).toFloat(), (tSize * 0.34 + lw / 2.0).toFloat(), warna)
                        }
                    }
                    g.restore()
                }
            }
            else -> {
                // portal
                val r = 1.0 - ease(p)
                val sudut = r * 11.0 + seed
                val z = ease(p).toFloat()
                if (p < 1.0) {
                    val rp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.STROKE
                        strokeWidth = size * 0.05f
                        alpha = ((1.0 - p) * 0.9 * 255).toInt()
                    }
                    for (i in 0 until 4) {
                        rp.color = parseColor(if (i % 2 == 0) "#b14dff" else "#00f0ff")
                        val oval = RectF(
                            (-size * (0.2 + i * 0.17)).toFloat(),
                            (-size * (0.32 + i * 0.2)).toFloat(),
                            (size * (0.2 + i * 0.17)).toFloat(),
                            (size * (0.32 + i * 0.2)).toFloat()
                        )
                        val startDeg = Math.toDegrees(i + waktu * 8.0).toFloat()
                        g.drawArc(oval, startDeg, Math.toDegrees(4.5).toFloat(), false, rp)
                    }
                }
                g.translate((cos(sudut) * r * size * 1.6).toFloat(), (sin(sudut) * r * size * 1.6).toFloat())
                g.rotate(Math.toDegrees(r * 14.0).toFloat())
                g.scale(z, z)
                for ((lw, l) in listOf(tSize * 1.7 to 0, tSize * 1.2 to 1, tSize * 0.6 to 2, tSize * 0.18 to 3)) {
                    seg.forEachIndexed { i, s ->
                        val warna = when (l) {
                            0 -> "#14002e"
                            3 -> "#fff"
                            else -> {
                                val hue = ((waktu * 120.0 + i * 35.0 + l * 70.0 + seed) % 360.0).toFloat()
                                val hsv = floatArrayOf(hue, 0.95f, 0.58f)
                                "#" + Integer.toHexString(Color.HSVToColor(hsv)).substring(2)
                            }
                        }
                        garis(s[0], s[1], s[2], s[3], lw.toFloat(), warna)
                    }
                }
            }
        }
        g.restore()
    }

    private fun bising(g: Canvas, h: Huruf, size: Float, u: Double, f: Int) {
        val w = listOf("#00f0ff", "#ff2fd0", "#ffe23d", "#39ff14", "#ff3b30", "#ffffff")
        val seed = h.x.roundToInt()
        val rand = { i: Int, n: Int -> acak((i * 13 + f * 7 + seed).toDouble(), n.toDouble()) }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            alpha = (min(1.0, u * 1.6) * 255).toInt()
        }
        fun kotak(i: Int, x: Double, y: Double, l: Double, t: Double) {
            paint.color = parseColor(w[(rand(i, 9) * w.size).toInt().coerceIn(0, w.lastIndex)])
            val left = (h.x + x * size).toFloat()
            val top = (h.y + y * size).toFloat()
            g.drawRect(left, top, (left + l * size).toFloat(), (top + t * size).toFloat(), paint)
        }
        if (rand(1, 1) < 0.6) kotak(1, -1.5 - rand(1, 2), rand(1, 3) - 0.5, 2.0 + rand(1, 4) * 2.0, 0.015)
        for (i in 2 until 4) if (rand(i, 1) < 0.5) kotak(i, rand(i, 2) - 0.9, rand(i, 3) * 1.2 - 0.6, 0.3 + rand(i, 4) * 0.9, 0.04 + rand(i, 5) * 0.12)
        for (i in 4 until 9) {
            val t = 0.03 + rand(i, 4) * 0.14
            kotak(i, rand(i, 2) * 1.4 - 0.7, rand(i, 3) * 1.4 - 0.7, t, t)
        }
        for (i in 9 until 34) kotak(i, rand(i, 2) * 1.2 - 0.6, rand(i, 3) * 1.3 - 0.65, 0.022, 0.022)
    }

    private fun buatShader(isi: List<String>, l: Double, r: Double, tegak: Boolean): Shader? {
        if (isi.size < 2) return null
        val c0 = parseColor(isi[0])
        val c1 = parseColor(isi[1])
        return if (tegak) LinearGradient(0f, l.toFloat(), 0f, r.toFloat(), c0, c1, Shader.TileMode.CLAMP)
        else LinearGradient(l.toFloat(), 0f, r.toFloat(), 0f, c0, c1, Shader.TileMode.CLAMP)
    }

    private fun huruf1(g: Canvas, s: KhususStyle, h: Huruf, lapis: Int, isi: List<String>, shader: Shader?, size: Float, basePaint: Paint) {
        val paint = Paint(basePaint)
        val fm = paint.fontMetrics
        val y = (h.y - (fm.ascent + fm.descent) / 2.0).toFloat()
        val x = h.x.toFloat()
        when (lapis) {
            0 -> {
                s.kotak?.let {
                    paint.style = Paint.Style.FILL
                    paint.color = parseColor(it)
                    g.drawRect((h.x - h.w / 2.0 + 2.0).toFloat(), (h.y - size * 0.6).toFloat(), (h.x + h.w / 2.0 - 2.0).toFloat(), (h.y + size * 0.6).toFloat(), paint)
                }
                s.dalam?.let { (warna, tebal) ->
                    val c = parseColor(warna)
                    val lw = ((s.st?.second?.times(2f)) ?: 0f).coerceAtLeast(1f)
                    var i = tebal
                    while (i > 0f) {
                        paint.style = Paint.Style.STROKE
                        paint.color = c
                        paint.strokeWidth = lw
                        g.drawText(h.c, x + i, y + i, paint)
                        paint.style = Paint.Style.FILL
                        g.drawText(h.c, x + i, y + i, paint)
                        i -= 2f
                    }
                }
            }
            1 -> {
                s.st?.let { (warna, tebal) ->
                    paint.style = Paint.Style.STROKE
                    paint.color = parseColor(warna)
                    paint.strokeWidth = tebal * 2f
                    paint.strokeJoin = Paint.Join.ROUND
                    g.drawText(h.c, x, y, paint)
                }
            }
            else -> {
                paint.style = Paint.Style.FILL
                if (shader != null) paint.shader = shader else paint.color = parseColor(isi.firstOrNull() ?: "#fff")
                s.glow?.let {
                    val glowPaint = Paint(paint).apply {
                        color = parseColor(it)
                        this.shader = null
                        maskFilter = BlurMaskFilter(30f, BlurMaskFilter.Blur.NORMAL)
                    }
                    g.drawText(h.c, x, y, glowPaint)
                }
                g.drawText(h.c, x, y, paint)
            }
        }
    }

    private fun lukis(g: Canvas, s: KhususStyle, h: Huruf, lapis: Int, isi: List<String>, shader: Shader?, size: Float, q: Transform, basePaint: Paint) {
        if (q.ef != null) {
            val polos = q.copy(ef = null)
            val l = (h.x - size).toFloat()
            val t = (h.y - size).toFloat()
            when (q.ef) {
                "lipat" -> {
                    g.save()
                    g.clipRect(l, h.y.toFloat(), l + size * 2f, (h.y + size).toFloat())
                    g.translate(0f, ((1.0 - ease(clamp(q.ep / 0.4))) * size * 0.6).toFloat())
                    lukis(g, s, h, lapis, isi, shader, size, polos, basePaint)
                    g.restore()
                    if (q.ep > 0.4) {
                        val r = clamp((q.ep - 0.4) / 0.6)
                        val v = if (r < 1.0) (-cos(PI * ease(r)) + 0.25 * sin(PI * r * 2.0) * r).toFloat() else 1f
                        g.save()
                        g.translate(0f, h.y.toFloat())
                        g.scale(1f, v)
                        g.translate(0f, (-h.y).toFloat())
                        g.clipRect(l, t, l + size * 2f, t + size)
                        lukis(g, s, h, lapis, isi, shader, size, polos, basePaint)
                        g.restore()
                    }
                }
                "cair" -> {
                    if (lapis == 1) {
                        val sp = Paint(basePaint).apply {
                            style = Paint.Style.STROKE
                            color = parseColor(isi.firstOrNull() ?: "#fff")
                            strokeWidth = max(1f, size * 0.015f)
                        }
                        val fm = sp.fontMetrics
                        g.drawText(h.c, h.x.toFloat(), (h.y - (fm.ascent + fm.descent) / 2.0).toFloat(), sp)
                    }
                    val muka = (h.y + size * 0.55 - q.ep * size * 1.2).toFloat()
                    val path = Path().apply {
                        moveTo(l, (h.y + size).toFloat())
                        for (i in 0..16) {
                            lineTo(l + size * i / 8f, (muka + sin(i * 0.9 + waktu * 9.0) * size * 0.06 * (1.0 - q.ep)).toFloat())
                        }
                        lineTo((h.x + size).toFloat(), (h.y + size).toFloat())
                        close()
                    }
                    g.save()
                    g.clipPath(path)
                    lukis(g, s, h, lapis, isi, shader, size, polos, basePaint)
                    g.restore()
                }
                "garis" -> {
                    if (lapis == 1) {
                        val sp = Paint(basePaint).apply {
                            style = Paint.Style.STROKE
                            color = parseColor(isi.firstOrNull() ?: "#fff")
                            strokeWidth = max(1f, size * 0.03f)
                            pathEffect = DashPathEffect(floatArrayOf((size * 7f * clamp(q.ep / 0.7)).toFloat(), size * 9f), 0f)
                        }
                        val fm = sp.fontMetrics
                        g.drawText(h.c, h.x.toFloat(), (h.y - (fm.ascent + fm.descent) / 2.0).toFloat(), sp)
                    }
                    if (q.ep > 0.65) {
                        g.save()
                        val layerPaint = Paint().apply { alpha = (clamp((q.ep - 0.65) / 0.35) * 255).toInt() }
                        g.saveLayer(null, layerPaint)
                        lukis(g, s, h, lapis, isi, shader, size, polos, basePaint)
                        g.restore()
                        g.restore()
                    }
                }
                else -> {
                    // abjad
                    val f = (q.ep * 16.0).toInt()
                    val n = h.x.roundToInt()
                    if (q.ep < 0.85) {
                        val chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZ"
                        val pal = listOf("#00f0ff", "#ff2fd0", "#ffe23d", "#39ff14", "#ff6b4a", "#a586ff")
                        val c = chars[(acak(f.toDouble(), n.toDouble()) * 26.0).toInt().coerceIn(0, 25)].toString()
                        val w = pal[(acak(n.toDouble(), f.toDouble()) * 6.0).toInt().coerceIn(0, 5)]
                        lukis(g, s, h.copy(c = c), lapis, listOf(w), null, size, polos, basePaint)
                    } else {
                        lukis(g, s, h, lapis, isi, shader, size, polos, basePaint)
                    }
                }
            }
            return
        }

        if (q.gl > 0.0 && lapis == 2) {
            lukis(g, s, h, lapis, isi, shader, size, q.copy(gl = 0.0), basePaint)
            bising(g, h, size, q.gl, q.f)
            return
        }
        if (abs(q.iris) > 0.5) {
            val offsets = doubleArrayOf(1.0, -0.6, 0.2, -1.0, 0.7)
            for (n in 0 until 5) {
                g.save()
                g.clipRect((h.x - size * 4f).toFloat(), (h.y - size * 0.75f + n * size * 0.3f).toFloat(), (h.x + size * 4f).toFloat(), (h.y - size * 0.75f + (n + 1) * size * 0.3f).toFloat())
                g.translate((q.iris * offsets[n]).toFloat(), 0f)
                lukis(g, s, h, lapis, isi, shader, size, q.copy(iris = 0.0), basePaint)
                g.restore()
            }
            return
        }
        s.game?.let { if (lapis == 2) game(g, it, h, size, q.p ?: 1.0); return }
        s.bentuk?.let { if (lapis == 2) bentuk(g, it, h, size, q.p ?: 1.0); return }
        s.unsur?.let { if (lapis == 2) unsur(g, it, h, size, q.p ?: 1.0); return }

        if (q.glitch != 0.0 && lapis == 0) {
            val gp = Paint(basePaint).apply { style = Paint.Style.FILL }
            val fm = gp.fontMetrics
            val y = (h.y - (fm.ascent + fm.descent) / 2.0).toFloat()
            gp.color = Color.parseColor("#00e5ff")
            g.drawText(h.c, (h.x - q.glitch).toFloat(), y, gp)
            gp.color = Color.parseColor("#ff2fa0")
            g.drawText(h.c, (h.x + q.glitch).toFloat(), y, gp)
        }
        val isiEfektif = if (q.sorot) listOf("#ffe23d") else isi
        val shaderEfektif = if (q.sorot) null else shader
        huruf1(g, s, h, lapis, isiEfektif, shaderEfektif, size, basePaint)
    }

    private fun susun(text: String, sizeInit: Double, lsInit: Double, wsInit: Double, lhInit: Double, paint: Paint): Pair<List<Huruf>, Double> {
        var size = sizeInit
        var ls = lsInit
        var ws = wsInit
        val lh = lhInit
        paint.textSize = size.toFloat()
        fun lebar(c: String): Double = paint.measureText(c) + (if (c.trim().isNotEmpty()) ls else ws)
        fun jumlah(l: String): Double = pecah(l).sumOf { lebar(it) }
        val lines = text.split("\n")
        val maxLine = max(1.0, lines.maxOfOrNull { jumlah(it) } ?: 1.0)
        val f = min(1.0, min((W - 120.0) / maxLine, (H - 80.0) / max(1.0, lines.size * size * lh)))
        size *= f; ls *= f; ws *= f
        paint.textSize = size.toFloat()

        val hs = mutableListOf<Huruf>()
        var kata = 0
        var kal = 0
        lines.forEachIndexed { row, l ->
            val segs = pecah(l)
            var px = W / 2.0 - jumlah(l) / 2.0
            val py = H / 2.0 + (row - (lines.size - 1) / 2.0) * size * lh
            for (c in segs) {
                val w = lebar(c)
                if (c.trim().isNotEmpty()) {
                    hs.add(Huruf(c, px + w / 2.0, w, py, hs.size, kata, kal))
                } else {
                    kata++
                    if (Regex("[.!?…]$").containsMatchIn(hs.lastOrNull()?.c ?: "")) kal++
                }
                px += w
            }
            kata++
            kal++
        }
        return hs to size
    }

    private fun pusat(hs: List<Huruf>, per: String): PusatData {
        val groups = LinkedHashMap<Int, MutableList<Huruf>>()
        for (h in hs) {
            val key = when (per) {
                "kata" -> h.kata
                "kalimat" -> h.kalimat
                else -> h.huruf
            }
            groups.getOrPut(key) { mutableListOf() }.add(h)
        }
        val urut = HashMap<Int, Int>()
        val c = HashMap<Int, Pair<Double, Double>>()
        groups.keys.forEachIndexed { i, k ->
            val a = groups[k]!!
            urut[k] = i
            c[k] = ((a.first().x + a.last().x) / 2.0) to ((a.first().y + a.last().y) / 2.0)
        }
        return PusatData(groups.size, urut, c)
    }

    private fun ubah(canvas: Canvas, q: Transform, cx: Double, cy: Double) {
        canvas.translate((cx + q.x).toFloat(), (cy + q.y).toFloat())
        canvas.rotate(Math.toDegrees(q.r).toFloat())
        canvas.scale((q.sx ?: 1.0).toFloat(), (q.sy ?: 1.0).toFloat())
        canvas.translate((-cx).toFloat(), (-cy).toFloat())
    }

    private fun lengkungkan(hs: List<Huruf>) {
        val v = num("lengkung")
        if (abs(v) < 6.0 || hs.isEmpty()) return
        val minX = hs.minOf { it.x - it.w / 2.0 }
        val maxX = hs.maxOf { it.x + it.w / 2.0 }
        val l = maxX - minX
        val r = l / (v / 100.0 * PI)
        for (h in hs) {
            val a = (h.x - W / 2.0) / r
            val rad = r - (h.y - H / 2.0)
            h.rot = a
            h.x = W / 2.0 + rad * sin(a)
            h.y = H / 2.0 + r - rad * cos(a)
        }
        val minY = hs.minOf { it.y }
        val maxY = hs.maxOf { it.y }
        val geser = H / 2.0 - (minY + maxY) / 2.0
        for (h in hs) h.y += geser
    }

    private fun kuat(q: Transform): Transform {
        val k = num("kuat")
        return q.copy(
            x = q.x * k,
            y = q.y * k,
            r = q.r * k,
            glitch = q.glitch * k,
            sx = q.sx?.let { max(0.05, 1.0 + (it - 1.0) * k) },
            sy = q.sy?.let { max(0.05, 1.0 + (it - 1.0) * k) },
            a = q.a?.let { clamp(1.0 - (1.0 - it) * k) }
        )
    }

    private fun gayaAktif(): KhususStyle {
        if (pilih.opsional == "none") {
            val tegak = str("isi") == "vertikal"
            val isi = if (str("isi") != "solid") listOf(str("warna"), str("warna2")) else listOf(str("warna"))
            val tebal = num("stebal").toFloat()
            val st = if (tebal > 0f) str("swarna") to tebal else null
            return KhususStyle("Custom", isi = isi, st = st).let {
                if (tegak) it.copy(fase = "tegak") else it
            }
        }
        return KHUSUS[pilih.opsional] ?: KHUSUS["none"]!!
    }

    private fun renderInternal(t: Double, outCanvas: Canvas, basePaint: Paint) {
        waktu = t
        val (hs, size) = susun(str("teks"), num("ukuran"), num("shuruf"), num("skata"), num("sbaris"), basePaint)
        if (hs.isEmpty()) return
        lengkungkan(hs)
        val s = gayaAktif()
        val tegak = s.fase == "tegak"
        val uin = str("uin")
        val uout = str("uout")
        val din = num("sin")
        val dout = D - num("sout")
        val aPusat = pusat(hs, uin)
        val bPusat = pusat(hs, uout)

        fun bagi(total: Double, n: Int): Pair<Double, Double> {
            val g = if (n > 1) min(total, max(total * 0.35, total / n)) else total
            val j = if (n > 1) (total - g) / (n - 1) else 0.0
            return g to j
        }
        val (ig, ij) = bagi(din, aPusat.n)
        val (og, oj) = bagi(dout, bPusat.n)

        val grup = LinkedHashMap<Double, MutableList<Triple<Huruf, (Canvas) -> Unit, Transform>>>()
        val khusus = KHUSUS[pilih.opsional] ?: KHUSUS["none"]!!

        hs.forEachIndexed { i, h ->
            val a = if (uin == "kata") h.kata else if (uin == "kalimat") h.kalimat else h.huruf
            val b = if (uout == "kata") h.kata else if (uout == "kalimat") h.kalimat else h.huruf
            val pin = if (ig > 0.0) clamp((t - (aPusat.urut[a] ?: 0) * ij) / ig) else 1.0
            val m = if (khusus.fase == "in") {
                if (ig > 0.0) khusus.fnIn?.invoke(pin) ?: Transform() else Transform()
            } else {
                MASUK[pilih.`in`]?.second?.invoke(pin, i, hs.size, h) ?: Transform()
            }
            val eRaw = if (khusus.fase == "mid") {
                khusus.fnMid?.invoke(t * num("laju"), i, hs.size) ?: Transform()
            } else {
                TENGAH[pilih.mid]?.second?.invoke(t * num("laju"), i, hs.size) ?: Transform()
            }
            val e = kuat(eRaw)
            val pout = if (og > 0.01) clamp(1.0 - (t - (D - dout + (bPusat.urut[b] ?: 0) * oj)) / og) else 1.0
            val k = MASUK[pilih.out]?.second?.invoke(pout, i, hs.size, h) ?: Transform()

            val alfa = (clamp((m.a ?: 1.0) * (e.a ?: 1.0) * (k.a ?: 1.0)) * 50.0).roundToInt() / 50.0
            if (alfa <= 0.0) return@forEachIndexed

            val ac = aPusat.c[a] ?: (h.x to h.y)
            val bc = bPusat.c[b] ?: (h.x to h.y)
            val ubahFn: (Canvas) -> Unit = { c ->
                ubah(c, m, ac.first, ac.second)
                ubah(c, k, bc.first, bc.second)
                ubah(c, e, h.x, h.y)
            }
            val q = Transform(
                x = m.x + e.x + k.x,
                y = m.y + e.y + k.y,
                r = m.r + e.r + k.r,
                sx = e.sx ?: m.sx ?: k.sx,
                sy = e.sy ?: m.sy ?: k.sy,
                iris = m.iris + k.iris,
                glitch = m.glitch + e.glitch + k.glitch,
                gl = max(m.gl, k.gl),
                f = if (k.gl > 0.0) k.f else m.f,
                sorot = e.sorot,
                p = m.p ?: k.p,
                ef = k.ef ?: m.ef,
                ep = if (k.ef != null) k.ep else m.ep
            )
            grup.getOrPut(alfa) { mutableListOf() }.add(Triple(h, ubahFn, q))
        }

        val bantu = bantuBitmap ?: return
        val yCanvas = bantuCanvas ?: return
        val l = hs.minOf { it.x - it.w / 2.0 }
        val r = hs.maxOf { it.x + it.w / 2.0 }
        val minY = hs.minOf { it.y } - size * 0.45
        val maxY = hs.maxOf { it.y } + size * 0.45

        for ((alfa, daftar) in grup) {
            yCanvas.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)
            yCanvas.save()
            yCanvas.scale(K.toFloat(), K.toFloat())
            val shader = buatShader(s.isi, if (tegak) minY else l, if (tegak) maxY else r, tegak)
            for (lapis in 0..2) {
                for ((h, f, q) in daftar) {
                    yCanvas.save()
                    f(yCanvas)
                    if (h.rot != 0.0) {
                        yCanvas.translate(h.x.toFloat(), h.y.toFloat())
                        yCanvas.rotate(Math.toDegrees(h.rot).toFloat())
                        yCanvas.translate((-h.x).toFloat(), (-h.y).toFloat())
                    }
                    lukis(yCanvas, s, h, lapis, s.isi, shader, size.toFloat(), q, basePaint)
                    yCanvas.restore()
                }
            }
            yCanvas.restore()

            val drawPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.alpha = (alfa * 255.0).roundToInt().coerceIn(0, 255)
            }
            val bo = num("bo")
            if (bo > 0.0) {
                val shadowAlpha = (bo * 2.55).roundToInt().coerceIn(0, 255)
                val shadowRgb = parseColor(str("bwarna"))
                val shadowColor = Color.argb(shadowAlpha, Color.red(shadowRgb), Color.green(shadowRgb), Color.blue(shadowRgb))
                val bx = (num("bx") * K).toFloat()
                val by = (num("by") * K).toFloat()
                val bb = max(0f, (num("bb") * K).toFloat())
                val expansion = max(0f, (num("bsize") * K).toFloat())
                var shadowBmp = bantu.extractAlpha()
                // Perbesar siluet tanpa mengubah radius blur.
                if (expansion > 0.01f) {
                    val expanded = Bitmap.createBitmap(shadowBmp.width, shadowBmp.height, Bitmap.Config.ALPHA_8)
                    val expandCanvas = Canvas(expanded)
                    val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG)
                    expandCanvas.drawBitmap(shadowBmp, 0f, 0f, maskPaint)
                    // Delapan arah sudah cukup untuk memperbesar siluet teks
                    // dengan ukuran kecil-menengah, dengan separuh operasi draw
                    // dibanding implementasi sebelumnya yang memakai 16 arah.
                    for (step in 0 until 8) {
                        val angle = 2.0 * Math.PI * step / 8.0
                        expandCanvas.drawBitmap(
                            shadowBmp,
                            (kotlin.math.cos(angle) * expansion).toFloat(),
                            (kotlin.math.sin(angle) * expansion).toFloat(),
                            maskPaint
                        )
                    }
                    shadowBmp.recycle()
                    shadowBmp = expanded
                }
                val sp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = shadowColor
                    this.alpha = (drawPaint.alpha * (bo / 100.0)).roundToInt().coerceIn(0, 255)
                    if (bb > 0.01f) maskFilter = BlurMaskFilter(bb, BlurMaskFilter.Blur.NORMAL)
                }
                outCanvas.drawBitmap(shadowBmp, bx, by, sp)
                shadowBmp.recycle()
            }
            outCanvas.drawBitmap(bantu, 0f, 0f, drawPaint)
        }
    }

    fun render(bitmap: Bitmap, clip: ClipConfig, waktuClip: Double) {
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)
        if (waktuClip < 0.0 || waktuClip > clip.durasi) return

        val bw = bitmap.width
        val bh = bitmap.height
        if (bantuBitmap?.width != bw || bantuBitmap?.height != bh) {
            bantuBitmap?.recycle()
            bantuBitmap = Bitmap.createBitmap(max(1, bw), max(1, bh), Bitmap.Config.ARGB_8888)
            bantuCanvas = Canvas(bantuBitmap!!)
        }

        K = min(bw, bh) / 720.0
        W = bw / K
        H = bh / K
        D = clip.durasi
        FONT = clip.font

        val durIn = clip.masuk.durasi ?: durasiBawaan(D)
        val durOut = clip.keluar.durasi ?: durasiBawaan(D)
        val r = min(1.0, D / (durIn + durOut).coerceAtLeast(1e-6))

        val g = clip.gaya
        val s = g.stroke
        val b = clip.bayangan

        V = mutableMapOf(
            "teks" to clip.teks,
            "ukuran" to g.ukuran,
            "shuruf" to g.jarakHuruf,
            "skata" to g.jarakKata,
            "sbaris" to g.jarakBaris,
            "lengkung" to g.lengkung,
            "isi" to g.isi,
            "warna" to g.warna,
            "warna2" to g.warna2,
            "swarna" to s.warna,
            "stebal" to s.tebal,
            "uin" to clip.masuk.per,
            "uout" to clip.keluar.per,
            "sin" to durIn * r,
            "sout" to D - durOut * r,
            "laju" to clip.keseluruhan.kecepatan,
            "kuat" to clip.keseluruhan.intensitas,
            "bx" to b.x,
            "by" to b.y,
            "bo" to b.opasitas,
            "bb" to b.buram,
            "bsize" to b.ukuran,
            "bwarna" to b.warna
        )

        pilih.apply {
            `in` = if (MASUK.containsKey(clip.masuk.preset)) clip.masuk.preset else "none"
            mid = if (TENGAH.containsKey(clip.keseluruhan.preset)) clip.keseluruhan.preset else "none"
            out = if (MASUK.containsKey(clip.keluar.preset)) clip.keluar.preset else "none"
            opsional = if (KHUSUS.containsKey(clip.opsional)) clip.opsional else "none"
        }

        val basePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = clip.typeface ?: buatTypeface(FONT)
            textAlign = Paint.Align.CENTER
        }
        renderInternal(waktuClip, canvas, basePaint)
    }

    val daftar: Daftar
        get() = Daftar(
            masuk = MASUK.map { (id, v) -> ItemDaftar(id, v.first, null) },
            keseluruhan = TENGAH.map { (id, v) -> ItemDaftar(id, v.first, null) },
            keluar = MASUK.map { (id, v) -> ItemDaftar(id, v.first, null) },
            opsional = KHUSUS.map { (id, v) -> ItemDaftar(id, v.nama, v.fase) }
        )
}
