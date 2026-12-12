package bg.anastasov.tsenomer.ui

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import bg.anastasov.tsenomer.R
import bg.anastasov.tsenomer.data.Trend

val Prata = FontFamily(Font(R.font.prata, FontWeight.Normal))
val Golos = FontFamily(
    Font(R.font.golos, FontWeight.Normal),
    Font(R.font.golos, FontWeight.Medium),
    Font(R.font.golos, FontWeight.SemiBold),
    Font(R.font.golos, FontWeight.Bold)
)
val Unbounded = FontFamily(
    Font(R.font.unbounded, FontWeight.Medium),
    Font(R.font.unbounded, FontWeight.Bold),
    Font(R.font.unbounded, FontWeight.ExtraBold)
)
val Oswald = FontFamily(
    Font(R.font.oswald, FontWeight.Medium),
    Font(R.font.oswald, FontWeight.Bold)
)
val Manrope = FontFamily(
    Font(R.font.manrope, FontWeight.Normal),
    Font(R.font.manrope, FontWeight.Medium),
    Font(R.font.manrope, FontWeight.SemiBold),
    Font(R.font.manrope, FontWeight.Bold),
    Font(R.font.manrope, FontWeight.ExtraBold)
)
val Mono = FontFamily(Font(R.font.jetbrains, FontWeight.Medium))
val Onest = FontFamily(
    Font(R.font.onest, FontWeight.Normal),
    Font(R.font.onest, FontWeight.Medium),
    Font(R.font.onest, FontWeight.Bold)
)

/** One full look of the app. "c" = Спокоен (variant C), "b" = Етикет (variant B). */
@Immutable
data class Skin(
    val id: String,
    val dark: Boolean,
    val bg: Color,
    val surface: Color,       // cards / list background
    val soft: Color,          // round icon buttons, dividers
    val text: Color,
    val muted: Color,
    val ink: Color,           // borders + hard shadows (B), hero (C)
    val onInk: Color,
    val inkMuted: Color,
    val accent: Color,        // main action button
    val onAccent: Color,
    val heroLine: Color,
    val downText: Color, val downDot: Color, val downBg: Color,
    val upText: Color, val upDot: Color, val upBg: Color,
    val sameText: Color, val sameDot: Color, val sameBg: Color,
    val display: FontFamily,
    val body: FontFamily,
    val border: Dp,           // 0 for C, 2dp for B
    val shadow: Dp,           // hard offset shadow for B
    val edge: Color = Color.Unspecified,   // border colour when it isn't ink (D)
    val hero: Color = ink,    // highlighted blocks (hero card, chart card)
    val onHero: Color = onInk,
    val heroMuted: Color = inkMuted,
) {
    val isTag get() = id == "b"
    val isNight get() = id == "d"
    fun trendText(t: Trend) = when (t) { Trend.DOWN -> downText; Trend.UP -> upText; Trend.SAME -> sameText }
    fun trendDot(t: Trend) = when (t) { Trend.DOWN -> downDot; Trend.UP -> upDot; Trend.SAME -> sameDot }
    fun trendBg(t: Trend) = when (t) { Trend.DOWN -> downBg; Trend.UP -> upBg; Trend.SAME -> sameBg }
}

object Skins {
    val calmLight = Skin(
        id = "c", dark = false,
        bg = Color(0xFFFBF7F2), surface = Color.White, soft = Color(0xFFEFE7DC),
        text = Color(0xFF1F2A2A), muted = Color(0xFF5C6767),
        ink = Color(0xFF0F4C4A), onInk = Color(0xFFFBF7F2), inkMuted = Color(0xFFA9D4CF),
        accent = Color(0xFFE2703A), onAccent = Color.White, heroLine = Color(0xFFA9D4CF),
        downText = Color(0xFF0F4C4A), downDot = Color(0xFF2E8C86), downBg = Color(0xFFD6ECE9),
        upText = Color(0xFFB4461A), upDot = Color(0xFFE2703A), upBg = Color(0xFFFBE0D3),
        sameText = Color(0xFF5C6767), sameDot = Color(0xFFC9C2B6), sameBg = Color(0xFFEFE7DC),
        display = Prata, body = Golos, border = 0.dp, shadow = 0.dp
    )
    val calmDark = calmLight.copy(
        dark = true,
        bg = Color(0xFF0D1615), surface = Color(0xFF16211F), soft = Color(0xFF223130),
        text = Color(0xFFEDE6DC), muted = Color(0xFF9FB0AD),
        ink = Color(0xFF0F4C4A), onInk = Color(0xFFFBF7F2), inkMuted = Color(0xFFA9D4CF),
        downText = Color(0xFF7CCFC6), downDot = Color(0xFF3FA9A1), downBg = Color(0xFF16403D),
        upText = Color(0xFFF2A07A), upDot = Color(0xFFE2703A), upBg = Color(0xFF4A2618),
        sameText = Color(0xFF9FB0AD), sameDot = Color(0xFF5E6B69), sameBg = Color(0xFF223130)
    )
    val tagLight = Skin(
        id = "b", dark = false,
        bg = Color(0xFFF3EEE4), surface = Color.White, soft = Color(0xFFECE6DA),
        text = Color(0xFF1B1B1B), muted = Color(0xFF5E5A52),
        ink = Color(0xFF1B1B1B), onInk = Color(0xFFF3EEE4), inkMuted = Color(0xFFCFC8BA),
        accent = Color(0xFFFFD23F), onAccent = Color(0xFF1B1B1B), heroLine = Color(0xFFFFD23F),
        downText = Color(0xFF14532D), downDot = Color(0xFF1E7A46), downBg = Color(0xFFC8F0D4),
        upText = Color(0xFF8A1020), upDot = Color(0xFFD7263D), upBg = Color(0xFFFFD6D9),
        sameText = Color(0xFF3D3A34), sameDot = Color(0xFF9A948A), sameBg = Color(0xFFECE6DA),
        display = Unbounded, body = Onest, border = 2.dp, shadow = 4.dp,
        hero = Color.White, onHero = Color(0xFF1B1B1B), heroMuted = Color(0xFF5E5A52)
    )
    val tagDark = tagLight.copy(
        dark = true,
        bg = Color(0xFF151412), surface = Color(0xFF221F1B), soft = Color(0xFF2E2A24),
        text = Color(0xFFF3EEE4), muted = Color(0xFFB8B0A2),
        ink = Color(0xFFF3EEE4), onInk = Color(0xFF151412), inkMuted = Color(0xFF5E5A52),
        downText = Color(0xFFA6EBBE), downDot = Color(0xFF3FBF73), downBg = Color(0xFF1C3A27),
        upText = Color(0xFFFFB3B9), upDot = Color(0xFFFF5A6B), upBg = Color(0xFF4A1C22),
        sameText = Color(0xFFD9D2C4), sameDot = Color(0xFF8A847A), sameBg = Color(0xFF2E2A24),
        hero = Color(0xFF221F1B), onHero = Color(0xFFF3EEE4), heroMuted = Color(0xFFB8B0A2)
    )

    val nightDark = Skin(
        id = "d", dark = true,
        bg = Color(0xFF020930), surface = Color(0x12F2F2F2), soft = Color(0x1FF2F2F2),
        text = Color(0xFFF2F2F2), muted = Color(0xFFB9BCCB),
        ink = Color(0xFFF2F2F2), onInk = Color(0xFF020930), inkMuted = Color(0xFFB9BCCB),
        accent = Color(0xFFFF5A1F), onAccent = Color(0xFF020930), heroLine = Color(0xFFFF5A1F),
        downText = Color(0xFFFF7A45), downDot = Color(0xFFFF5A1F), downBg = Color(0x33FF5A1F),
        upText = Color(0xFFB9BCCB), upDot = Color(0xFF8C93B8), upBg = Color(0x1FF2F2F2),
        sameText = Color(0xFF8C93B8), sameDot = Color(0xFF4A5180), sameBg = Color(0x14F2F2F2),
        display = Oswald, body = Manrope, border = 1.dp, shadow = 0.dp,
        edge = Color(0x1FF2F2F2), hero = Color(0xFF0B1550), onHero = Color(0xFFF2F2F2), heroMuted = Color(0xFFB9BCCB)
    )
    val nightLight = nightDark.copy(
        dark = false,
        bg = Color(0xFFF2F2F2), surface = Color.White, soft = Color(0xFFE4E5EC),
        text = Color(0xFF020930), muted = Color(0xFF4A5070),
        ink = Color(0xFF020930), onInk = Color(0xFFF2F2F2), inkMuted = Color(0xFFB9BCCB),
        downText = Color(0xFFC63E0C), downDot = Color(0xFFFF5A1F), downBg = Color(0x26FF5A1F),
        upText = Color(0xFF4A5070), upDot = Color(0xFF8C93B8), upBg = Color(0xFFE4E5EC),
        sameText = Color(0xFF6A7090), sameDot = Color(0xFFB9BCCB), sameBg = Color(0xFFECEDF2),
        edge = Color(0x1F020930), hero = Color(0xFF020930), onHero = Color(0xFFF2F2F2), heroMuted = Color(0xFFB9BCCB)
    )

    fun pick(id: String, dark: Boolean) = when {
        id == "d" && dark -> nightDark
        id == "d" -> nightLight
        id == "b" && dark -> tagDark
        id == "b" -> tagLight
        dark -> calmDark
        else -> calmLight
    }
}

val LocalSkin = staticCompositionLocalOf { Skins.calmLight }
