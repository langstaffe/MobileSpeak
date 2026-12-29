package dev.mobilespeak.mobilespeak

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal fun NetworkGrade?.networkColor(p: AppPalette = Palette): Color = when (this) {
    NetworkGrade.GOOD -> if (p.dark) Color(0xFF3DBE78) else Color(0xFF087342)
    NetworkGrade.FAIR -> if (p.dark) Color(0xFFE9B44C) else Color(0xFF805B00)
    NetworkGrade.POOR -> if (p.dark) Color(0xFFFF375F) else Color(0xFFB31B38)
    null -> p.muted
}

internal fun NetworkGrade?.packetLossColor(p: AppPalette = Palette): Color = when (this) {
    NetworkGrade.FAIR -> if (p.dark) Color(0xFFFF8000) else Color(0xFFA34300)
    NetworkGrade.POOR -> if (p.original) Color(0xFF581C87) else if (p.dark) Color(0xFFD5A6FF) else Color(0xFF6E329D)
    else -> networkColor(p)
}

@Composable
internal fun NetworkQualityPanel(quality: NetworkQuality, modifier: Modifier = Modifier) {
    val density = LocalDensity.current
    val style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum")
    // Use resolved sp sizes so non-linear font scaling is reflected in both columns.
    val columnScale = with(density) { maxOf(1f, 16.sp.toDp().value / 16, 12.sp.toDp().value / 12) }
    val numberWidth = kotlin.math.ceil(123 * columnScale).dp
    // Keep two dp per sample. Only the axis labels scale, capped at 16 dp.
    val axisScale = with(density) { 12.sp.toDp().value.coerceIn(12f, 16f) / 12 }
    val chartWidth = 60.dp + kotlin.math.ceil(56 * axisScale).dp
    BoxWithConstraints(modifier.fillMaxWidth().padding(12.dp)) {
        if (maxWidth < numberWidth + chartWidth) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                NetworkNumbers(quality, style, Modifier.fillMaxWidth())
                NetworkChart(quality, Modifier.fillMaxWidth().height(64.dp))
            }
        } else {
            Row(Modifier.height(IntrinsicSize.Min), verticalAlignment = Alignment.Top) {
                NetworkNumbers(quality, style, Modifier.width(numberWidth))
                NetworkChart(quality, Modifier.weight(1f).fillMaxHeight())
            }
        }
    }
}

@Composable
private fun NetworkNumbers(quality: NetworkQuality, style: TextStyle, modifier: Modifier) {
    val colors = palette
    val locale = androidx.compose.ui.platform.LocalResources.current.configuration.locales[0]
    val latency = NetworkQuality.number(quality.rttMs, 0, 999.0, locale)
    val deviation = NetworkQuality.number(quality.deviationMs, 1, 999.9, locale)
    val loss = NetworkQuality.number(quality.packetLossPercent, 1, locale = locale)
    val (percentPrefix, percentSuffix) = percentAffixes(locale)
    val description = if (quality.rttMs == null) stringResource(R.string.network_unavailable)
        else stringResource(R.string.network_summary, latency, deviation, loss)
    val lossLabel = stringResource(R.string.network_packet_loss)
    Column(modifier.clearAndSetSemantics { contentDescription = description }, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.network_latency), color = colors.muted, fontSize = 12.sp)
        Text(buildAnnotatedString {
            withStyle(SpanStyle(color = quality.rttGrade.networkColor(colors))) { append(latency) }
            withStyle(SpanStyle(color = colors.muted)) { append(" ms ± ") }
            withStyle(SpanStyle(color = quality.deviationGrade.networkColor(colors))) { append(deviation) }
        }, style = style)
        Text(buildAnnotatedString {
            withStyle(SpanStyle(color = colors.muted)) { append("$lossLabel ") }
            withStyle(SpanStyle(color = colors.muted)) { append(percentPrefix) }
            withStyle(SpanStyle(color = quality.packetLossGrade.packetLossColor(colors))) { append(loss) }
            withStyle(SpanStyle(color = colors.muted)) { append(percentSuffix) }
        }, fontSize = 12.sp, style = TextStyle(fontFeatureSettings = "tnum"))
    }
}

@Composable
internal fun NetworkChart(quality: NetworkQuality, modifier: Modifier) {
    val colors = palette
    val density = LocalDensity.current
    val axisFontSize = with(density) { minOf(12.sp.toPx(), 16.dp.toPx()).toSp() }
    val measurer = rememberTextMeasurer()
    val style = TextStyle(fontSize = axisFontSize, color = colors.muted, fontFeatureSettings = "tnum")
    val resources = androidx.compose.ui.platform.LocalResources.current
    val locale = resources.configuration.locales[0]
    val axis = NetworkQuality.axisNumber(quality.axisMaxMs, locale)
    val midAxis = NetworkQuality.axisNumber(quality.axisMaxMs / 2, locale)
    val upper = measurer.measure(AnnotatedString("$axis ms"), style, softWrap = false)
    val middle = measurer.measure(AnnotatedString("$midAxis ms"), style, softWrap = false)
    val description = stringResource(R.string.network_chart) + ", " + if (quality.samples.isEmpty()) stringResource(R.string.network_unavailable)
        else stringResource(R.string.network_chart_summary, quality.samples.size, axis)
    val history = quality.samples.filter { quality.nowSecond - it.second in 0..29 && it.packetLossFraction != null }.map {
        resources.getString(R.string.network_chart_sample_loss, quality.nowSecond - it.second, NetworkQuality.number(it.packetLossPercent, 1, locale = locale))
    }
    val historyDescription = (listOf(description) + history).joinToString("; ")
    Canvas(modifier.clearAndSetSemantics { contentDescription = historyDescription }) {
        val labelWidth = maxOf(upper.size.width, middle.size.width).toFloat()
        val plotLeft = labelWidth + 8.dp.toPx()
        val plotWidth = (size.width - plotLeft).coerceAtLeast(0f)
        val top = upper.size.height / 2f
        val baseline = maxOf(top, size.height - 1.dp.toPx())
        val height = baseline - top
        for (fraction in listOf(0f, .5f, 1f)) {
            val y = top + height * fraction
            drawLine(colors.muted.copy(alpha = .25f), Offset(plotLeft, y), Offset(size.width, y), .5.dp.toPx())
        }
        drawText(upper, topLeft = Offset(labelWidth - upper.size.width, top - upper.size.height / 2f))
        drawText(middle, topLeft = Offset(labelWidth - middle.size.width, top + height / 2f - middle.size.height / 2f))
        val step = plotWidth / 30
        val gap = minOf(2.dp.toPx(), step * .25f)
        for (sample in quality.samples) {
            val age = quality.nowSecond - sample.second
            if (age !in 0..29) continue
            val left = plotLeft + (29 - age).toFloat() * step + gap / 2
            val barHeight = maxOf(1.dp.toPx(), (height * (sample.rttMs / quality.axisMaxMs)).toFloat())
            val width = (step - gap).coerceAtLeast(0f)
            val radius = CornerRadius(minOf(1.5.dp.toPx(), width / 2, barHeight / 2))
            val path = Path().apply {
                addRoundRect(RoundRect(left, baseline - barHeight, left + width, baseline, topLeftCornerRadius = radius, topRightCornerRadius = radius))
            }
            val p = sample.packetLossFraction
            val brush = if (p == null || p == 0.0) SolidColor(sample.grade.networkColor(colors))
                else if (p == 1.0) SolidColor(sample.packetLossGrade.packetLossColor(colors))
                else {
                    val t = (1 - p).toFloat()
                    Brush.verticalGradient(
                        0f to sample.grade.networkColor(colors), t to sample.grade.networkColor(colors),
                        t to sample.packetLossGrade.packetLossColor(colors), 1f to sample.packetLossGrade.packetLossColor(colors),
                        startY = baseline - barHeight, endY = baseline,
                    )
                }
            drawPath(path, brush)
        }
    }
}
