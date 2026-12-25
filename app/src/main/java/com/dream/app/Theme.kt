package com.dream.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.pow

data class Palette(
    val primary: Color,
    val secondary: Color,
    val accent: Color,
    val background: Color,
    val surface: Color,
    val text: Color,
    val icon: Color,
    val button: Color,
    val navSelected: Color,
    val search: Color,
    val onButton: Color
)

data class UiPrefs(
    val tagScale: Float = 1f,
    val preview: Int = 1,
    val crop: Boolean = true,
    val grid: Boolean = false,
    val reduceMotion: Boolean = false
)

fun defaultPalette(dark: Boolean): Palette = if (dark) Palette(
    primary = Color(0xFF7EE0C6),
    secondary = Color(0xFF9AA7B8),
    accent = Color(0xFFE7C36A),
    background = Color(0xFF07080D),
    surface = Color(0xFF141821),
    text = Color(0xFFF4F1EA),
    icon = Color(0xFFE7E4DC),
    button = Color(0xFF7EE0C6),
    navSelected = Color(0xFF7EE0C6),
    search = Color(0xFF1C2230),
    onButton = Color(0xFF07211A)
) else Palette(
    primary = Color(0xFF0F766E),
    secondary = Color(0xFF526272),
    accent = Color(0xFF8A5A10),
    background = Color(0xFFF4F1EA),
    surface = Color(0xFFFFFCF7),
    text = Color(0xFF16181D),
    icon = Color(0xFF1C2430),
    button = Color(0xFF0F766E),
    navSelected = Color(0xFF0F766E),
    search = Color(0xFFFFFFFF),
    onButton = Color(0xFFF7FFFC)
)

private fun channel(v: Float): Double {
    val x = v.toDouble()
    return if (x <= 0.03928) x / 12.92 else ((x + 0.055) / 1.055).pow(2.4)
}

fun luminance(c: Color): Double =
    0.2126 * channel(c.red) + 0.7152 * channel(c.green) + 0.0722 * channel(c.blue)

fun contrastText(bg: Color): Color = if (luminance(bg) > 0.55) Color(0xFF121418) else Color(0xFFF7F4EE)

fun contrastRatio(a: Color, b: Color): Double {
    val l1 = luminance(a)
    val l2 = luminance(b)
    val hi = maxOf(l1, l2)
    val lo = minOf(l1, l2)
    return (hi + 0.05) / (lo + 0.05)
}

fun ensureContrast(bg: Color, fg: Color): Color =
    if (contrastRatio(bg, fg) >= 4.5) fg else contrastText(bg)

fun Palette.withOverrides(): Palette {
    fun pick(key: String, fallback: Color) = Store.color(key)?.let { Color(it) } ?: fallback
    val p = copy(
        primary = pick("primary", primary),
        secondary = pick("secondary", secondary),
        accent = pick("accent", accent),
        background = pick("background", background),
        surface = pick("surface", surface),
        text = pick("text", text),
        icon = pick("icon", icon),
        button = pick("button", button),
        navSelected = pick("nav", navSelected),
        search = pick("search", search),
        onButton = pick("onButton", onButton)
    )
    return p.copy(
        text = ensureContrast(p.background, p.text),
        onButton = ensureContrast(p.button, p.onButton),
        icon = ensureContrast(p.background, p.icon)
    )
}

val LocalPalette = staticCompositionLocalOf { defaultPalette(true) }
val LocalUi = staticCompositionLocalOf { UiPrefs() }

@Composable
fun TalegramTheme(content: @Composable () -> Unit) {
    val mode = Store.themeMode
    val dark = when (mode) {
        "light" -> false
        "dark" -> true
        else -> isSystemInDarkTheme()
    }
    val pal = defaultPalette(dark).withOverrides()
    val ui = UiPrefs(
        tagScale = Store.tagScale,
        preview = Store.previewSize,
        crop = Store.previewCrop,
        grid = Store.channelGrid,
        reduceMotion = android.provider.Settings.Global.getFloat(
            LocalContext.current.contentResolver,
            android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        ) == 0f
    )
    val scheme = if (luminance(pal.background) < 0.4) {
        darkColorScheme(
            primary = pal.button,
            onPrimary = pal.onButton,
            secondary = pal.secondary,
            background = pal.background,
            surface = pal.surface,
            onBackground = pal.text,
            onSurface = pal.text
        )
    } else {
        lightColorScheme(
            primary = pal.button,
            onPrimary = pal.onButton,
            secondary = pal.secondary,
            background = pal.background,
            surface = pal.surface,
            onBackground = pal.text,
            onSurface = pal.text
        )
    }
    val scale = ui.tagScale
    val type = Typography(
        headlineLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 34.sp, letterSpacing = (-0.6).sp),
        headlineMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 26.sp, letterSpacing = (-0.4).sp),
        titleMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 16.sp),
        bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
        bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 16.sp),
        labelLarge = TextStyle(fontWeight = FontWeight.Medium, fontSize = (14 * scale).sp),
        labelSmall = TextStyle(fontSize = (11 * scale).sp, lineHeight = (14 * scale).sp)
    )
    CompositionLocalProvider(LocalPalette provides pal, LocalUi provides ui) {
        MaterialTheme(
            colorScheme = scheme,
            typography = type,
            shapes = Shapes(
                extraSmall = RoundedCornerShape(10.dp),
                small = RoundedCornerShape(14.dp),
                medium = RoundedCornerShape(20.dp),
                large = RoundedCornerShape(28.dp)
            ),
            content = content
        )
    }
}

@Composable
fun Modifier.glass(shape: Shape = RoundedCornerShape(22.dp)): Modifier {
    val pal = LocalPalette.current
    val lift = if (luminance(pal.background) > 0.5) 0.55f else 0.10f
    return this
        .shadow(8.dp, shape, clip = false)
        .clip(shape)
        .background(
            Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = lift),
                    pal.surface.copy(alpha = 0.86f)
                )
            )
        )
        .border(1.dp, pal.text.copy(alpha = 0.14f), shape)
}

@Composable
fun GlassBox(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(22.dp),
    content: @Composable BoxScope.() -> Unit
) {
    Box(modifier.glass(shape), content = content)
}
