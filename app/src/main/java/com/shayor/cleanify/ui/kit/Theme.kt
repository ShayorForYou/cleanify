package com.shayor.cleanify.ui.kit

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.spring
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.shayor.cleanify.R

/** Every colour in the app by its role. [glass], [rim] and [base] are gradients from top left to bottom right. */
private class Palette(
    val ink: Color, val onInk: Color, val muted: Color, val faint: Color, val hair: Color,
    val gold: Color, val goldLine: Color, val goldText: Color, val blue: Color, val blueText: Color, val mist: Color,
    val tile: Color, val chip: Color, val bar: Color, val track: Color, val shade: Color, val tileShadow: Float, val liftShadow: Float,
    val glass: List<Float>, val rim: List<Float>, val base: List<Color>, val glowBlue: Color, val glowGold: Color, val glowWhite: Color,
)

private val Day = Palette(
    ink = Color(0xFF0B0B0D), onInk = Color.White, muted = Color(0xFF5C626B), faint = Color(0xFF7B828C), hair = Color(0x140B0B0D),
    gold = Color(0xFFEDBE68), goldLine = Color(0xFFD9982A), goldText = Color(0xFF85590C), blue = Color(0xFF5B8BCB), blueText = Color(0xFF3A66A0),
    mist = Color(0xFFB9C3D0), tile = Color.White, chip = Color.White.copy(alpha = 0.45f), bar = Color.White.copy(alpha = 0.9f),
    track = Color.White.copy(alpha = 0.55f), shade = Color(0xFF3B4A5E), tileShadow = 0.10f, liftShadow = 0.20f,
    glass = listOf(0.50f, 0.34f, 0.22f), rim = listOf(0.95f, 0.35f, 0.70f),
    base = listOf(Color(0xFFD5DEE8), Color(0xFFE6E8EB), Color(0xFFDFDDD5)),
    glowBlue = Color(0xFF9DBFE6), glowGold = Color(0xD9D3A02F), glowWhite = Color(0xE6FFFFFF),
)

/** The same room after dark: the lights stay where they are and are turned down. */
private val Night = Palette(
    ink = Color(0xFFF1F3F6), onInk = Color(0xFF11161E), muted = Color(0xFFA6AEBA), faint = Color(0xFF89929F), hair = Color(0x1FFFFFFF),
    gold = Color(0xFFE5B65F), goldLine = Color(0xFFC98A20), goldText = Color(0xFFE9BE70), blue = Color(0xFF5B8BCB), blueText = Color(0xFF93B8EA),
    mist = Color(0xFF5D6979), tile = Color(0xFF29313C), chip = Color.White.copy(alpha = 0.09f), bar = Color.White.copy(alpha = 0.26f),
    track = Color.White.copy(alpha = 0.12f), shade = Color.Black, tileShadow = 0.28f, liftShadow = 0.45f,
    glass = listOf(0.115f, 0.075f, 0.05f), rim = listOf(0.26f, 0.07f, 0.15f),
    base = listOf(Color(0xFF0D131C), Color(0xFF12161D), Color(0xFF16140F)),
    glowBlue = Color(0xCC274A78), glowGold = Color(0x8C7A5310), glowWhite = Color(0x1F9FB4D0),
)

/** Reading a colour while drawing is enough to follow a theme change; only remembered colours need [dark] as a key. */
object Tone {
    var dark by mutableStateOf(false)
    private val now get() = if (dark) Night else Day

    val Ink get() = now.ink
    /** Text and icons on top of [Ink]. */
    val OnInk get() = now.onInk
    val Muted get() = now.muted
    val Faint get() = now.faint
    val Hair get() = now.hair
    val Gold get() = now.gold
    /** Text and icons on top of [Gold], which stays light in both themes. */
    val OnGold = Color(0xFF0B0B0D)
    val GoldLine get() = now.goldLine
    val GoldText get() = now.goldText
    val Blue get() = now.blue
    val BlueText get() = now.blueText
    val Mist get() = now.mist
    val Tile get() = now.tile
    val Chip get() = now.chip
    val Bar get() = now.bar
    val Track get() = now.track
    internal val Shade get() = now.shade
    internal val TileShadow get() = now.tileShadow
    internal val LiftShadow get() = now.liftShadow
    internal val Glass get() = now.glass
    internal val Rim get() = now.rim
    internal val Base get() = now.base
    internal val GlowBlue get() = now.glowBlue
    internal val GlowGold get() = now.glowGold
    internal val GlowWhite get() = now.glowWhite
}

private fun outfit(weight: Int) =
    Font(R.font.outfit, FontWeight(weight), variationSettings = FontVariation.Settings(FontVariation.weight(weight)))

private val Outfit = FontFamily(outfit(300), outfit(400), outfit(500))

private fun type(size: Float, weight: Int = 400, tracking: Float = 0f, line: Float = 1.3f) = TextStyle(
    fontFamily = Outfit,
    fontSize = size.sp,
    fontWeight = FontWeight(weight),
    letterSpacing = tracking.em,
    lineHeight = line.em,
    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
)

/** Sizes and weights only. Colour is added where the text is drawn, so it can follow the theme. */
object Type {
    val Hero = type(50f, 400, -0.035f, 1.1f)
    val Display = type(34f, 400, -0.03f, 1.15f)
    val Headline = type(24f, 400, -0.02f, 1.2f)
    val Large = type(17f, 400, -0.01f)
    val Title = type(14f)
    val Body = type(13f)
    val Meta = type(10.5f, 400, 0.005f)
    val Tiny = type(10f, 500, 0.01f)
}

object Motion {
    /** Fast start, long soft landing. Used for everything that enters. */
    val Out = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
    val InOut = CubicBezierEasing(0.65f, 0f, 0.35f, 1f)
    fun <T> soft() = spring<T>(dampingRatio = 0.86f, stiffness = 260f)
    fun <T> lively() = spring<T>(dampingRatio = 0.62f, stiffness = 420f)
}

/** Rounded rectangle whose curvature eases in, like the panels in modern device hardware. */
class Squircle(private val radius: Dp) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val half = size.minDimension / 2
        val r = with(density) { radius.toPx() }.coerceAtMost(half)
        if (r <= 0f) return Outline.Rectangle(androidx.compose.ui.geometry.Rect(0f, 0f, size.width, size.height))
        val e = (r * 1.5f).coerceAtMost(half).coerceAtLeast(r) // where the straight edge ends
        // Control distance chosen so the curve passes through the same diagonal point as a circular corner.
        val c = e * ((8f * 0.29289f * r / e - 1f) / 3f)
        val w = size.width
        val h = size.height
        return Outline.Generic(Path().apply {
            moveTo(e, 0f)
            lineTo(w - e, 0f); cubicTo(w - c, 0f, w, c, w, e)
            lineTo(w, h - e); cubicTo(w, h - c, w - c, h, w - e, h)
            lineTo(e, h); cubicTo(c, h, 0f, h - c, 0f, h - e)
            lineTo(0f, e); cubicTo(0f, c, c, 0f, e, 0f)
            close()
        })
    }

    override fun equals(other: Any?) = other is Squircle && other.radius == radius
    override fun hashCode() = radius.hashCode()
}

object Shapes {
    val Panel = Squircle(30.dp)
    val Card = Squircle(22.dp)
    val Row = Squircle(20.dp)
    val Tile = Squircle(14.dp)
    val Pill = Squircle(100.dp)
    val Chip = Squircle(7.dp)
    val Snippet = Squircle(11.dp)
}

@Composable
fun Label(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = Type.Body,
    color: Color = Tone.Ink,
    align: TextAlign = TextAlign.Start,
    maxLines: Int = 1,
) {
    BasicText(
        text = text,
        modifier = modifier,
        style = if (align == TextAlign.Start) style else style.copy(textAlign = align),
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        color = { color }, // read while drawing, so a colour animation never lays the text out again
    )
}
