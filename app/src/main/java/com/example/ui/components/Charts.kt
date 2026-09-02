package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.LocalPlay
import androidx.compose.material.icons.filled.Category
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import com.example.data.Transaction
import com.example.ui.theme.SolioTheme
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.absoluteValue

@Composable
fun MonthlyBarChart(
    transactions: List<Transaction>,
    modifier: Modifier = Modifier
) {
    val colors = SolioTheme.colors

    // Group transactions of the past 5 months + current month
    val calendar = Calendar.getInstance()
    val monthsData = mutableListOf<Pair<String, Double>>() // Month Name to Total Expense

    val monthFormat = SimpleDateFormat("MMM", Locale.US)

    for (i in 5 downTo 0) {
        val cal = Calendar.getInstance().apply {
            add(Calendar.MONTH, -i)
        }
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH)
        val monthLabel = monthFormat.format(cal.time)

        // Calculate sum of expenses (amount < 0) for this month
        val monthlySum = transactions.filter { trans ->
            val transCal = Calendar.getInstance().apply { timeInMillis = trans.timestamp }
            transCal.get(Calendar.YEAR) == year && transCal.get(Calendar.MONTH) == month && trans.amount < 0
        }.sumOf { -it.amount }

        monthsData.add(Pair(monthLabel, monthlySum))
    }

    val maxVal = monthsData.maxOfOrNull { it.second }?.coerceAtLeast(100.0) ?: 100.0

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
            monthsData.forEach { (month, amount) ->
                val ratio = (amount / maxVal).toFloat().coerceIn(0.05f, 1.0f)
                
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = if (amount > 0) "₹${amount.toInt()}" else "₹0",
                        color = colors.primaryText,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )

                    // Minimal styled bar that matches active theme perfectly
                    Box(
                        modifier = Modifier
                            .fillMaxHeight(ratio)
                            .width(18.dp)
                            .border(1.dp, colors.divider, RoundedCornerShape(4.dp))
                            .background(
                                brush = Brush.verticalGradient(
                                    colors = listOf(colors.chartExpense, colors.chartExpense.copy(alpha = 0.6f))
                                ),
                                shape = RoundedCornerShape(4.dp)
                            )
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = month.uppercase(Locale.US),
                        color = colors.secondaryText,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
fun WeeklyLineGraph(
    transactions: List<Transaction>,
    monthlyBudget: Double,
    modifier: Modifier = Modifier
) {
    val colors = SolioTheme.colors
    val calendar = Calendar.getInstance()
    val weeklyBudget = monthlyBudget / 4.0
    val dailyBudgetLimit = weeklyBudget / 7.0

    // Gather daily spending for the past 7 days (including today)
    val dailySpend = mutableListOf<Double>()
    val daysLabels = mutableListOf<String>()
    val dayFormat = SimpleDateFormat("E", Locale.US)

    for (i in 6 downTo 0) {
        val cal = Calendar.getInstance().apply {
            add(Calendar.DATE, -i)
        }
        val year = cal.get(Calendar.YEAR)
        val dayOfYear = cal.get(Calendar.DAY_OF_YEAR)
        val dayLabel = dayFormat.format(cal.time)

        val daySum = transactions.filter { trans ->
            val transCal = Calendar.getInstance().apply { timeInMillis = trans.timestamp }
            transCal.get(Calendar.YEAR) == year && transCal.get(Calendar.DAY_OF_YEAR) == dayOfYear && trans.amount < 0
        }.sumOf { -it.amount }

        dailySpend.add(daySum)
        daysLabels.add(dayLabel)
    }

    val maxVal = dailySpend.maxOfOrNull { it }?.coerceAtLeast(50.0) ?: 50.0

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.card, RoundedCornerShape(16.dp))
            .border(1.dp, colors.divider, RoundedCornerShape(16.dp))
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "WEEKLY BUDGET TRACKING",
                    color = colors.secondaryText,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                val totalWeeklySpend = dailySpend.sum()
                Text(
                    text = "₹${String.format(Locale.US, "%.2f", totalWeeklySpend)} / ₹${String.format(Locale.US, "%.2f", weeklyBudget)}",
                    color = colors.primaryText,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Black
                )
            }
            
            // Status Tag
            val percentage = (dailySpend.sum() / weeklyBudget) * 100
            val isOver = percentage > 100
            val statusColor = if (isOver) colors.error else colors.success
            Box(
                modifier = Modifier
                    .background(statusColor.copy(alpha = 0.15f), RoundedCornerShape(8.dp))
                    .border(1.dp, statusColor, RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = if (isOver) "OVER BUDGET" else "${percentage.toInt()}% USED",
                    color = statusColor,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Curved line chart canvas
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val width = size.width
                val height = size.height
                val pointCount = dailySpend.size

                val xSpacing = width / (pointCount - 1)
                val points = dailySpend.mapIndexed { index, spend ->
                    val x = index * xSpacing
                    val ratio = (spend / maxVal).toFloat()
                    val y = height - (ratio * (height * 0.7f)) - (height * 0.15f) // Padding top and bottom
                    Offset(x, y)
                }

                // 1. Draw helper grid lines or budget line
                val budgetY = height - ((dailyBudgetLimit / maxVal).toFloat() * (height * 0.7f)) - (height * 0.15f)
                val budgetYCoerced = budgetY.coerceIn(0f, height)
                
                // Draw dotted Budget Limit line
                val pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
                drawLine(
                    color = colors.divider,
                    start = Offset(0f, budgetYCoerced),
                    end = Offset(width, budgetYCoerced),
                    strokeWidth = 2f,
                    pathEffect = pathEffect
                )

                // 2. Build curved path
                if (points.isNotEmpty()) {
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

                    // 3. Draw gradient background under line
                    val fillPath = Path().apply {
                        addPath(strokePath)
                        lineTo(width, height)
                        lineTo(0f, height)
                        close()
                    }

                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(colors.accent.copy(alpha = 0.3f), Color.Transparent)
                        )
                    )

                    // 4. Draw smooth stroke curve line
                    drawPath(
                        path = strokePath,
                        color = colors.accent,
                        style = Stroke(width = 6f, cap = StrokeCap.Round)
                    )

                    // 5. Draw interactive dots
                    points.forEachIndexed { idx, pt ->
                        val isToday = idx == pointCount - 1
                        val dotColor = if (isToday) colors.accent else colors.primaryText
                        val radius = if (isToday) 6.dp.toPx() else 4.dp.toPx()

                        drawCircle(
                            color = colors.card,
                            radius = radius + 2f,
                            center = pt
                        )
                        drawCircle(
                            color = dotColor,
                            radius = radius,
                            center = pt
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Day labels row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            daysLabels.forEachIndexed { index, label ->
                val isToday = index == daysLabels.size - 1
                Text(
                    text = label.uppercase(Locale.US),
                    color = if (isToday) colors.accent else colors.secondaryText,
                    fontSize = 10.sp,
                    fontWeight = if (isToday) FontWeight.Black else FontWeight.Bold,
                    modifier = Modifier.width(36.dp),
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
fun CategoryBudgetDonutChart(
    transactions: List<Transaction>,
    monthlyBudget: Double,
    modifier: Modifier = Modifier
) {
    val colors = SolioTheme.colors

    // 1. Calculate expense transactions of the current month
    val currentMonthExpensesList = remember(transactions) {
        val cal = Calendar.getInstance()
        val currentYear = cal.get(Calendar.YEAR)
        val currentMonth = cal.get(Calendar.MONTH)
        transactions.filter {
            it.amount < 0 && it.timestamp.let { d ->
                val c = Calendar.getInstance().apply { timeInMillis = d }
                c.get(Calendar.YEAR) == currentYear && c.get(Calendar.MONTH) == currentMonth
            }
        }
    }

    // 2. Group current month expenses by category
    val expensesByCategory = remember(currentMonthExpensesList) {
        currentMonthExpensesList
            .groupBy { it.category }
            .mapValues { entry -> entry.value.sumOf { -it.amount } }
            .filter { it.value > 0.0 }
    }

    val totalCurrentMonthSpent = remember(expensesByCategory) {
        expensesByCategory.values.sum()
    }

    // 3. Prepare the category utilization details list
    val items = remember(expensesByCategory, monthlyBudget) {
        expensesByCategory.map { (cat, spent) ->
            val fraction = when (cat.lowercase(Locale.US)) {
                "food" -> 0.25
                "shopping" -> 0.20
                "travel" -> 0.15
                "utilities" -> 0.20
                "leisure" -> 0.10
                else -> 0.10
            }
            val catLimit = monthlyBudget * fraction
            val config = CategoryRegistry.getConfigFor(cat)
            CategoryBudgetUtil(
                category = cat,
                spent = spent,
                limit = catLimit,
                percentUtilized = if (catLimit > 0) (spent / catLimit).toFloat() else 0f,
                color = config.color,
                icon = config.icon
            )
        }.sortedByDescending { it.spent }
    }

    var selectedCategoryName by remember { mutableStateOf<String?>(null) }
    val selectedItem = remember(items, selectedCategoryName) {
        items.find { it.category == selectedCategoryName }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.card, RoundedCornerShape(20.dp))
            .border(1.dp, colors.divider, RoundedCornerShape(20.dp))
            .padding(18.dp)
            .testTag("category_donut_chart_card")
    ) {
        // Section title
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "CATEGORY BUDGET UTILIZATION",
                    color = colors.secondaryText,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
                Text(
                    text = "Spent vs allocated category limits",
                    color = colors.secondaryText.copy(alpha = 0.7f),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Normal
                )
            }
            // Clear selection icon if selected
            if (selectedCategoryName != null) {
                Text(
                    text = "RESET VIEW",
                    color = colors.accent,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier
                        .clickable { selectedCategoryName = null }
                        .padding(4.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        if (items.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No current month expense records to display.",
                    color = colors.secondaryText,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            // Horizontal layout for Donut + stats inside card
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                // DONUT CANVAS BOX
                Box(
                    modifier = Modifier
                        .size(160.dp)
                        .padding(8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                    ) {
                        val donutSize = size
                        val strokeWidthPx = 18.dp.toPx()
                        val diameter = minOf(donutSize.width, donutSize.height) - strokeWidthPx
                        val topLeft = Offset(
                            (donutSize.width - diameter) / 2,
                            (donutSize.height - diameter) / 2
                        )
                        val arcSize = Size(diameter, diameter)

                        var currentStartAngle = -90f

                        items.forEach { item ->
                            val sweepAngle = ((item.spent / totalCurrentMonthSpent) * 360f).toFloat()
                            val isSelected = item.category == selectedCategoryName
                            val stroke = Stroke(
                                width = if (isSelected) strokeWidthPx + 6f else strokeWidthPx,
                                cap = StrokeCap.Round
                            )
                            val alpha = if (selectedCategoryName == null || isSelected) 1f else 0.4f

                            drawArc(
                                color = item.color,
                                startAngle = currentStartAngle,
                                sweepAngle = sweepAngle,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = stroke,
                                alpha = alpha
                            )

                            currentStartAngle += sweepAngle
                        }
                    }

                    // CENTRAL READOUT TEXT
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(16.dp)
                    ) {
                        if (selectedItem == null) {
                            Text(
                                text = "TOTAL SPENT",
                                color = colors.secondaryText,
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.5.sp
                            )
                            Text(
                                text = "₹${totalCurrentMonthSpent.toInt()}",
                                color = colors.primaryText,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Black
                            )
                            Text(
                                text = "of ₹${monthlyBudget.toInt()}",
                                color = colors.secondaryText,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        } else {
                            Text(
                                text = selectedItem.category.uppercase(Locale.US),
                                color = selectedItem.color,
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Black,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "₹${selectedItem.spent.toInt()}",
                                color = colors.primaryText,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Black
                            )
                            val progressPercent = (selectedItem.percentUtilized * 100).toInt()
                            Text(
                                text = "$progressPercent% limit",
                                color = if (progressPercent > 100) colors.error else colors.success,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(16.dp))

                // INTERACTIVE LEGEND & HIGHLIGHT INFO CARD
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (selectedItem == null) {
                        // Helpful instruction when no category is tapped
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(colors.surface.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                                .border(1.dp, colors.divider, RoundedCornerShape(12.dp))
                                .padding(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Info,
                                    contentDescription = null,
                                    tint = colors.accent,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "Tap on any legend item below or slice to examine dynamic budget utilization and set limits.",
                                    color = colors.secondaryText,
                                    fontSize = 9.sp,
                                    lineHeight = 12.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    } else {
                        // High-contrast, custom detail card for selected category
                        val isOver = selectedItem.spent > selectedItem.limit
                        val alertColor = if (isOver) colors.error else if (selectedItem.percentUtilized > 0.8f) colors.warning else colors.success
                        
                        Card(
                            colors = CardDefaults.cardColors(containerColor = colors.surface),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.2.dp, alertColor.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isOver) Icons.Filled.Warning else Icons.Filled.CheckCircle,
                                        contentDescription = null,
                                        tint = alertColor,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = if (isOver) "EXCEEDED LIMIT!" else if (selectedItem.percentUtilized > 0.8f) "WARNING: NEAR LIMIT" else "BUDGET HEALTHY",
                                        color = alertColor,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Black
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Allocated Limit: ₹${selectedItem.limit.toInt()}",
                                    color = colors.secondaryText,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Current Spent: ₹${selectedItem.spent.toInt()}",
                                    color = colors.primaryText,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // CATEGORY PROGRESS LEGEND GRID
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items.forEach { item ->
                    val isSelected = item.category == selectedCategoryName
                    val progressVal = item.percentUtilized.coerceIn(0f, 1f)
                    val isOver = item.spent > item.limit
                    val utilizationPercentStr = "${(item.percentUtilized * 100).toInt()}%"

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isSelected) item.color.copy(alpha = 0.12f) else Color.Transparent)
                            .clickable {
                                selectedCategoryName = if (isSelected) null else item.category
                            }
                            .border(
                                width = if (isSelected) 1.dp else 0.dp,
                                color = if (isSelected) item.color.copy(alpha = 0.4f) else Color.Transparent,
                                shape = RoundedCornerShape(12.dp)
                            )
                            .padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Category color ring bubble
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .background(item.color.copy(alpha = 0.15f), CircleShape)
                                .border(1.dp, item.color, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = item.category,
                                tint = item.color,
                                modifier = Modifier.size(12.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(10.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = item.category,
                                    color = colors.primaryText,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "₹${item.spent.toInt()} of ₹${item.limit.toInt()} ($utilizationPercentStr)",
                                    color = if (isOver) colors.error else colors.secondaryText,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }

                            Spacer(modifier = Modifier.height(4.dp))

                            // Custom Category Progress line matching Recharts' gradient style
                            LinearProgressIndicator(
                                progress = progressVal,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(3.dp)),
                                color = if (isOver) colors.error else item.color,
                                trackColor = colors.divider
                            )
                        }
                    }
                }
            }
        }
    }
}

// Data class used for category budget utilization details
data class CategoryBudgetUtil(
    val category: String,
    val spent: Double,
    val limit: Double,
    val percentUtilized: Float,
    val color: Color,
    val icon: androidx.compose.ui.graphics.vector.ImageVector
)

@Composable
fun MonthOverMonthSpendingLineChart(
    transactions: List<Transaction>,
    modifier: Modifier = Modifier
) {
    val colors = SolioTheme.colors

    // 1. Group transactions of the past 6 months (including current month)
    val monthsData = remember(transactions) {
        val list = mutableListOf<Pair<String, Double>>()
        val monthFormat = SimpleDateFormat("MMM", Locale.US)
        for (i in 5 downTo 0) {
            val cal = Calendar.getInstance().apply {
                add(Calendar.MONTH, -i)
            }
            val year = cal.get(Calendar.YEAR)
            val month = cal.get(Calendar.MONTH)
            val monthLabel = monthFormat.format(cal.time)

            // Calculate sum of expenses (amount < 0) for this month
            val monthlySum = transactions.filter { trans ->
                val transCal = Calendar.getInstance().apply { timeInMillis = trans.timestamp }
                transCal.get(Calendar.YEAR) == year && transCal.get(Calendar.MONTH) == month && trans.amount < 0
            }.sumOf { -it.amount }

            list.add(Pair(monthLabel, monthlySum))
        }
        list
    }

    // Default selection to the latest month (last index)
    var selectedIndex by remember(monthsData) { mutableStateOf<Int?>(monthsData.lastIndex.takeIf { it >= 0 }) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.card, RoundedCornerShape(20.dp))
            .border(1.dp, colors.divider, RoundedCornerShape(20.dp))
            .padding(18.dp)
            .testTag("mom_spending_line_chart")
    ) {
        // Section Header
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
                Text(
                    text = "Spending trajectory & velocity",
                    color = colors.secondaryText.copy(alpha = 0.7f),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Normal
                )
            }
            
            // Recharts indicator/legend pill
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .background(colors.accent, CircleShape)
                )
                Text(
                    text = "Monthly Spending",
                    color = colors.primaryText,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Tooltip detail cards resembling Recharts interactive readouts
        val currentSelect = selectedIndex?.let { if (it in monthsData.indices) monthsData[it] else null }
        if (currentSelect != null) {
            val idx = selectedIndex!!
            val monthLabel = currentSelect.first
            val amount = currentSelect.second

            // Compute comparison vs previous month
            val comparisonText: String
            val comparisonColor: Color
            if (idx > 0) {
                val prevAmount = monthsData[idx - 1].second
                if (prevAmount > 0) {
                    val changePercent = ((amount - prevAmount) / prevAmount) * 100
                    if (changePercent > 0) {
                        comparisonText = "▲ ${changePercent.toInt()}% more than ${monthsData[idx - 1].first}"
                        comparisonColor = colors.error
                    } else if (changePercent < 0) {
                        comparisonText = "▼ ${changePercent.absoluteValue.toInt()}% less than ${monthsData[idx - 1].first}"
                        comparisonColor = colors.success
                    } else {
                        comparisonText = "Steady vs ${monthsData[idx - 1].first}"
                        comparisonColor = colors.secondaryText
                    }
                } else {
                    comparisonText = "▲ 100% more than ${monthsData[idx - 1].first}"
                    comparisonColor = colors.error
                }
            } else {
                comparisonText = "Starting Month"
                comparisonColor = colors.accent
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = colors.surface),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, colors.divider, RoundedCornerShape(12.dp))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "${monthLabel.uppercase(Locale.US)} SPENDING",
                            color = colors.secondaryText,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.5.sp
                        )
                        Text(
                            text = "₹${amount.toInt()}",
                            color = colors.primaryText,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                    Box(
                        modifier = Modifier
                            .background(comparisonColor.copy(alpha = 0.12f), RoundedCornerShape(8.dp))
                            .border(1.dp, comparisonColor.copy(alpha = 0.3f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = comparisonText,
                            color = comparisonColor,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        // Interactive Canvas Line Chart
        val maxVal = remember(monthsData) {
            monthsData.maxOfOrNull { it.second }?.coerceAtLeast(100.0) ?: 100.0
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp)
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(monthsData) {
                        detectTapGestures { offset ->
                            val width = size.width
                            val paddingLeft = 32.dp.toPx()
                            val paddingRight = 16.dp.toPx()
                            val usableWidth = width - paddingLeft - paddingRight
                            val stepX = usableWidth / (monthsData.size - 1)

                            // Find closest index based on X coordinate
                            var closestIdx = 0
                            var minDiff = Float.MAX_VALUE
                            for (i in monthsData.indices) {
                                val ptX = paddingLeft + (i * stepX)
                                val diff = (offset.x - ptX).absoluteValue
                                if (diff < minDiff) {
                                    minDiff = diff
                                    closestIdx = i
                                }
                            }
                            selectedIndex = closestIdx
                        }
                    }
            ) {
                val canvasWidth = size.width
                val canvasHeight = size.height

                val paddingLeft = 32.dp.toPx()
                val paddingRight = 16.dp.toPx()
                val paddingTop = 16.dp.toPx()
                val paddingBottom = 24.dp.toPx()

                val usableWidth = canvasWidth - paddingLeft - paddingRight
                val usableHeight = canvasHeight - paddingTop - paddingBottom

                // 1. Draw horizontal guide lines (like Recharts' CartesianGrid)
                val gridLines = 4
                for (j in 0 until gridLines) {
                    val ratio = j.toFloat() / (gridLines - 1)
                    val gridY = paddingTop + (usableHeight * ratio)
                    
                    // Draw grid line
                    drawLine(
                        color = colors.divider.copy(alpha = 0.5f),
                        start = Offset(paddingLeft, gridY),
                        end = Offset(canvasWidth - paddingRight, gridY),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
                    )

                    // Draw grid values (Y-axis labels)
                    val valueLabel = (maxVal * (1f - ratio)).toInt()
                    val formattedVal = if (valueLabel >= 1000) "${valueLabel / 1000}k" else "$valueLabel"
                    
                    // Native canvas drawText
                    drawContext.canvas.nativeCanvas.drawText(
                        formattedVal,
                        paddingLeft - 8.dp.toPx(),
                        gridY + 4.dp.toPx(),
                        android.graphics.Paint().apply {
                            color = colors.secondaryText.toArgb()
                            textSize = 8.dp.toPx()
                            textAlign = android.graphics.Paint.Align.RIGHT
                            typeface = android.graphics.Typeface.DEFAULT_BOLD
                        }
                    )
                }

                if (monthsData.isNotEmpty()) {
                    val stepX = usableWidth / (monthsData.size - 1)

                    // Map all data points to (X, Y) coordinate system
                    val points = monthsData.mapIndexed { idx, item ->
                        val x = paddingLeft + (idx * stepX)
                        val y = paddingTop + (usableHeight * (1f - (item.second / maxVal).toFloat()))
                        Offset(x, y)
                    }

                    // 2. Draw vertical area filling under the line curve
                    val areaPath = Path()
                    areaPath.moveTo(points.first().x, points.first().y)
                    
                    // Build cubic Bezier curves for smooth filling
                    for (i in 0 until points.size - 1) {
                        val p0 = points[i]
                        val p1 = points[i + 1]
                        val cpX1 = p0.x + (p1.x - p0.x) / 2
                        val cpY1 = p0.y
                        val cpX2 = p0.x + (p1.x - p0.x) / 2
                        val cpY2 = p1.y
                        areaPath.cubicTo(cpX1, cpY1, cpX2, cpY2, p1.x, p1.y)
                    }

                    // Close path at the baseline
                    areaPath.lineTo(points.last().x, canvasHeight - paddingBottom)
                    areaPath.lineTo(points.first().x, canvasHeight - paddingBottom)
                    areaPath.close()

                    // Draw gradient filling
                    drawPath(
                        path = areaPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(colors.accent.copy(alpha = 0.25f), colors.accent.copy(alpha = 0.0f)),
                            startY = paddingTop,
                            endY = canvasHeight - paddingBottom
                        )
                    )

                    // 3. Draw smooth curve Line
                    val linePath = Path()
                    linePath.moveTo(points.first().x, points.first().y)
                    for (i in 0 until points.size - 1) {
                        val p0 = points[i]
                        val p1 = points[i + 1]
                        val cpX1 = p0.x + (p1.x - p0.x) / 2
                        val cpY1 = p0.y
                        val cpX2 = p0.x + (p1.x - p0.x) / 2
                        val cpY2 = p1.y
                        linePath.cubicTo(cpX1, cpY1, cpX2, cpY2, p1.x, p1.y)
                    }

                    drawPath(
                        path = linePath,
                        color = colors.accent,
                        style = Stroke(
                            width = 3.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )

                    // 4. Draw labels on X axis
                    monthsData.forEachIndexed { idx, item ->
                        val ptX = paddingLeft + (idx * stepX)
                        val isSelected = idx == selectedIndex

                        drawContext.canvas.nativeCanvas.drawText(
                            item.first.uppercase(Locale.US),
                            ptX,
                            canvasHeight - 6.dp.toPx(),
                            android.graphics.Paint().apply {
                                color = (if (isSelected) colors.accent else colors.secondaryText).toArgb()
                                textSize = 9.dp.toPx()
                                textAlign = android.graphics.Paint.Align.CENTER
                                typeface = if (isSelected) android.graphics.Typeface.DEFAULT_BOLD else android.graphics.Typeface.DEFAULT
                            }
                        )
                    }

                    // 5. Draw dots/highlights
                    points.forEachIndexed { idx, offset ->
                        val isSelected = idx == selectedIndex

                        if (isSelected) {
                            // Pulsing backdrop for selected dot
                            drawCircle(
                                color = colors.accent.copy(alpha = 0.25f),
                                radius = 9.dp.toPx(),
                                center = offset
                            )
                            drawCircle(
                                color = colors.accent,
                                radius = 5.dp.toPx(),
                                center = offset
                            )
                            drawCircle(
                                color = colors.card,
                                radius = 2.5.dp.toPx(),
                                center = offset
                            )
                        } else {
                            // Secondary silent dot
                            drawCircle(
                                color = colors.accent.copy(alpha = 0.4f),
                                radius = 4.dp.toPx(),
                                center = offset
                            )
                            drawCircle(
                                color = colors.card,
                                radius = 2.dp.toPx(),
                                center = offset
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Small indicator text
        Text(
            text = "Tap along the line points to explore detailed month-by-month changes.",
            color = colors.secondaryText.copy(alpha = 0.6f),
            fontSize = 9.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

