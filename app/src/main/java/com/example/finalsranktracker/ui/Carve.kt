package com.example.finalsranktracker.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Paint
import android.graphics.Rect
import android.util.LruCache
import java.io.File
import java.io.FileOutputStream
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

// ─────────────────────────────────────────────────────────────
// Taille : le nom, le score et la jauge sont des objets en relief (règles : docs/DESIGN_SYSTEM.md, « Matière »)
// ─────────────────────────────────────────────────────────────

/** Comment une ligue est taillée : métal frappé, ou pierre dont la face montre l'intérieur du logo. */
internal sealed interface CarveLook

/** Métal : la face suit les couleurs du logo de haut en bas, les biseaux reflètent le ciel (haut, gauche) ou le sol (bas, droite). */
internal class MetalLook(stops: List<Pair<Float, Int>>) : CarveLook {
    /** Couleur pour chaque position de 0 à 1, en 256 pas. */
    val table = IntArray(256) { Carver.ramp(stops, it / 255f) }
}

/**
 * Pierre : biseaux à facettes, du plus sombre au plus clair selon la lumière, lueur colorée là où elle ressort ;
 * la face est un morceau du logo de la ligue ([crop], sur l'image de 1024 px).
 */
internal class GemLook(val dark: Int, val mid: Int, val hi: Int, val glow: Int, val logo: Int, val crop: Rect) : CarveLook

/** Images déjà taillées, par matière et texte (la taille est vérifiée au dessin) : revenir sur l'accueil ne refait aucun calcul. */
private val carved = LruCache<String, ImageBitmap>(16)

/** Version du calcul : la changer quand la taille change d'aspect, les images gardées sont alors refaites. */
private const val CARVE_VERSION = 2

/** Images gardées sur le téléphone, dans le cache (jamais sauvegardé) ; les plus anciennes partent au-delà de 24. */
private const val CARVE_FILES = 24

private fun keptFile(context: Context, name: String) =
    File(File(context.cacheDir, "taille"), "v${CARVE_VERSION}_" + Integer.toHexString(name.hashCode()) + ".png")

/**
 * Image taillée [name] déjà faite : en mémoire, ou gardée d'une ouverture précédente. Lue tout de suite (quelques ms) :
 * à l'ouverture de l'app, la matière est là dès la première image.
 */
private fun kept(context: Context, name: String): ImageBitmap? = carved.get(name) ?: runCatching {
    keptFile(context, name).takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.path) }?.asImageBitmap()?.also { carved.put(name, it) }
}.getOrNull()

/** Garde [img] en mémoire et sur le téléphone. */
private fun keep(context: Context, name: String, img: ImageBitmap) {
    carved.put(name, img)
    runCatching {
        val file = keptFile(context, name)
        file.parentFile?.mkdirs()
        FileOutputStream(file).use { img.asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
        file.parentFile?.listFiles()?.sortedByDescending { it.lastModified() }?.drop(CARVE_FILES)?.forEach { it.delete() }
    }
}

private fun ImageBitmap.fits(w: Int, h: Int) = width == w && height == h

/**
 * Taille le contenu (un texte peint dans les couleurs de [m]) puis fait passer le reflet dessus.
 * La première fois, le contenu est capturé, taillé hors du fil principal, puis gardé : on voit le texte simple,
 * puis la version taillée en fondu. Ensuite elle est là d'emblée. Pendant qu'un score défile, rien n'est calculé :
 * [key] change à chaque image.
 */
internal fun Modifier.rankSheen(m: RankMaterial, key: String, glint: () -> Float): Modifier = composed {
    val context = LocalContext.current.applicationContext
    val shadow = LocalDensity.current.density.roundToInt().coerceAtLeast(1)
    val layer = rememberGraphicsLayer()
    val name = "${m.id}|$key"
    var px by remember { mutableStateOf(IntSize.Zero) }
    var img by remember(name) { mutableStateOf(kept(context, name)) }
    var fresh by remember(name) { mutableStateOf(false) }
    val fade = remember { Animatable(1f) }
    LaunchedEffect(name, px) {
        if (px.width == 0 || px.height == 0 || img?.fits(px.width, px.height) == true) return@LaunchedEffect
        withFrameNanos {}; withFrameNanos {} // Le texte du nouveau [key] est peint dans le calque
        val shot = layer.toImageBitmap()
        val made = withContext(Dispatchers.Default) { carveContent(context, shot, m.look, shadow) } ?: return@LaunchedEffect
        fade.snapTo(0f); fresh = true; img = made
        launch(Dispatchers.IO) { keep(context, name, made) }
        fade.animateTo(1f, tween(220))
    }
    onSizeChanged { px = it }
        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithContent {
            layer.record { this@drawWithContent.drawContent() }
            val shown = img?.takeIf { it.fits(size.width.toInt(), size.height.toInt()) }
            val a = when { shown == null -> 0f; fresh -> fade.value; else -> 1f }
            if (a < 1f) drawLayer(layer)
            if (shown != null && a > 0f) drawImage(shown, alpha = a)
            drawGlint(glint(), m.shine, band = size.height * 0.8f, blend = BlendMode.SrcAtop)
        }
}

/** Les [segments] paliers de la jauge, taillés pleins une fois pour toutes ; la jauge n'en montre que la partie remplie. */
@Composable
internal fun rememberCarvedBar(m: RankMaterial, size: IntSize, segments: Int, gap: Float, corner: Float): ImageBitmap? {
    val context = LocalContext.current.applicationContext
    val name = "bar|${m.id}|$segments|$gap|$corner"
    var img by remember(name) { mutableStateOf(kept(context, name)) }
    LaunchedEffect(name, size) {
        if (size.width == 0 || size.height == 0 || img?.fits(size.width, size.height) == true) return@LaunchedEffect
        val made = withContext(Dispatchers.Default) {
            val bmp = Bitmap.createBitmap(size.width, size.height, Bitmap.Config.ARGB_8888)
            val canvas = android.graphics.Canvas(bmp)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            val w = (size.width - (segments - 1) * gap) / segments
            repeat(segments) { i -> val left = i * (w + gap); canvas.drawRoundRect(left, 0f, left + w, size.height.toFloat(), corner, corner, paint) }
            carveContent(context, bmp.asImageBitmap(), m.look, shadow = 0)
        } ?: return@LaunchedEffect
        img = made
        launch(Dispatchers.IO) { keep(context, name, made) }
    }
    return img?.takeIf { it.fits(size.width, size.height) }
}

private fun carveContent(context: Context, shot: ImageBitmap, look: CarveLook, shadow: Int): ImageBitmap? {
    val src = shot.asAndroidBitmap().let { if (it.config == Bitmap.Config.ARGB_8888) it else it.copy(Bitmap.Config.ARGB_8888, false) }
    val w = src.width; val h = src.height
    val px = IntArray(w * h)
    src.getPixels(px, 0, w, 0, 0, w, h)
    val cov = IntArray(w * h) { px[it] ushr 24 }
    if (cov.none { it >= 128 }) return null
    val out = Carver(cov, w, h).carve(look, if (look is GemLook) gemTexture(context, look) else null, shadow)
    return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888).asImageBitmap()
}

// ── Texture des pierres ─────────────────────────────────────

private val gemCrops = HashMap<Int, Bitmap>()

/** Le morceau de logo qui sert de face à la pierre, posé sur la couleur de la carte (le logo est translucide). */
private fun gemTexture(context: Context, look: GemLook): Bitmap = synchronized(gemCrops) {
    gemCrops.getOrPut(look.logo) {
        val logo = BitmapFactory.decodeResource(context.resources, look.logo, BitmapFactory.Options().apply { inScaled = false })
        val k = logo.width / 1024f
        val r = look.crop
        val crop = Bitmap.createBitmap(logo, (r.left * k).toInt(), (r.top * k).toInt(), (r.width() * k).toInt(), (r.height() * k).toInt())
        val p = IntArray(crop.width * crop.height)
        crop.getPixels(p, 0, crop.width, 0, 0, crop.width, crop.height)
        val bg = Tone.panel.toArgb()
        for (i in p.indices) {
            val a = (p[i] ushr 24) / 255f
            fun ch(s: Int) = (((p[i] shr s) and 255) * a + ((bg shr s) and 255) * (1 - a)).roundToInt()
            p[i] = (0xFF shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
        }
        logo.recycle()
        Bitmap.createBitmap(p, crop.width, crop.height, Bitmap.Config.ARGB_8888)
    }
}

// ── Calcul ──────────────────────────────────────────────────

/**
 * Relief d'une forme donnée par sa couverture ([cov], 0 à 255) : distance exacte au bord, biseau plat jusqu'à une
 * fraction de l'épaisseur des traits, normale, puis lumière venue d'en haut à gauche. Une ombre de [shadow] px tombe dessous.
 */
internal class Carver(private val cov: IntArray, private val w: Int, private val h: Int) {

    fun carve(look: CarveLook, texture: Bitmap?, shadow: Int): IntArray {
        val n = w * h
        val dist = distance()
        var maxD = 0f
        for (d in dist) if (d > maxD) maxD = d
        val gem = look is GemLook
        val bevel = max(1.5f, (if (gem) 0.6f else 0.42f) * maxD)
        val hgt = FloatArray(n) { min(dist[it], bevel) }
        val smooth = blur3(hgt)
        // Haut et bas des lettres : la face suit ses couleurs sur cette hauteur
        var top = h; var bottom = 0
        for (y in 0 until h) for (x in 0 until w) if (cov[y * w + x] >= 128) { if (y < top) top = y; if (y > bottom) bottom = y }
        bottom += 1
        val tex = texture?.let { textureRows(it, top, bottom) }
        val streaks = if (gem) null else brushedValues
        val slope = if (gem) 1.15f else 1f
        val out = IntArray(n)
        val rgb = FloatArray(3)
        for (y in 0 until h) {
            val v = ((y - top).toFloat() / max(1, bottom - top)).coerceIn(0f, 1f)
            for (x in 0 until w) {
                val i = y * w + x
                val a = cov[i] / 255f
                val s = if (shadow > 0 && y >= shadow) cov[i - shadow * w] / 255f * 0.5f * (1 - a) else 0f
                if (a <= 0f && s <= 0f) continue
                if (a > 0f) {
                    val gx = (smooth[y * w + min(w - 1, x + 1)] - smooth[y * w + max(0, x - 1)]) * 0.5f * slope
                    val gy = (smooth[min(h - 1, y + 1) * w + x] - smooth[max(0, y - 1) * w + x]) * 0.5f * slope
                    val inv = 1f / sqrt(gx * gx + gy * gy + 1f)
                    val nx = -gx * inv; val ny = -gy * inv; val nz = inv
                    val diff = nx * LX + ny * LY + nz * LZ
                    val spec = pow40((nx * HX + ny * HY + nz * HZ).coerceIn(0f, 1f))
                    val flat = (1f - sqrt(gx * gx + gy * gy) / slope * 3f).coerceIn(0f, 1f)
                    when (look) {
                        is MetalLook -> metal(look, v, diff, spec, flat, streaks!!, x, y, rgb)
                        is GemLook -> gem(look, v, diff, spec, flat, nx, ny, nz, tex!!, x, y, rgb)
                    }
                }
                val alpha = a + s
                val k = if (alpha > 0f) a / alpha else 0f
                out[i] = ((alpha * 255).roundToInt().coerceIn(0, 255) shl 24) or
                    ((rgb[0] * k).roundToInt().coerceIn(0, 255) shl 16) or ((rgb[1] * k).roundToInt().coerceIn(0, 255) shl 8) or (rgb[2] * k).roundToInt().coerceIn(0, 255)
            }
        }
        return out
    }

    private fun metal(look: MetalLook, v: Float, diff: Float, spec: Float, flat: Float, streaks: FloatArray, x: Int, y: Int, rgb: FloatArray) {
        val face = look.table[(v * 255).toInt()]
        val edge = look.table[(0.54f * (1 - (diff / 0.9f).coerceIn(0f, 1f)) * 255).toInt()]
        val b = streaks[(y % BRUSH_H) * BRUSH_W + (x / 2) % BRUSH_W]
        val k = (0.5f * flat + 0.2f * (1 - flat)) * 70f / 255f
        for (c in 0..2) {
            val sh = 16 - 8 * c
            var col = ((edge shr sh) and 255) * (1 - flat) + ((face shr sh) and 255) * flat
            col = if (b > 0) col + (255 - col) * b * k else col * (1 + b * k)
            rgb[c] = col + (255 - col) * spec * 0.85f
        }
    }

    private fun gem(look: GemLook, v: Float, diff: Float, spec: Float, flat: Float, nx: Float, ny: Float, nz: Float, tex: IntArray, x: Int, y: Int, rgb: FloatArray) {
        val t = ((diff - 0.1f) / 0.85f).coerceIn(0f, 1f)
        val back = (nx * BX + ny * BY + nz * BZ).coerceIn(0f, 1f).let { it * it * it } * 0.7f * (1 - flat)
        val gloss = (1 - v / 0.45f).coerceIn(0f, 1f).let { it * it } * 0.2f
        val tc = tex[(y.coerceIn(0, h - 1)) * w + x]
        for (c in 0..2) {
            val sh = 16 - 8 * c
            val lo = if (t < 0.5f) (look.dark shr sh) and 255 else (look.mid shr sh) and 255
            val up = if (t < 0.5f) (look.mid shr sh) and 255 else (look.hi shr sh) and 255
            val f = if (t < 0.5f) t / 0.5f else (t - 0.5f) / 0.5f
            val tv = ((tc shr sh) and 255).toFloat()
            val edge = (lo + (up - lo) * f) * 0.65f + tv * 0.35f + ((look.glow shr sh) and 255) * back
            val face = tv + (255 - tv) * gloss
            val col = (edge * (1 - flat) + face * flat).coerceAtMost(255f)
            rgb[c] = col + (255 - col) * spec
        }
    }

    /**
     * Texture de la pierre, plus vive que le logo : à la hauteur des lettres, et assez grande pour couvrir toute la largeur
     * sans se répéter (une longue jauge en montre alors une bande agrandie). Au-delà, elle se répète en miroir.
     */
    private fun textureRows(src: Bitmap, top: Int, bottom: Int): IntArray {
        val th = max(2, max(((bottom - top) * 1.25f).roundToInt(), (w * src.height + src.width - 1) / src.width))
        val tw = max(2, src.width * th / src.height)
        val scaled = Bitmap.createScaledBitmap(src, tw, th, true)
        val t = IntArray(tw * th)
        scaled.getPixels(t, 0, tw, 0, 0, tw, th)
        val y0 = top - (th - (bottom - top)) / 2
        val out = IntArray(w * h)
        for (y in 0 until h) {
            val ty = (y - y0).coerceIn(0, th - 1)
            for (x in 0 until w) {
                val m = x % (2 * tw)
                val tx = if (m < tw) m else 2 * tw - 1 - m
                val p = t[ty * tw + tx]
                val r = (p shr 16) and 255; val g = (p shr 8) and 255; val b = p and 255
                val grey = (r + g + b) / 3f
                fun vivid(c: Int) = (128 + ((grey + (c - grey) * 1.2f) - 128) * 1.1f).roundToInt().coerceIn(0, 255)
                out[y * w + x] = (vivid(r) shl 16) or (vivid(g) shl 8) or vivid(b)
            }
        }
        return out
    }

    /** Distance exacte de chaque pixel intérieur au bord (Felzenszwalb et Huttenlocher), colonnes puis lignes. */
    private fun distance(): FloatArray {
        val f = FloatArray(w * h) { if (cov[it] >= 128) INF else 0f }
        val len = max(w, h)
        val line = FloatArray(len); val d = FloatArray(len); val v = IntArray(len); val z = FloatArray(len + 1)
        for (x in 0 until w) {
            for (y in 0 until h) line[y] = f[y * w + x]
            edt1d(line, h, d, v, z)
            for (y in 0 until h) f[y * w + x] = d[y]
        }
        for (y in 0 until h) {
            System.arraycopy(f, y * w, line, 0, w)
            edt1d(line, w, d, v, z)
            for (x in 0 until w) f[y * w + x] = sqrt(d[x])
        }
        return f
    }

    private fun edt1d(f: FloatArray, n: Int, d: FloatArray, v: IntArray, z: FloatArray) {
        var k = 0
        v[0] = 0; z[0] = -INF; z[1] = INF
        for (q in 1 until n) {
            var s = ((f[q] + q * q) - (f[v[k]] + v[k] * v[k])) / (2f * (q - v[k]))
            while (s <= z[k]) {
                k--
                s = ((f[q] + q * q) - (f[v[k]] + v[k] * v[k])) / (2f * (q - v[k]))
            }
            k++
            v[k] = q; z[k] = s; z[k + 1] = INF
        }
        k = 0
        for (q in 0 until n) {
            while (z[k + 1] < q) k++
            d[q] = (q - v[k]).toFloat().let { it * it } + f[v[k]]
        }
    }

    private fun blur3(a: FloatArray): FloatArray = FloatArray(w * h) { i ->
        val x = i % w; val y = i / w
        var sum = 0f
        for (dy in -1..1) for (dx in -1..1) sum += a[(y + dy).coerceIn(0, h - 1) * w + (x + dx).coerceIn(0, w - 1)]
        sum / 9f
    }

    companion object {
        private const val INF = 1e20f
        // Lumière en haut à gauche, devant ; reflet entre elle et l'œil ; lueur qui ressort en bas à droite
        private val LX: Float; private val LY: Float; private val LZ: Float
        private val HX: Float; private val HY: Float; private val HZ: Float
        private val BX: Float; private val BY: Float; private val BZ: Float
        init {
            var l = sqrt(0.25f + 0.64f + 0.5625f); LX = -0.5f / l; LY = -0.8f / l; LZ = 0.75f / l
            l = sqrt(LX * LX + LY * LY + (LZ + 1) * (LZ + 1)); HX = LX / l; HY = LY / l; HZ = (LZ + 1) / l
            l = sqrt(0.45f * 0.45f + 0.75f * 0.75f + 0.25f); BX = 0.45f / l; BY = 0.75f / l; BZ = 0.5f / l
        }

        private fun pow40(x: Float): Float { var p = x * x; p *= p; p *= p; val p8 = p; p *= p; p *= p; return p * p8 } // x^40

        fun ramp(stops: List<Pair<Float, Int>>, v: Float): Int {
            if (v <= stops.first().first) return stops.first().second
            for (j in 1 until stops.size) {
                val (p1, c1) = stops[j]
                if (v <= p1) {
                    val (p0, c0) = stops[j - 1]
                    val f = if (p1 > p0) (v - p0) / (p1 - p0) else 1f
                    fun ch(s: Int) = (((c0 shr s) and 255) + (((c1 shr s) and 255) - ((c0 shr s) and 255)) * f).roundToInt()
                    return (0xFF shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
                }
            }
            return stops.last().second
        }
    }
}
