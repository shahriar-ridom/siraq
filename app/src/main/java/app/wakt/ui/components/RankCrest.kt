package app.wakt.ui.components

import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.wakt.R
import app.wakt.core.designsystem.theme.WaktTheme
import app.wakt.core.i18n.L10n
import app.wakt.domain.model.Division
import app.wakt.domain.model.RankTier
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

val RankTier.displayName: String
    get() = L10n.str(
        when (this) {
            RankTier.SALIK -> R.string.tier_salik
            RankTier.MURABIT -> R.string.tier_murabit
            RankTier.MUSALLI -> R.string.tier_musalli
            RankTier.MUHSIN -> R.string.tier_muhsin
            RankTier.SABIQUN -> R.string.tier_sabiqun
            RankTier.MUTTAQI -> R.string.tier_muttaqi
        },
    )

/** The English meaning, e.g. "Seeker" for Salik. */
val RankTier.meaning: String
    get() = L10n.str(
        when (this) {
            RankTier.SALIK -> R.string.tier_meaning_salik
            RankTier.MURABIT -> R.string.tier_meaning_murabit
            RankTier.MUSALLI -> R.string.tier_meaning_musalli
            RankTier.MUHSIN -> R.string.tier_meaning_muhsin
            RankTier.SABIQUN -> R.string.tier_meaning_sabiqun
            RankTier.MUTTAQI -> R.string.tier_meaning_muttaqi
        },
    )

/** One line on what the tier stands for. */
val RankTier.description: String
    get() = L10n.str(
        when (this) {
            RankTier.SALIK -> R.string.tier_desc_salik
            RankTier.MURABIT -> R.string.tier_desc_murabit
            RankTier.MUSALLI -> R.string.tier_desc_musalli
            RankTier.MUHSIN -> R.string.tier_desc_muhsin
            RankTier.SABIQUN -> R.string.tier_desc_sabiqun
            RankTier.MUTTAQI -> R.string.tier_desc_muttaqi
        },
    )

/** The top tier wears the Prestige badge: gold sweep and a halo ring. */
val RankTier.isPrestige: Boolean get() = this == RankTier.MUTTAQI

/** "Salik III" in the app's language. */
val app.wakt.domain.model.Rank.title: String get() = L10n.str(R.string.rank_name, tier.displayName, division.label)

/*
 * Rank badges. Each tier has its own Islamic motif, and the silhouette alone tells the tiers
 * apart at 22dp; the engraved detail only appears from 36dp up.
 *   Salik    hilal: a disc carrying the new crescent, the start of the path
 *   Murabit  ribat: the plan of a frontier fort, an octagon with four round towers, for guarding the prayer times
 *   Musalli  mihrab: the pointed prayer niche with a hanging lamp
 *   Muhsin   Rub el Hizb: two interlaced squares
 *   Sabiqun  shamsa: a twelve-point sun rosette with rays
 *   Muttaqi  khatam: a sixteen-point star in a gold sweep with a dotted halo (Prestige)
 */

private const val DETAIL_MIN_DP = 36f

@Composable
fun RankCrest(tier: RankTier, division: Division?, modifier: Modifier = Modifier, size: Dp = 40.dp) {
    val accent = WaktTheme.colors.rankAccent(tier)
    val onAccent = when {
        tier.isPrestige -> PrestigeInk
        accent.luminance() > 0.45f -> Color.Black.copy(alpha = 0.8f)
        else -> Color.White
    }
    val detailed = size.value >= DETAIL_MIN_DP
    Box(
        modifier.size(size).semantics { contentDescription = "${tier.displayName} ${division?.label.orEmpty()}, ${tier.meaning}" },
        contentAlignment = Alignment.Center,
    ) {
        // Own layer: when the crest glides between screens it is moved and scaled, not redrawn.
        Canvas(Modifier.fillMaxSize().graphicsLayer()) { drawBadge(tier, accent, onAccent, detailed) }
        Text(
            division?.label ?: tier.displayName.take(1),
            color = onAccent,
            fontWeight = FontWeight.Black,
            fontSize = (size.value * tier.numeralScale).sp,
            // The crescent and the lamp sit above the numeral, so it moves down to make room.
            modifier = when {
                !detailed -> Modifier
                tier == RankTier.MUSALLI -> Modifier.offset(y = size * 0.12f)
                tier == RankTier.SALIK -> Modifier.offset(y = size * 0.08f)
                else -> Modifier
            },
        )
    }
}

private val RankTier.numeralScale: Float
    get() = when (this) {
        RankTier.MUHSIN, RankTier.SABIQUN -> 0.27f
        RankTier.MUTTAQI -> 0.24f
        else -> 0.30f
    }

private fun DrawScope.drawBadge(tier: RankTier, accent: Color, ink: Color, detailed: Boolean) {
    val c = center
    val r = size.minDimension / 2
    val hair = (r * 0.045f).coerceAtLeast(1f)
    val engrave = Stroke(width = hair, join = StrokeJoin.Round)
    val engraveColor = ink.copy(alpha = 0.32f)

    val silhouette: Path = when (tier) {
        RankTier.SALIK -> circlePath(c, r * 0.96f)
        RankTier.MURABIT -> ribat(c, r)
        RankTier.MUSALLI -> mihrab(Rect(c.x - r * 0.78f, c.y - r, c.x + r * 0.78f, c.y + r * 0.98f))
        RankTier.MUHSIN -> star(c, r, r * 0.765f, 8, -PI / 2)
        RankTier.SABIQUN -> star(c, r, r * 0.80f, 12, -PI / 2)
        RankTier.MUTTAQI -> star(c, r * 0.90f, r * 0.80f, 16, -PI / 2)
    }

    if (tier.isPrestige) {
        // Halo glow and a ring of sixteen beads just outside the star.
        drawCircle(Brush.radialGradient(listOf(accent.copy(alpha = 0.45f), Color.Transparent), c, r), r)
        if (detailed) for (i in 0 until 16) {
            val a = -PI / 2 + (i + 0.5) * PI / 8
            drawCircle(PrestigeLight.copy(alpha = 0.85f), hair * 0.9f, Offset(c.x + r * 0.97f * cos(a).toFloat(), c.y + r * 0.97f * sin(a).toFloat()))
        }
    }

    // Metal: lit from the top-left, deeper toward the bottom-right.
    val metal = if (tier.isPrestige) {
        Brush.sweepGradient(listOf(accent, PrestigeLight, accent, PrestigeDeep, accent, PrestigeLight, accent), c)
    } else {
        Brush.linearGradient(
            listOf(lerp(accent, Color.White, 0.28f), accent, lerp(accent, Color.Black, 0.22f)),
            start = Offset(c.x - r, c.y - r), end = Offset(c.x + r, c.y + r),
        )
    }
    drawPath(silhouette, metal)
    drawPath(silhouette, lerp(accent, Color.Black, 0.35f).copy(alpha = 0.6f), style = Stroke(hair))

    if (!detailed) {
        if (tier.isPrestige) {
            drawPath(silhouette, PrestigeLight, style = Stroke(hair * 1.4f))
            drawCircle(lerp(PrestigeLight, accent, 0.3f), r * 0.46f, c)
        }
        return
    }

    when (tier) {
        RankTier.SALIK -> {
            drawCircle(engraveColor, r * 0.80f, c, style = engrave)
            // Waxing crescent hugging the upper rim.
            val moon = Path().apply {
                op(circlePath(Offset(c.x, c.y - r * 0.52f), r * 0.17f), circlePath(Offset(c.x + r * 0.07f, c.y - r * 0.57f), r * 0.145f), PathOperation.Difference)
            }
            drawPath(moon, ink.copy(alpha = 0.55f))
        }
        RankTier.MURABIT -> {
            // Inner wall, and a ring engraved on each of the four towers.
            drawPath(polygon(c, r * 0.52f, 8, -PI / 2 + PI / 8), engraveColor, style = engrave)
            for (i in 0 until 4) {
                val a = -PI / 4 + i * PI / 2
                drawCircle(engraveColor, r * 0.10f, Offset(c.x + RIBAT_TOWER * r * cos(a).toFloat(), c.y + RIBAT_TOWER * r * sin(a).toFloat()), style = engrave)
            }
        }
        RankTier.MUSALLI -> {
            drawPath(mihrab(Rect(c.x - r * 0.56f, c.y - r * 0.70f, c.x + r * 0.56f, c.y + r * 0.80f)), engraveColor, style = engrave)
            // Hanging lamp under the apex.
            drawLine(engraveColor, Offset(c.x, c.y - r * 0.70f), Offset(c.x, c.y - r * 0.56f), hair)
            drawCircle(ink.copy(alpha = 0.55f), r * 0.06f, Offset(c.x, c.y - r * 0.50f))
        }
        RankTier.MUHSIN -> {
            // The two squares of the Rub el Hizb, engraved where they cross.
            drawPath(polygon(c, r * 0.70f, 4, -PI / 2), engraveColor, style = engrave)
            drawPath(polygon(c, r * 0.70f, 4, -PI / 4), engraveColor, style = engrave)
            drawCircle(engraveColor, r * 0.42f, c, style = engrave)
        }
        RankTier.SABIQUN -> {
            drawCircle(engraveColor, r * 0.50f, c, style = engrave)
            for (i in 0 until 12) {
                val a = -PI / 2 + i * PI / 6
                val dir = Offset(cos(a).toFloat(), sin(a).toFloat())
                drawLine(engraveColor, c + dir * (r * 0.56f), c + dir * (r * 0.74f), hair)
            }
        }
        RankTier.MUTTAQI -> {
            drawPath(silhouette, PrestigeLight, style = Stroke(hair * 1.4f))
            drawPath(star(c, r * 0.62f, r * 0.62f * 0.765f, 8, -PI / 2), PrestigeDeep.copy(alpha = 0.55f), style = engrave)
            // Calm medallion so the numeral reads over the sweep.
            drawCircle(Brush.radialGradient(listOf(PrestigeLight, lerp(PrestigeLight, accent, 0.45f)), c, r * 0.40f), r * 0.40f, c)
            drawCircle(PrestigeDeep.copy(alpha = 0.6f), r * 0.40f, c, style = engrave)
        }
    }
}

private fun circlePath(c: Offset, r: Float) = Path().apply { addOval(Rect(c, r)) }

private fun polygon(c: Offset, r: Float, n: Int, rotation: Double) = Path().apply {
    for (i in 0 until n) {
        val a = rotation + i * 2 * PI / n
        val p = Offset(c.x + r * cos(a).toFloat(), c.y + r * sin(a).toFloat())
        if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
    }
    close()
}

private fun star(c: Offset, outer: Float, inner: Float, points: Int, rotation: Double) = Path().apply {
    for (i in 0 until points * 2) {
        val rr = if (i % 2 == 0) outer else inner
        val a = rotation + i * PI / points
        val p = Offset(c.x + rr * cos(a).toFloat(), c.y + rr * sin(a).toFloat())
        if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
    }
    close()
}

private const val RIBAT_TOWER = 0.76f

/** Plan of a ribat: an octagonal keep with a round tower on each diagonal. */
private fun ribat(c: Offset, r: Float) = Path().apply {
    val towerR = r * 0.24f
    op(this, polygon(c, r * 0.72f, 8, -PI / 2 + PI / 8), PathOperation.Union)
    for (i in 0 until 4) {
        val a = -PI / 4 + i * PI / 2
        val t = Offset(c.x + RIBAT_TOWER * r * cos(a).toFloat(), c.y + RIBAT_TOWER * r * sin(a).toFloat())
        op(this, circlePath(t, towerR), PathOperation.Union)
    }
}

/** Pointed arch over straight jambs, filling [b]. */
private fun mihrab(b: Rect) = Path().apply {
    val spring = b.top + b.height * 0.45f
    moveTo(b.left, b.bottom)
    lineTo(b.left, spring)
    cubicTo(b.left, spring - b.height * 0.25f, b.center.x - b.width * 0.12f, b.top + b.height * 0.08f, b.center.x, b.top)
    cubicTo(b.center.x + b.width * 0.12f, b.top + b.height * 0.08f, b.right, spring - b.height * 0.25f, b.right, spring)
    lineTo(b.right, b.bottom)
    close()
}

private val PrestigeLight = Color(0xFFFFF1B8)
private val PrestigeDeep = Color(0xFF9C7412)
private val PrestigeInk = Color(0xFF4A3600)
