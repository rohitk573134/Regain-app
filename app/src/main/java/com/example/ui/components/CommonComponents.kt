package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.domain.AppCatalogHelper
import com.example.domain.HourlyUsageBucket
import com.example.domain.OfflineAiCoachEngine
import com.example.ui.theme.JetBrainsMonoFamily
import kotlinx.coroutines.delay

@Composable
fun AppIconBadge(
    packageName: String,
    appName: String,
    catalogHelper: AppCatalogHelper,
    size: Dp = 42.dp
) {
    val bitmap by produceState<Bitmap?>(initialValue = null, packageName) {
        value = catalogHelper.getAppIconBitmap(packageName)
    }

    if (bitmap != null) {
        Image(
            bitmap = bitmap!!.asImageBitmap(),
            contentDescription = "$appName icon",
            modifier = Modifier
                .size(size)
                .clip(RoundedCornerShape(12.dp))
        )
    } else {
        Box(
            modifier = Modifier
                .size(size)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = appName.take(1).uppercase(),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    }
}

@Composable
fun ScreenTimeRingGauge(
    usedMinutes: Int,
    goalMinutes: Int,
    modifier: Modifier = Modifier,
    ringSize: Dp = 176.dp
) {
    val safeGoal = goalMinutes.coerceAtLeast(30)
    val rawProgress = (usedMinutes.toFloat() / safeGoal.toFloat()).coerceIn(0f, 1.2f)
    val animatedProgress by animateFloatAsState(
        targetValue = rawProgress.coerceAtMost(1f),
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 260f),
        label = "screen_ring"
    )
    val overBudget = usedMinutes > safeGoal
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val progressColor = if (overBudget) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary

    Box(
        modifier = modifier.size(ringSize),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(10.dp)) {
            val strokePx = 14.dp.toPx()
            drawArc(
                color = trackColor,
                startAngle = 140f,
                sweepAngle = 260f,
                useCenter = false,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
            drawArc(
                color = progressColor,
                startAngle = 140f,
                sweepAngle = 260f * animatedProgress,
                useCenter = false,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = OfflineAiCoachEngine.formatDuration(usedMinutes),
                style = MaterialTheme.typography.headlineLarge.copy(fontFamily = JetBrainsMonoFamily),
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "of ${OfflineAiCoachEngine.formatDuration(safeGoal)} goal",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (overBudget) {
                Spacer(modifier = Modifier.height(4.dp))
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    shape = CircleShape
                ) {
                    Text(
                        text = "+${OfflineAiCoachEngine.formatDuration(usedMinutes - safeGoal)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}

data class ChartBarPoint(
    val label: String,
    val minutes: Int,
    val dateKey: String
)

@Composable
fun UsageBarChart(
    points: List<ChartBarPoint>,
    goalMinutes: Int,
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val maxVal = (points.maxOfOrNull { it.minutes } ?: 0).coerceAtLeast(goalMinutes).coerceAtLeast(60)
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.42f)
    val tertiaryColor = MaterialTheme.colorScheme.tertiary
    val guideColor = MaterialTheme.colorScheme.outlineVariant

    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(168.dp)
                .padding(horizontal = 4.dp)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val count = points.size.coerceAtLeast(1)
                val slotWidth = size.width / count
                val barWidth = (slotWidth * 0.56f).coerceIn(6.dp.toPx(), 28.dp.toPx())
                val chartHeight = size.height - 10.dp.toPx()

                // Goal guideline
                val goalY = chartHeight * (1f - (goalMinutes.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f))
                drawLine(
                    color = guideColor,
                    start = Offset(0f, goalY),
                    end = Offset(size.width, goalY),
                    strokeWidth = 1.5.dp.toPx()
                )

                points.forEachIndexed { idx, pt ->
                    val ratio = (pt.minutes.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f)
                    val barH = (chartHeight * ratio).coerceAtLeast(if (pt.minutes > 0) 6.dp.toPx() else 2.dp.toPx())
                    val left = idx * slotWidth + (slotWidth - barWidth) / 2f
                    val top = chartHeight - barH
                    val color = when {
                        pt.minutes > goalMinutes -> tertiaryColor
                        idx == selectedIndex -> primaryColor
                        else -> secondaryColor
                    }
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(left, top),
                        size = Size(barWidth, barH),
                        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                    )
                }
            }
            Row(modifier = Modifier.fillMaxSize()) {
                points.forEachIndexed { idx, _ ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .clickable { onSelectIndex(idx) }
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val step = if (points.size > 10) 5 else 1
            points.forEachIndexed { idx, pt ->
                if (idx % step == 0 || idx == points.lastIndex) {
                    Text(
                        text = pt.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (idx == selectedIndex) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
fun HourlyHeatmapChart(
    hourlyBuckets: List<HourlyUsageBucket>,
    modifier: Modifier = Modifier
) {
    val normalized = remember(hourlyBuckets) {
        val byHour = hourlyBuckets.associateBy { it.hourOfDay }
        (0..23).map { hr -> byHour[hr] ?: HourlyUsageBucket(hr, 0) }
    }
    val maxMin = (normalized.maxOfOrNull { it.totalMinutes } ?: 0).coerceAtLeast(15)
    val peakHour = normalized.maxByOrNull { it.totalMinutes }?.takeIf { it.totalMinutes > 0 }?.hourOfDay
    val primary = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val track = MaterialTheme.colorScheme.surfaceVariant

    Column(
        modifier = modifier
            .fillMaxWidth()
            .semantics {
                contentDescription = if (peakHour != null) {
                    "24 hour usage heatmap, peak hour at ${peakHour}:00"
                } else {
                    "24 hour usage heatmap, no hourly usage recorded yet"
                }
            }
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(82.dp)
                .testTag("insights_hourly_heatmap_canvas")
        ) {
            val count = 24
            val slotW = size.width / count
            val barW = (slotW * 0.68f).coerceAtLeast(4.dp.toPx())
            val maxH = size.height - 6.dp.toPx()

            normalized.forEachIndexed { idx, bucket ->
                val ratio = (bucket.totalMinutes.toFloat() / maxMin.toFloat()).coerceIn(0f, 1f)
                val barH = if (bucket.totalMinutes > 0) (maxH * ratio).coerceAtLeast(8.dp.toPx()) else 4.dp.toPx()
                val left = idx * slotW + (slotW - barW) / 2f
                val top = size.height - barH
                val color = when {
                    bucket.totalMinutes == 0 -> track
                    idx == peakHour -> tertiary
                    ratio >= 0.55f -> primary
                    else -> primary.copy(alpha = 0.45f)
                }
                drawRoundRect(
                    color = color,
                    topLeft = Offset(left, top),
                    size = Size(barW, barH),
                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            listOf("12a", "6a", "12p", "6p", "11p").forEach { label ->
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun SevenDaySparkline(
    dailyMinutes: List<Int>,
    goalMinutes: Int,
    modifier: Modifier = Modifier
) {
    val safePoints = if (dailyMinutes.isEmpty()) List(7) { 0 } else dailyMinutes
    val maxVal = (safePoints.maxOrNull() ?: 0).coerceAtLeast(goalMinutes).coerceAtLeast(60)
    val lineColor = MaterialTheme.colorScheme.primary
    val fillTop = MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
    val fillBottom = MaterialTheme.colorScheme.primary.copy(alpha = 0.02f)
    val guideColor = MaterialTheme.colorScheme.outlineVariant

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(54.dp)
            .semantics {
                contentDescription = "Seven day screen time trend"
            }
    ) {
        val goalY = size.height * (1f - (goalMinutes.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f))
        drawLine(
            color = guideColor,
            start = Offset(0f, goalY),
            end = Offset(size.width, goalY),
            strokeWidth = 1.dp.toPx()
        )
        if (safePoints.size < 2) return@Canvas

        val stepX = size.width / (safePoints.size - 1).coerceAtLeast(1)
        val strokePath = Path()
        val fillPath = Path()

        safePoints.forEachIndexed { idx, value ->
            val x = idx * stepX
            val y = size.height * (1f - (value.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f))
            if (idx == 0) {
                strokePath.moveTo(x, y)
                fillPath.moveTo(x, size.height)
                fillPath.lineTo(x, y)
            } else {
                strokePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
            if (idx == safePoints.lastIndex) {
                fillPath.lineTo(x, size.height)
                fillPath.close()
            }
        }

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(listOf(fillTop, fillBottom))
        )
        drawPath(
            path = strokePath,
            color = lineColor,
            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        safePoints.forEachIndexed { idx, value ->
            val x = idx * stepX
            val y = size.height * (1f - (value.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f))
            drawCircle(
                color = lineColor,
                radius = if (idx == safePoints.lastIndex) 4.dp.toPx() else 2.5.dp.toPx(),
                center = Offset(x, y)
            )
        }
    }
}

@Composable
fun PermissionActionCard(
    title: String,
    description: String,
    buttonLabel: String,
    testTag: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
        shape = MaterialTheme.shapes.large,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Shield,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.size(28.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onTertiaryContainer
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.9f)
                )
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = onAction,
                    modifier = Modifier.testTag(testTag)
                ) {
                    Text(buttonLabel)
                }
            }
        }
    }
}

@Composable
fun StrictModeUnlockDialog(
    hasPin: Boolean,
    cooldownSeconds: Int,
    onVerifyPin: suspend (String) -> Boolean,
    onConfirmed: () -> Unit,
    onDismiss: () -> Unit
) {
    var pinInput by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf(false) }
    var waitRemaining by remember { mutableIntStateOf(if (hasPin) 0 else cooldownSeconds.coerceIn(5, 30)) }
    var verifyPending by remember { mutableStateOf(false) }

    LaunchedEffect(waitRemaining) {
        if (waitRemaining > 0) {
            delay(1000L)
            waitRemaining -= 1
        }
    }

    LaunchedEffect(verifyPending) {
        if (verifyPending) {
            val ok = onVerifyPin(pinInput)
            verifyPending = false
            if (ok) {
                onConfirmed()
            } else {
                pinError = true
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
        title = { Text("Strict Mode Guard") },
        text = {
            Column {
                Text(
                    text = if (hasPin) {
                        "Enter your Strict Mode PIN to relax this blocking rule."
                    } else {
                        "Strict Mode adds a mindful pause before loosening rules."
                    },
                    style = MaterialTheme.typography.bodyMedium
                )
                if (hasPin) {
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = {
                            pinInput = it
                            pinError = false
                        },
                        label = { Text("Strict PIN") },
                        singleLine = true,
                        isError = pinError,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        supportingText = if (pinError) {
                            { Text("Incorrect PIN") }
                        } else null,
                        modifier = Modifier.fillMaxWidth().testTag("strict_pin_input")
                    )
                } else {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = if (waitRemaining > 0) "Unlock available in ${waitRemaining}s..." else "Ready to confirm change.",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (hasPin) verifyPending = true else onConfirmed()
                },
                enabled = hasPin || waitRemaining == 0,
                modifier = Modifier.testTag("strict_unlock_confirm")
            ) {
                Text(if (hasPin) "Unlock" else if (waitRemaining > 0) "Wait (${waitRemaining}s)" else "Confirm Change")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Keep Protected")
            }
        }
    )
}
