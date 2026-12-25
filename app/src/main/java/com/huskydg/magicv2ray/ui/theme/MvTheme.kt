package com.huskydg.magicv2ray.ui.theme

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import kotlin.math.atan2
import kotlin.math.cbrt
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

@Immutable
data class ThemePreset(val hex: String, val name: String)

val MV_DEFAULT_SEED = "#1677FF"

val MV_THEME_PRESETS: List<ThemePreset> = listOf(
    ThemePreset("#1677FF", "Azure Blue"),
    ThemePreset("#0EA5E9", "Sky Cyan"),
    ThemePreset("#2563EB", "Cobalt"),
    ThemePreset("#4F46E5", "Royal Indigo"),
    ThemePreset("#7C3AED", "Electric Violet"),
    ThemePreset("#9333EA", "Amethyst"),
    ThemePreset("#C026D3", "Fuchsia"),
    ThemePreset("#DB2777", "Orchid Pink"),
    ThemePreset("#E11D48", "Rose Crimson"),
    ThemePreset("#EF4444", "Coral Red"),
    ThemePreset("#EA580C", "Sunset Orange"),
    ThemePreset("#D97706", "Amber Gold"),
    ThemePreset("#0D9488", "Ocean Teal"),
    ThemePreset("#06B6D4", "Aqua Mint"),
    ThemePreset("#10B981", "Emerald"),
    ThemePreset("#059669", "Forest Jade"),
    ThemePreset("#475569", "Slate Steel"),
    ThemePreset("#B45309", "Copper Bronze")
)

@Immutable
data class MvAppearancePrefs(
    val theme: String = "system",    // system | light | dark
    val color: String = "default",   // system | default | custom
    val seed: String = MV_DEFAULT_SEED,
    val bg: Boolean = false,
    val bgTheme: Boolean = false,
    val bgSeed: String = "",
    val bgDim: Int = 35,
    val dpi: Int = 100
) {
    fun toJsonString(): String = JSONObject().apply {
        put("theme", theme)
        put("color", color)
        put("seed", seed)
        put("bg", bg)
        put("bgTheme", bgTheme)
        put("bgSeed", bgSeed)
        put("bgDim", bgDim)
        put("dpi", dpi)
    }.toString()

    companion object {
        private val HEX_RE = Regex("^#[0-9a-fA-F]{6}$")

        fun fromJsonString(raw: String?): MvAppearancePrefs {
            if (raw.isNullOrBlank()) return MvAppearancePrefs()
            return try {
                val o = JSONObject(raw)
                val theme = o.optString("theme", "system").let { if (it in listOf("system", "light", "dark")) it else "system" }
                val color = o.optString("color", "default").let { if (it in listOf("system", "default", "custom")) it else "default" }
                val seed = o.optString("seed", MV_DEFAULT_SEED).let { if (HEX_RE.matches(it)) it.uppercase() else MV_DEFAULT_SEED }
                val bg = o.optBoolean("bg", false)
                val bgTheme = o.optBoolean("bgTheme", false)
                val bgSeed = o.optString("bgSeed", "").let { if (HEX_RE.matches(it)) it.uppercase() else "" }
                val bgDim = o.optInt("bgDim", 35).coerceIn(0, 80)
                val dpi = o.optInt("dpi", 100).let { if (it in 60..200) it else 100 }
                MvAppearancePrefs(theme, color, seed, bg, bgTheme, bgSeed, bgDim, dpi)
            } catch (_: Throwable) {
                MvAppearancePrefs()
            }
        }
    }
}

@Immutable
data class MvExtendedColors(
    val isDark: Boolean,
    val primaryBright: Color,
    val primaryDeep: Color,
    val cyan: Color,
    val cyanContainer: Color,
    val violet: Color,
    val violetContainer: Color,
    val emerald: Color,
    val emeraldContainer: Color,
    val amber: Color,
    val amberContainer: Color,
    val rose: Color,
    val roseContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val surface0: Color,
    val surface1: Color,
    val surface2: Color,
    val surface3: Color,
    val surface4: Color,
    val surface5: Color,
    val outlineVariant: Color,
    val topHighlight: Color,
    val glassBg: Color
)

val LocalMvColors = staticCompositionLocalOf {
    buildMvThemePair(paletteFromSeed(MV_DEFAULT_SEED), true).second
}

object WallpaperStore {
    private const val FILE_NAME = "app_wallpaper.jpg"

    fun file(context: Context): File = File(context.filesDir, FILE_NAME)

    fun exists(context: Context): Boolean {
        val f = file(context)
        return f.isFile && f.length() > 0
    }

    fun loadBitmap(context: Context): Bitmap? {
        val f = file(context)
        if (!f.isFile) return null
        return try {
            BitmapFactory.decodeFile(f.absolutePath)
        } catch (_: Throwable) {
            null
        }
    }

    fun clear(context: Context) {
        runCatching { file(context).delete() }
    }

    /** Downscales up to 1280px, saves JPEG, and returns dominant hex accent color. */
    fun saveAndExtractSeed(context: Context, src: Bitmap): String? {
        return try {
            val maxDim = 1280f
            val scale = min(1f, maxDim / max(src.width, src.height).toFloat())
            val w = max(1, (src.width * scale).roundToInt())
            val h = max(1, (src.height * scale).roundToInt())
            val scaled = if (w == src.width && h == src.height) src else Bitmap.createScaledBitmap(src, w, h, true)
            FileOutputStream(file(context)).use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 85, out)
            }
            val thumb = Bitmap.createScaledBitmap(scaled, 48, 48, true)
            val seed = dominantHex(thumb)
            if (thumb !== scaled) thumb.recycle()
            if (scaled !== src) scaled.recycle()
            seed
        } catch (_: Throwable) {
            null
        }
    }

    private fun dominantHex(bmp: Bitmap): String {
        val bins = IntArray(24)
        val wSum = DoubleArray(24)
        val rSum = DoubleArray(24)
        val gSum = DoubleArray(24)
        val bSum = DoubleArray(24)
        var totR = 0L
        var totG = 0L
        var totB = 0L
        var count = 0
        val hsv = FloatArray(3)
        for (y in 0 until bmp.height) {
            for (x in 0 until bmp.width) {
                val px = bmp.getPixel(x, y)
                val r = (px shr 16) and 0xFF
                val g = (px shr 8) and 0xFF
                val b = px and 0xFF
                totR += r; totG += g; totB += b; count++
                android.graphics.Color.RGBToHSV(r, g, b, hsv)
                val s = hsv[1]
                val v = hsv[2]
                if (s < 0.18f || v < 0.15f || v > 0.97f) continue
                val wt = (s * v).toDouble()
                val bin = ((hsv[0] / 15f).toInt()).coerceIn(0, 23)
                bins[bin]++
                wSum[bin] += wt
                rSum[bin] += r * wt
                gSum[bin] += g * wt
                bSum[bin] += b * wt
            }
        }
        var bestIdx = -1
        var bestW = 0.0
        for (i in 0 until 24) {
            if (wSum[i] > bestW) {
                bestW = wSum[i]
                bestIdx = i
            }
        }
        return if (bestIdx >= 0 && bestW > 0.0) {
            rgbToHex((rSum[bestIdx] / bestW).roundToInt(), (gSum[bestIdx] / bestW).roundToInt(), (bSum[bestIdx] / bestW).roundToInt())
        } else {
            val c = max(1, count)
            rgbToHex((totR / c).toInt(), (totG / c).toInt(), (totB / c).toInt())
        }
    }
}

// ---------------------------------------------------------------- CIELAB / LCH palette engine

private val WP = doubleArrayOf(0.95047, 1.0, 1.08883)
private fun srgbLin(c: Double): Double = if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
private fun srgbGam(c: Double): Double = if (c <= 0.0031308) 12.92 * c else 1.055 * c.pow(1.0 / 2.4) - 0.055

private fun parseHexRgb(hex: String): IntArray {
    val clean = hex.removePrefix("#")
    return intArrayOf(
        clean.substring(0, 2).toInt(16),
        clean.substring(2, 4).toInt(16),
        clean.substring(4, 6).toInt(16)
    )
}

private fun rgbToHex(r: Int, g: Int, b: Int): String =
    String.format("#%02X%02X%02X", r.coerceIn(0, 255), g.coerceIn(0, 255), b.coerceIn(0, 255))

private fun relativeLuminance(rgb: IntArray): Double {
    val r = srgbLin(rgb[0] / 255.0)
    val g = srgbLin(rgb[1] / 255.0)
    val b = srgbLin(rgb[2] / 255.0)
    return 0.2126 * r + 0.7152 * g + 0.0722 * b
}

private fun whiteContrastRatio(bg: Color): Double {
    val rgb = intArrayOf((bg.red * 255).roundToInt(), (bg.green * 255).roundToInt(), (bg.blue * 255).roundToInt())
    val lum = relativeLuminance(rgb)
    return 1.05 / (lum + 0.05)
}

private fun contrastTextColor(bg: Color): Color {
    return if (whiteContrastRatio(bg) >= 4.25) Color.White else Color(0xFF061124)
}

private fun bestDarkButtonPrimary(p: MvPalette): Pair<Color, Color> {
    val c48 = p.a1(48)
    if (whiteContrastRatio(c48) >= 4.25) return c48 to Color.White
    val c44 = p.a1(44)
    if (whiteContrastRatio(c44) >= 4.25) return c44 to Color.White
    val c56 = p.a1(58)
    return c56 to contrastTextColor(c56)
}

private data class Lch(val l: Double, val c: Double, val h: Double)

private fun hexToLch(hex: String): Lch {
    val rgb = parseHexRgb(hex)
    val r = srgbLin(rgb[0] / 255.0)
    val g = srgbLin(rgb[1] / 255.0)
    val b = srgbLin(rgb[2] / 255.0)
    val x = 0.4124564 * r + 0.3575761 * g + 0.1804375 * b
    val y = 0.2126729 * r + 0.7151522 * g + 0.0721750 * b
    val z = 0.0193339 * r + 0.1191920 * g + 0.9503041 * b
    fun f(t: Double): Double = if (t > 216.0 / 24389.0) cbrt(t) else (24389.0 / 27.0 * t + 16.0) / 116.0
    val fx = f(x / WP[0]); val fy = f(y / WP[1]); val fz = f(z / WP[2])
    val a = 500.0 * (fx - fy); val bv = 200.0 * (fy - fz)
    val h = (atan2(bv, a) * 180.0 / Math.PI + 360.0) % 360.0
    return Lch(116.0 * fy - 16.0, hypot(a, bv), h)
}

private fun lchToLin(l: Double, c: Double, h: Double): DoubleArray {
    val hr = h * Math.PI / 180.0
    val a = c * cos(hr); val b = c * sin(hr)
    val fy = (l + 16.0) / 116.0; val fx = fy + a / 500.0; val fz = fy - b / 200.0
    fun inv(t: Double): Double = if (t * t * t > 216.0 / 24389.0) t * t * t else (116.0 * t - 16.0) / (24389.0 / 27.0)
    val x = WP[0] * inv(fx); val y = WP[1] * inv(fy); val z = WP[2] * inv(fz)
    return doubleArrayOf(
        3.2404542 * x - 1.5371385 * y - 0.4985314 * z,
        -0.9692660 * x + 1.8760108 * y + 0.0415560 * z,
        0.0556434 * x - 0.2040259 * y + 1.0572252 * z
    )
}

private fun lchColor(l: Double, c: Double, h: Double): Color {
    if (l <= 0.0) return Color.Black
    if (l >= 100.0) return Color.White
    var lo = 0.0
    var hi = c
    var lin = lchToLin(l, c, h)
    if (lin.any { it < -0.0005 || it > 1.0005 }) {
        repeat(24) {
            val mid = (lo + hi) / 2.0
            val m = lchToLin(l, mid, h)
            if (m.all { it >= -0.0005 && it <= 1.0005 }) lo = mid else hi = mid
        }
        lin = lchToLin(l, lo, h)
    }
    val r = (srgbGam(lin[0].coerceIn(0.0, 1.0)) * 255.0).roundToInt().coerceIn(0, 255)
    val g = (srgbGam(lin[1].coerceIn(0.0, 1.0)) * 255.0).roundToInt().coerceIn(0, 255)
    val b = (srgbGam(lin[2].coerceIn(0.0, 1.0)) * 255.0).roundToInt().coerceIn(0, 255)
    return Color(r, g, b)
}

class TonalScale(private val eval: (Int) -> Color) {
    private val cache = HashMap<Int, Color>()
    operator fun invoke(tone: Int): Color = cache.getOrPut(tone) { eval(tone) }
}

class MvPalette(val a1: TonalScale, val a2: TonalScale, val n1: TonalScale, val n2: TonalScale)

fun paletteFromSeed(seedHex: String): MvPalette {
    val s = hexToLch(seedHex)
    val gray = s.c < 6.0
    val h = s.h
    val a1c = if (gray) 10.0 else s.c.coerceIn(66.0, 96.0)
    return MvPalette(
        a1 = TonalScale { t -> lchColor(t.toDouble(), a1c, h) },
        a2 = TonalScale { t -> lchColor(t.toDouble(), if (gray) 6.0 else 22.0, h) },
        n1 = TonalScale { t -> lchColor(t.toDouble(), if (gray) 2.0 else 7.0, h) },
        n2 = TonalScale { t -> lchColor(t.toDouble(), if (gray) 4.0 else 11.0, h) }
    )
}

private fun lerpColor(c1: Color, c2: Color, f: Float): Color = Color(
    red = c1.red + (c2.red - c1.red) * f,
    green = c1.green + (c2.green - c1.green) * f,
    blue = c1.blue + (c2.blue - c1.blue) * f,
    alpha = 1f
)

private fun systemPalette(context: Context): MvPalette? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return null
    val shades = listOf(0 to 100, 10 to 99, 50 to 95, 100 to 90, 200 to 80, 300 to 70, 400 to 60, 500 to 50, 600 to 40, 700 to 30, 800 to 20, 900 to 10, 1000 to 0)
    fun scaleFor(group: String): TonalScale? {
        val pts = ArrayList<Pair<Int, Color>>()
        for ((shade, tone) in shades) {
            val id = context.resources.getIdentifier("system_${group}_$shade", "color", "android")
            if (id == 0) return null
            pts.add(tone to Color(context.getColor(id)))
        }
        pts.sortBy { it.first }
        return TonalScale { target ->
            for (i in 0 until pts.size - 1) {
                val (t1, c1) = pts[i]
                val (t2, c2) = pts[i + 1]
                if (target in t1..t2) {
                    val span = (t2 - t1).toFloat()
                    return@TonalScale if (span == 0f) c1 else lerpColor(c1, c2, (target - t1) / span)
                }
            }
            if (target < pts.first().first) pts.first().second else pts.last().second
        }
    }
    val a1 = scaleFor("accent1") ?: return null
    val a2 = scaleFor("accent2") ?: a1
    val n1 = scaleFor("neutral1") ?: return null
    val n2 = scaleFor("neutral2") ?: n1
    return MvPalette(a1, a2, n1, n2)
}

fun buildMvThemePair(p: MvPalette, dark: Boolean): Pair<ColorScheme, MvExtendedColors> {
    return if (dark) {
        val (primary, onPrimary) = bestDarkButtonPrimary(p)
        val s0 = p.n1(4)
        val s1 = p.n1(9)
        val s2 = p.n1(14)
        val s3 = p.n1(19)
        val s4 = p.n1(24)
        val s5 = p.n1(29)
        val outlineVar = p.n2(24)
        val scheme = darkColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = p.a1(18),
            onPrimaryContainer = p.a1(84),
            secondary = p.a2(76),
            onSecondary = Color(0xFF07111F),
            secondaryContainer = p.a2(20),
            onSecondaryContainer = p.a2(90),
            tertiary = Color(0xFF22D3EE),
            onTertiary = Color(0xFF04232B),
            tertiaryContainer = Color(0xFF0D2F3B),
            onTertiaryContainer = Color(0xFFA5F3FC),
            error = Color(0xFFF43F5E),
            onError = Color.White,
            errorContainer = Color(0xFF381320),
            onErrorContainer = Color(0xFFFDA4AF),
            background = s0,
            onBackground = p.n1(96),
            surface = s0,
            onSurface = p.n1(96),
            surfaceVariant = s2,
            onSurfaceVariant = p.n2(72),
            surfaceContainerLowest = s0,
            surfaceContainerLow = s1,
            surfaceContainer = s2,
            surfaceContainerHigh = s3,
            surfaceContainerHighest = s4,
            outline = p.n2(36),
            outlineVariant = outlineVar
        )
        val ext = MvExtendedColors(
            isDark = true,
            primaryBright = p.a1(68),
            primaryDeep = p.a1(46),
            cyan = Color(0xFF22D3EE),
            cyanContainer = Color(0xFF0D2F3B),
            violet = Color(0xFF818CF8),
            violetContainer = Color(0xFF1E2146),
            emerald = Color(0xFF10B981),
            emeraldContainer = Color(0xFF0A2E25),
            amber = Color(0xFFF59E0B),
            amberContainer = Color(0xFF33250B),
            rose = Color(0xFFF43F5E),
            roseContainer = Color(0xFF381320),
            warning = Color(0xFFF59E0B),
            warningContainer = Color(0xFF33250B),
            surface0 = s0,
            surface1 = s1,
            surface2 = s2,
            surface3 = s3,
            surface4 = s4,
            surface5 = s5,
            outlineVariant = outlineVar,
            topHighlight = Color.White.copy(alpha = 0.09f),
            glassBg = p.n1(10).copy(alpha = 0.72f)
        )
        scheme to ext
    } else {
        val primary = p.a1(46)
        val onPrimary = contrastTextColor(primary)
        val s0 = p.n1(97)
        val s1 = Color.White
        val s2 = p.n1(94)
        val s3 = p.n1(90)
        val s4 = p.n1(87)
        val s5 = p.n1(84)
        val outlineVar = p.n2(86)
        val scheme = lightColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = p.a1(93),
            onPrimaryContainer = p.a1(30),
            secondary = p.a2(42),
            onSecondary = Color.White,
            secondaryContainer = p.a2(92),
            onSecondaryContainer = p.a2(18),
            tertiary = Color(0xFF0891B2),
            onTertiary = Color.White,
            tertiaryContainer = Color(0xFFE0F7FA),
            onTertiaryContainer = Color(0xFF0E4D5C),
            error = Color(0xFFE11D48),
            onError = Color.White,
            errorContainer = Color(0xFFFFE4E6),
            onErrorContainer = Color(0xFF9F1239),
            background = s0,
            onBackground = p.n1(9),
            surface = s0,
            onSurface = p.n1(9),
            surfaceVariant = s2,
            onSurfaceVariant = p.n2(38),
            surfaceContainerLowest = s1,
            surfaceContainerLow = s1,
            surfaceContainer = s2,
            surfaceContainerHigh = s3,
            surfaceContainerHighest = s4,
            outline = p.n2(72),
            outlineVariant = outlineVar
        )
        val ext = MvExtendedColors(
            isDark = false,
            primaryBright = p.a1(56),
            primaryDeep = p.a1(36),
            cyan = Color(0xFF0891B2),
            cyanContainer = Color(0xFFE0F7FA),
            violet = Color(0xFF6366F1),
            violetContainer = Color(0xFFEEF2FF),
            emerald = Color(0xFF059669),
            emeraldContainer = Color(0xFFD1FAE5),
            amber = Color(0xFFD97706),
            amberContainer = Color(0xFFFEF3C7),
            rose = Color(0xFFE11D48),
            roseContainer = Color(0xFFFFE4E6),
            warning = Color(0xFFD97706),
            warningContainer = Color(0xFFFEF3C7),
            surface0 = s0,
            surface1 = s1,
            surface2 = s2,
            surface3 = s3,
            surface4 = s4,
            surface5 = s5,
            outlineVariant = outlineVar,
            topHighlight = Color.White.copy(alpha = 0.85f),
            glassBg = Color.White.copy(alpha = 0.78f)
        )
        scheme to ext
    }
}

private val MvTypography = Typography(
    headlineSmall = TextStyle(fontSize = 21.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp),
    titleLarge = TextStyle(fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.2).sp),
    titleMedium = TextStyle(fontSize = 15.5.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
    titleSmall = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 14.5.sp, lineHeight = 21.sp, fontWeight = FontWeight.Normal),
    bodyMedium = TextStyle(fontSize = 13.5.sp, lineHeight = 20.sp, fontWeight = FontWeight.Normal),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 17.sp, fontWeight = FontWeight.Normal),
    labelLarge = TextStyle(fontSize = 13.5.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold),
    labelSmall = TextStyle(fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.SemiBold, fontFamily = FontFamily.SansSerif)
)

@Composable
fun MagicV2RayTheme(
    prefs: MvAppearancePrefs,
    hasWallpaper: Boolean,
    isRtl: Boolean,
    onChromeChanged: (Int, Boolean) -> Unit,
    content: @Composable () -> Unit
) {
    val ctx = LocalContext.current
    val sysDark = (ctx.applicationContext.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    val dark = prefs.theme == "dark" || (prefs.theme == "system" && sysDark)

    val pal = remember(prefs, dark, hasWallpaper) {
        val sysOk = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
        when {
            hasWallpaper && prefs.bgTheme && prefs.bgSeed.isNotEmpty() -> paletteFromSeed(prefs.bgSeed)
            prefs.color == "system" && sysOk -> systemPalette(ctx) ?: paletteFromSeed(MV_DEFAULT_SEED)
            prefs.color == "custom" -> paletteFromSeed(prefs.seed)
            else -> paletteFromSeed(MV_DEFAULT_SEED)
        }
    }

    val (colorScheme, ext) = remember(pal, dark, hasWallpaper, prefs.bgDim) {
        val pair = buildMvThemePair(pal, dark)
        if (!hasWallpaper) pair
        else {
            val s1 = pair.second.surface1.copy(alpha = if (dark) 0.78f else 0.86f)
            val s2 = pair.second.surface2.copy(alpha = if (dark) 0.78f else 0.86f)
            val s3 = pair.second.surface3.copy(alpha = if (dark) 0.82f else 0.90f)
            pair.first.copy(
                surfaceContainerLow = s1,
                surfaceContainer = s2,
                surfaceContainerHigh = s3
            ) to pair.second.copy(surface1 = s1, surface2 = s2, surface3 = s3)
        }
    }

    val bgArgb = ext.surface0.toArgb()
    SideEffect {
        onChromeChanged(bgArgb, !dark)
    }

    val dir = if (isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    CompositionLocalProvider(
        LocalMvColors provides ext,
        LocalLayoutDirection provides dir
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = MvTypography,
            content = content
        )
    }
}
