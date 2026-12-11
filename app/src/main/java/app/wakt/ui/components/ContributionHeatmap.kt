package app.wakt.ui.components

import androidx.compose.ui.res.stringResource
import app.wakt.R
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.background
import app.wakt.core.designsystem.theme.WaktTheme
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/**
 * 53-week contribution grid drawn on one Canvas (~370 rounded rects): a single draw node, so
 * horizontal scrolling only translates a cached layer. Opens scrolled to the current week.
 */
@Composable
fun ContributionHeatmap(
    levels: Map<LocalDate, Int>,
    today: LocalDate,
    selected: LocalDate?,
    onDayClick: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
    cell: Dp = 14.dp,
    gap: Dp = 3.dp,
) {
    val grid = remember(today) { HeatmapGrid(today) }
    val palette = WaktTheme.colors.heatmap
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
    val selectedColor = MaterialTheme.colorScheme.onSurface
    val todayColor = MaterialTheme.colorScheme.primary
    val heatmapDescription = stringResource(R.string.cd_heatmap)
    val months = remember(grid) { grid.monthLabels().map { (col, m) -> col to m.getDisplayName(TextStyle.SHORT, app.wakt.core.i18n.L10n.locale) } }
    val onClick by rememberUpdatedState(onDayClick)
    val scroll = rememberScrollState()
    LaunchedEffect(grid, scroll.maxValue) { if (scroll.maxValue > 0) scroll.scrollTo(scroll.maxValue) }

    val header = 18.dp
    val pitch = cell + gap
    Row(modifier) {
        // Fixed weekday gutter (GitHub shows Mon / Wed / Fri).
        Column(Modifier.padding(top = header, end = 6.dp), verticalArrangement = Arrangement.spacedBy(gap)) {
            listOf("", stringResource(R.string.dow_mon), "", stringResource(R.string.dow_wed), "", stringResource(R.string.dow_fri), "").forEach {
                Box(Modifier.height(cell), contentAlignment = Alignment.CenterStart) { Text(it, style = labelStyle) }
            }
        }
        Box(Modifier.horizontalScroll(scroll)) {
            val density = LocalDensity.current
            Canvas(
                Modifier
                    .size(width = pitch * grid.weeks, height = header + pitch * 7)
                    .semantics { contentDescription = heatmapDescription }
                    .pointerInput(grid) {
                        val pitchPx = pitch.toPx()
                        val headerPx = header.toPx()
                        detectTapGestures { o ->
                            val col = (o.x / pitchPx).toInt()
                            val row = ((o.y - headerPx) / pitchPx).toInt()
                            if (o.y >= headerPx) grid.dateAt(col, row)?.let(onClick)
                        }
                    },
            ) {
                val cellPx = cell.toPx()
                val pitchPx = pitch.toPx()
                val headerPx = header.toPx()
                val radius = CornerRadius(with(density) { 3.dp.toPx() })
                months.forEach { (col, name) ->
                    drawText(measurer, name, topLeft = Offset(col * pitchPx, 0f), style = labelStyle)
                }
                for (col in 0 until grid.weeks) for (row in 0..6) {
                    val date = grid.dateAt(col, row) ?: continue
                    val topLeft = Offset(col * pitchPx, headerPx + row * pitchPx)
                    drawRoundRect(palette[(levels[date] ?: 0).coerceIn(0, 4)], topLeft, Size(cellPx, cellPx), radius)
                    if (date == today) {
                        drawRoundRect(todayColor, topLeft, Size(cellPx, cellPx), radius, style = Stroke(1.dp.toPx()))
                    }
                }
                selected?.let(grid::position)?.let { (col, row) ->
                    val inset = 1.dp.toPx()
                    drawRoundRect(
                        selectedColor,
                        Offset(col * pitchPx - inset, headerPx + row * pitchPx - inset),
                        Size(cellPx + inset * 2, cellPx + inset * 2),
                        radius, style = Stroke(2.dp.toPx()),
                    )
                }
            }
        }
    }
}

/** Same corner as the Canvas tiles, so legend, strips and grid read as one system. */
private val TileShape = RoundedCornerShape(3.dp)

/** "Less ▢▢▢▢▢ More" legend. */
@Composable
fun HeatmapLegend(modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(stringResource(R.string.less), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        WaktTheme.colors.heatmap.forEach {
            Box(Modifier.padding(horizontal = 1.dp).size(12.dp).clip(TileShape).background(it))
        }
        Text(stringResource(R.string.more), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** 7-day strip for squad member cards. */
@Composable
fun MiniHeatmapStrip(levels: List<Int>, modifier: Modifier = Modifier, cell: Dp = 12.dp) {
    val palette = WaktTheme.colors.heatmap
    val description = stringResource(R.string.cd_last_7, levels.joinToString())
    Row(modifier.semantics { contentDescription = description }, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        levels.takeLast(7).forEach { level ->
            Box(Modifier.width(cell).height(cell).clip(TileShape).background(palette[level.coerceIn(0, 4)]))
        }
    }
}
