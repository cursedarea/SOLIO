package com.example.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.SolioTheme
import java.util.Locale

@Composable
fun rememberShimmerBrush(): Brush {
    val colors = SolioTheme.colors
    val shimmerColors = listOf(
        colors.divider.copy(alpha = 0.15f),
        colors.divider.copy(alpha = 0.45f),
        colors.divider.copy(alpha = 0.15f)
    )
    val transition = rememberInfiniteTransition(label = "shimmer_transition")
    val translateAnim by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1000f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer_translation"
    )

    return Brush.linearGradient(
        colors = shimmerColors,
        start = Offset.Zero,
        end = Offset(x = translateAnim, y = translateAnim)
    )
}

@Composable
fun ShimmerItem(
    modifier: Modifier = Modifier,
    height: Dp,
    width: Dp? = null,
    cornerRadius: Dp = 8.dp
) {
    val brush = rememberShimmerBrush()
    Box(
        modifier = modifier
            .then(if (width != null) Modifier.width(width) else Modifier.fillMaxWidth())
            .height(height)
            .clip(RoundedCornerShape(cornerRadius))
            .background(brush)
    )
}

@Composable
fun TransactionItemSkeleton(modifier: Modifier = Modifier) {
    val colors = SolioTheme.colors
    Card(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, colors.divider, RoundedCornerShape(18.dp)),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = colors.card)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                // Circle Icon placeholder
                val brush = rememberShimmerBrush()
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(brush)
                )

                Column(modifier = Modifier.weight(1f)) {
                    // Title placeholder
                    ShimmerItem(height = 12.dp, width = 120.dp, cornerRadius = 4.dp)
                    Spacer(modifier = Modifier.height(6.dp))
                    // Subtitle placeholder
                    ShimmerItem(height = 8.dp, width = 180.dp, cornerRadius = 3.dp)
                }
            }

            // Amount placeholder
            ShimmerItem(height = 12.dp, width = 60.dp, cornerRadius = 4.dp)
        }
    }
}

@Composable
fun TransactionListSkeleton(
    modifier: Modifier = Modifier,
    count: Int = 4
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        repeat(count) {
            TransactionItemSkeleton()
        }
    }
}

@Composable
fun MonthlyBarChartSkeleton(
    modifier: Modifier = Modifier
) {
    val colors = SolioTheme.colors
    val heights = listOf(40.dp, 80.dp, 55.dp, 90.dp, 70.dp, 110.dp)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.card, RoundedCornerShape(16.dp))
            .border(1.dp, colors.divider, RoundedCornerShape(16.dp))
            .padding(16.dp)
    ) {
        Text(
            text = "MONTHLY SPENDING",
            color = colors.secondaryText,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp
        )

        Spacer(modifier = Modifier.height(20.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(130.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            repeat(6) { index ->
                val barHeight = heights.getOrElse(index) { 60.dp }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.weight(1f)
                ) {
                    // Shimmering value text
                    ShimmerItem(height = 8.dp, width = 30.dp, cornerRadius = 3.dp)
                    Spacer(modifier = Modifier.height(6.dp))

                    // Shimmering Bar
                    val brush = rememberShimmerBrush()
                    Box(
                        modifier = Modifier
                            .height(barHeight)
                            .width(18.dp)
                            .border(1.dp, colors.divider, RoundedCornerShape(4.dp))
                            .background(brush, RoundedCornerShape(4.dp))
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    // Shimmering Month label
                    ShimmerItem(height = 8.dp, width = 25.dp, cornerRadius = 3.dp)
                }
            }
        }
    }
}

@Composable
fun MonthOverMonthSpendingLineChartSkeleton(
    modifier: Modifier = Modifier
) {
    val colors = SolioTheme.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.card, RoundedCornerShape(20.dp))
            .border(1.dp, colors.divider, RoundedCornerShape(20.dp))
            .padding(18.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "MONTH-OVER-MONTH TRENDS",
                    color = colors.secondaryText,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                ShimmerItem(height = 10.dp, width = 140.dp, cornerRadius = 3.dp)
            }

            // Legend pill placeholder
            ShimmerItem(height = 20.dp, width = 80.dp, cornerRadius = 8.dp)
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Custom Shimmer Line Graph Canvas
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
        ) {
            val brush = rememberShimmerBrush()
            Canvas(modifier = Modifier.fillMaxSize()) {
                val width = size.width
                val height = size.height

                // Draw helper grid lines
                val pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
                drawLine(
                    color = colors.divider.copy(alpha = 0.5f),
                    start = Offset(0f, height * 0.25f),
                    end = Offset(width, height * 0.25f),
                    strokeWidth = 2f,
                    pathEffect = pathEffect
                )
                drawLine(
                    color = colors.divider.copy(alpha = 0.5f),
                    start = Offset(0f, height * 0.5f),
                    end = Offset(width, height * 0.5f),
                    strokeWidth = 2f,
                    pathEffect = pathEffect
                )
                drawLine(
                    color = colors.divider.copy(alpha = 0.5f),
                    start = Offset(0f, height * 0.75f),
                    end = Offset(width, height * 0.75f),
                    strokeWidth = 2f,
                    pathEffect = pathEffect
                )

                // Draw shimmering curve path representing loaded data simulation
                val points = listOf(
                    Offset(width * 0.0f, height * 0.8f),
                    Offset(width * 0.2f, height * 0.4f),
                    Offset(width * 0.4f, height * 0.65f),
                    Offset(width * 0.6f, height * 0.35f),
                    Offset(width * 0.8f, height * 0.5f),
                    Offset(width * 1.0f, height * 0.2f)
                )

                val strokePath = Path().apply {
                    moveTo(points[0].x, points[0].y)
                    for (i in 0 until points.size - 1) {
                        val p0 = points[i]
                        val p1 = points[i + 1]
                        val controlX = (p0.x + p1.x) / 2
                        cubicTo(
                            controlX, p0.y,
                            controlX, p1.y,
                            p1.x, p1.y
                        )
                    }
                }

                drawPath(
                    path = strokePath,
                    brush = brush,
                    style = Stroke(width = 6f, cap = StrokeCap.Round)
                )

                // Fill under the shimmering curve
                val fillPath = Path().apply {
                    addPath(strokePath)
                    lineTo(width, height)
                    lineTo(0f, height)
                    close()
                }

                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(colors.accent.copy(alpha = 0.15f), Color.Transparent)
                    )
                )

                // Draw circles at the points
                points.forEach { pt ->
                    drawCircle(
                        color = colors.card,
                        radius = 6.dp.toPx() + 2f,
                        center = pt
                    )
                    drawCircle(
                        color = colors.divider,
                        radius = 4.dp.toPx(),
                        center = pt
                    )
                }
            }
        }
    }
}
