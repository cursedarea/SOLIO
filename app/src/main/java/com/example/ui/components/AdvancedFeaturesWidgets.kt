package com.example.ui.components

import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale as composeScale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.SavingsGoal
import com.example.data.Transaction
import com.example.ui.MainViewModel
import com.example.ui.theme.SolioTheme
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdvancedFiltersCard(
    viewModel: MainViewModel,
    onApplyFilters: (FilterPreset?) -> Unit,
    activePreset: FilterPreset?
) {
    val colors = SolioTheme.colors
    var showFilterDialog by remember { mutableStateOf(false) }
    val presets by viewModel.filterPresets.collectAsState()

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, colors.divider, RoundedCornerShape(16.dp))
            .testTag("advanced_filters_card"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = colors.card)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(imageVector = Icons.Filled.FilterList, contentDescription = "Filters", tint = colors.accent, modifier = Modifier.size(18.dp))
                    Text("ADVANCED FILTERS", color = colors.primaryText, fontSize = 12.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                }
                Button(
                    onClick = { showFilterDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent.copy(alpha = 0.12f), contentColor = colors.accent),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.height(32.dp).testTag("open_filters_btn")
                ) {
                    Text("Filter", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }

            if (presets.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text("Saved Presets", color = colors.secondaryText, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(4.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // All / Clear Preset
                    Box(
                        modifier = Modifier
                            .background(if (activePreset == null) colors.success.copy(alpha = 0.15f) else colors.background, RoundedCornerShape(8.dp))
                            .border(1.dp, if (activePreset == null) colors.success else colors.divider, RoundedCornerShape(8.dp))
                            .clickable { onApplyFilters(null) }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text("ALL", color = if (activePreset == null) colors.success else colors.primaryText, fontSize = 9.sp, fontWeight = FontWeight.Black)
                    }

                    presets.forEach { preset ->
                        val isActive = activePreset?.name == preset.name
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .background(if (isActive) colors.accent.copy(alpha = 0.15f) else colors.background, RoundedCornerShape(8.dp))
                                .border(1.dp, if (isActive) colors.accent else colors.divider, RoundedCornerShape(8.dp))
                                .clickable { onApplyFilters(preset) }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(preset.name.uppercase(), color = if (isActive) colors.accent else colors.primaryText, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Delete Preset",
                                tint = colors.secondaryText,
                                modifier = Modifier
                                    .size(10.dp)
                                    .clickable { viewModel.deleteFilterPreset(preset) }
                            )
                        }
                    }
                }
            } else {
                Spacer(modifier = Modifier.height(6.dp))
                Text("No saved presets. Create custom filters to save presets.", color = colors.secondaryText, fontSize = 9.sp)
            }
        }
    }

    if (showFilterDialog) {
        var presetName by remember { mutableStateOf("") }
        var keyword by remember { mutableStateOf("") }
        var selectedCategory by remember { mutableStateOf("") }
        var selectedPaymentMode by remember { mutableStateOf("") }
        var minAmountStr by remember { mutableStateOf("") }
        var maxAmountStr by remember { mutableStateOf("") }

        val categories = viewModel.customExpenseCategories.collectAsState().value + viewModel.customIncomeCategories.collectAsState().value

        Dialog(onDismissRequest = { showFilterDialog = false }) {
            Card(
                colors = CardDefaults.cardColors(containerColor = colors.card),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, colors.divider, RoundedCornerShape(20.dp))
            ) {
                Column(modifier = Modifier.padding(20.dp).verticalScroll(rememberScrollState())) {
                    Text("FILTER TRANSACTIONS", color = colors.accent, fontSize = 14.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                    Spacer(modifier = Modifier.height(16.dp))

                    // Merchant keyword
                    Text("Merchant Keyword / Note", color = colors.secondaryText, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(4.dp))
                    OutlinedTextField(
                        value = keyword,
                        onValueChange = { keyword = it },
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = colors.primaryText,
                            unfocusedTextColor = colors.primaryText,
                            focusedBorderColor = colors.accent,
                            unfocusedBorderColor = colors.divider
                        ),
                        singleLine = true
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    // Category Selector
                    Text("Category", color = colors.secondaryText, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        categories.forEach { cat ->
                            val isSel = selectedCategory == cat
                            Box(
                                modifier = Modifier
                                    .background(if (isSel) colors.accent.copy(alpha = 0.15f) else colors.background, RoundedCornerShape(8.dp))
                                    .border(1.dp, if (isSel) colors.accent else colors.divider, RoundedCornerShape(8.dp))
                                    .clickable { selectedCategory = if (isSel) "" else cat }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(cat, color = colors.primaryText, fontSize = 10.sp, fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))

                    // Payment Mode Selector
                    Text("Payment Mode", color = colors.secondaryText, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("UPI", "Cash", "Card").forEach { mode ->
                            val isSel = selectedPaymentMode == mode
                            Box(
                                modifier = Modifier
                                    .background(if (isSel) colors.accent.copy(alpha = 0.15f) else colors.background, RoundedCornerShape(8.dp))
                                    .border(1.dp, if (isSel) colors.accent else colors.divider, RoundedCornerShape(8.dp))
                                    .clickable { selectedPaymentMode = if (isSel) "" else mode }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(mode, color = colors.primaryText, fontSize = 10.sp, fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))

                    // Amount Range
                    Text("Amount Range (₹)", color = colors.secondaryText, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = minAmountStr,
                            onValueChange = { minAmountStr = it },
                            placeholder = { Text("Min") },
                            modifier = Modifier.weight(1f),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = colors.accent, unfocusedBorderColor = colors.divider)
                        )
                        OutlinedTextField(
                            value = maxAmountStr,
                            onValueChange = { maxAmountStr = it },
                            placeholder = { Text("Max") },
                            modifier = Modifier.weight(1f),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = colors.accent, unfocusedBorderColor = colors.divider)
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))

                    // Save as preset input
                    Text("Save as Filter Preset (Optional)", color = colors.secondaryText, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(4.dp))
                    OutlinedTextField(
                        value = presetName,
                        onValueChange = { presetName = it },
                        placeholder = { Text("Preset name (e.g. Shopping Card)") },
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = colors.accent, unfocusedBorderColor = colors.divider)
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { showFilterDialog = false },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.primaryText),
                            border = BorderStroke(1.dp, colors.divider)
                        ) {
                            Text("Cancel", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }

                        Button(
                            onClick = {
                                val minAmt = minAmountStr.toDoubleOrNull()
                                val maxAmt = maxAmountStr.toDoubleOrNull()
                                val preset = FilterPreset(
                                    name = presetName.ifEmpty { "Custom" },
                                    noteKeyword = keyword,
                                    categories = if (selectedCategory.isNotEmpty()) listOf(selectedCategory) else emptyList(),
                                    paymentModes = if (selectedPaymentMode.isNotEmpty()) listOf(selectedPaymentMode) else emptyList(),
                                    minAmount = minAmt,
                                    maxAmount = maxAmt
                                )
                                if (presetName.isNotEmpty()) {
                                    viewModel.addFilterPreset(preset)
                                }
                                onApplyFilters(preset)
                                showFilterDialog = false
                            },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = colors.accent)
                        ) {
                            Text("Apply", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TransactionTemplatesCard(
    viewModel: MainViewModel,
    onUseTemplate: (TransactionTemplate) -> Unit
) {
    val colors = SolioTheme.colors
    val templates by viewModel.transactionTemplates.collectAsState()
    var showAddTemplateDialog by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, colors.divider, RoundedCornerShape(16.dp))
            .testTag("templates_card"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = colors.card)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(imageVector = Icons.Filled.FlashOn, contentDescription = "Quick templates", tint = colors.accent, modifier = Modifier.size(18.dp))
                    Text("QUICK TEMPLATES", color = colors.primaryText, fontSize = 12.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                }
                IconButton(
                    onClick = { showAddTemplateDialog = true },
                    modifier = Modifier
                        .size(28.dp)
                        .background(colors.accent.copy(alpha = 0.12f), CircleShape)
                        .testTag("add_template_btn")
                ) {
                    Icon(imageVector = Icons.Filled.Add, contentDescription = "Add template", tint = colors.accent, modifier = Modifier.size(14.dp))
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (templates.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.background, RoundedCornerShape(10.dp))
                        .padding(12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Tap '+' to create reusable transaction templates.", color = colors.secondaryText, fontSize = 10.sp, textAlign = TextAlign.Center)
                }
            } else {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(templates) { template ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .background(colors.background, RoundedCornerShape(10.dp))
                                .border(1.dp, colors.divider, RoundedCornerShape(10.dp))
                                .clickable { onUseTemplate(template) }
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = if (template.isIncome) Icons.Filled.ArrowUpward else Icons.Filled.ArrowDownward,
                                contentDescription = if (template.isIncome) "Income" else "Expense",
                                tint = if (template.isIncome) colors.success else colors.accent,
                                modifier = Modifier.size(12.dp)
                            )
                            Column {
                                Text(template.name.uppercase(), color = colors.primaryText, fontSize = 9.sp, fontWeight = FontWeight.Black)
                                Text("₹${template.amount.toInt()}", color = colors.secondaryText, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            }
                            IconButton(
                                onClick = { viewModel.deleteTransactionTemplate(template) },
                                modifier = Modifier.size(16.dp)
                            ) {
                                Icon(imageVector = Icons.Filled.Close, contentDescription = "Delete Template", tint = colors.secondaryText.copy(alpha = 0.6f), modifier = Modifier.size(10.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddTemplateDialog) {
        var name by remember { mutableStateOf("") }
        var amount by remember { mutableStateOf("") }
        var category by remember { mutableStateOf("Food") }
        var note by remember { mutableStateOf("") }
        var paymentMode by remember { mutableStateOf("UPI") }
        var isIncome by remember { mutableStateOf(false) }

        val categories = if (isIncome) viewModel.customIncomeCategories.collectAsState().value else viewModel.customExpenseCategories.collectAsState().value

        Dialog(onDismissRequest = { showAddTemplateDialog = false }) {
            Card(
                colors = CardDefaults.cardColors(containerColor = colors.card),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, colors.divider, RoundedCornerShape(20.dp))
            ) {
                Column(modifier = Modifier.padding(20.dp).verticalScroll(rememberScrollState())) {
                    Text("NEW REUSABLE TEMPLATE", color = colors.accent, fontSize = 14.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                    Spacer(modifier = Modifier.height(16.dp))

                    Text("Template Name", color = colors.secondaryText, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(4.dp))
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        placeholder = { Text("e.g. Milk, Petrol") },
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = colors.accent, unfocusedBorderColor = colors.divider),
                        singleLine = true
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Amount (₹)", color = colors.secondaryText, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(4.dp))
                            OutlinedTextField(
                                value = amount,
                                onValueChange = { amount = it },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.fillMaxWidth(),
                                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = colors.accent, unfocusedBorderColor = colors.divider)
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text("Type", color = colors.secondaryText, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(56.dp)
                                    .background(colors.background, RoundedCornerShape(8.dp))
                                    .border(1.dp, colors.divider, RoundedCornerShape(8.dp))
                                    .clickable {
                                        isIncome = !isIncome
                                        category = if (isIncome) "Salary" else "Food"
                                    }
                                    .padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(if (isIncome) "INCOME" else "EXPENSE", color = if (isIncome) colors.success else colors.accent, fontSize = 11.sp, fontWeight = FontWeight.Black)
                                Icon(imageVector = Icons.Filled.SwapHoriz, contentDescription = "Swap type", tint = colors.secondaryText)
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))

                    Text("Category", color = colors.secondaryText, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        categories.forEach { cat ->
                            val isSel = category == cat
                            Box(
                                modifier = Modifier
                                    .background(if (isSel) colors.accent.copy(alpha = 0.15f) else colors.background, RoundedCornerShape(8.dp))
                                    .border(1.dp, if (isSel) colors.accent else colors.divider, RoundedCornerShape(8.dp))
                                    .clickable { category = cat }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(cat, color = colors.primaryText, fontSize = 10.sp, fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))

                    Text("Note / Description", color = colors.secondaryText, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(4.dp))
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = colors.accent, unfocusedBorderColor = colors.divider),
                        singleLine = true
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    Text("Payment Mode", color = colors.secondaryText, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("UPI", "Cash", "Card").forEach { mode ->
                            val isSel = paymentMode == mode
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .background(if (isSel) colors.accent.copy(alpha = 0.15f) else colors.background, RoundedCornerShape(8.dp))
                                    .border(1.dp, if (isSel) colors.accent else colors.divider, RoundedCornerShape(8.dp))
                                    .clickable { paymentMode = mode }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(mode, color = colors.primaryText, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { showAddTemplateDialog = false },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.primaryText)
                        ) {
                            Text("Cancel", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }

                        Button(
                            onClick = {
                                val amtVal = amount.toDoubleOrNull() ?: 0.0
                                if (name.isNotEmpty() && amtVal > 0.0) {
                                    viewModel.addTransactionTemplate(
                                        TransactionTemplate(
                                            name = name,
                                            amount = amtVal,
                                            category = category,
                                            note = note.ifEmpty { name },
                                            paymentMode = paymentMode,
                                            isIncome = isIncome
                                        )
                                    )
                                    showAddTemplateDialog = false
                                }
                            },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = colors.accent)
                        ) {
                            Text("Create", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CategoryBudgetsCard(
    viewModel: MainViewModel,
    transactions: List<Transaction>
) {
    val colors = SolioTheme.colors
    val budgets by viewModel.categoryBudgets.collectAsState()
    var showSetupDialog by remember { mutableStateOf(false) }

    val currentMonth = Calendar.getInstance().get(Calendar.MONTH)
    val currentYear = Calendar.getInstance().get(Calendar.YEAR)

    val activeTxs = transactions.filter { tx ->
        val cal = Calendar.getInstance().apply { timeInMillis = tx.timestamp }
        cal.get(Calendar.MONTH) == currentMonth && cal.get(Calendar.YEAR) == currentYear
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, colors.divider, RoundedCornerShape(16.dp))
            .testTag("category_budgets_card"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = colors.card)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(imageVector = Icons.Filled.PieChart, contentDescription = "Category budgets", tint = colors.accent, modifier = Modifier.size(18.dp))
                    Text("CATEGORY BUDGETS", color = colors.primaryText, fontSize = 12.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                }
                Button(
                    onClick = { showSetupDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent.copy(alpha = 0.12f), contentColor = colors.accent),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.height(32.dp).testTag("configure_budgets_btn")
                ) {
                    Text("Configure", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (budgets.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.background, RoundedCornerShape(10.dp))
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("No limits configured. Set monthly limits per category to manage your spending.", color = colors.secondaryText, fontSize = 10.sp, textAlign = TextAlign.Center)
                }
            } else {
                budgets.forEach { (cat, limit) ->
                    val spent = activeTxs.filter { it.category == cat && it.amount < 0 }.sumOf { -it.amount }
                    val progress = (spent / limit).toFloat().coerceIn(0f, 1f)
                    val percent = (progress * 100).toInt()

                    val barColor = when {
                        progress >= 1.0f -> colors.accent // Exceeded (Red-ish or Accent)
                        progress >= 0.8f -> Color(0xFFFFB300) // Approaching (Orange/Yellow)
                        else -> colors.success // Safe
                    }

                    Column(modifier = Modifier.padding(vertical = 6.dp)) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(cat.uppercase(), color = colors.primaryText, fontSize = 10.sp, fontWeight = FontWeight.Black)
                            Text("₹${spent.toInt()} / ₹${limit.toInt()} ($percent%)", color = colors.secondaryText, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        LinearProgressIndicator(
                            progress = { progress },
                            color = barColor,
                            trackColor = colors.divider,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                        )
                    }
                }
            }
        }
    }

    if (showSetupDialog) {
        var selectedCat by remember { mutableStateOf("Food") }
        var limitStr by remember { mutableStateOf("") }
        val categories = viewModel.customExpenseCategories.collectAsState().value

        Dialog(onDismissRequest = { showSetupDialog = false }) {
            Card(
                colors = CardDefaults.cardColors(containerColor = colors.card),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, colors.divider, RoundedCornerShape(20.dp))
            ) {
                Column(modifier = Modifier.padding(20.dp).verticalScroll(rememberScrollState())) {
                    Text("SET CATEGORY BUDGET", color = colors.accent, fontSize = 14.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                    Spacer(modifier = Modifier.height(16.dp))

                    Text("Select Category", color = colors.secondaryText, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        categories.forEach { cat ->
                            val isSel = selectedCat == cat
                            Box(
                                modifier = Modifier
                                    .background(if (isSel) colors.accent.copy(alpha = 0.15f) else colors.background, RoundedCornerShape(8.dp))
                                    .border(1.dp, if (isSel) colors.accent else colors.divider, RoundedCornerShape(8.dp))
                                    .clickable { selectedCat = cat }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(cat, color = colors.primaryText, fontSize = 10.sp, fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))

                    Text("Monthly Spending Limit (₹)", color = colors.secondaryText, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = limitStr,
                        onValueChange = { limitStr = it },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        placeholder = { Text("e.g. ₹5000 (0 to delete)") },
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = colors.accent, unfocusedBorderColor = colors.divider),
                        singleLine = true
                    )

                    Spacer(modifier = Modifier.height(24.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { showSetupDialog = false },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.primaryText)
                        ) {
                            Text("Cancel", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }

                        Button(
                            onClick = {
                                val amountVal = limitStr.toDoubleOrNull() ?: 0.0
                                viewModel.setCategoryBudget(selectedCat, amountVal)
                                showSetupDialog = false
                            },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = colors.accent)
                        ) {
                            Text("Set Budget", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun EmergencyFundCard(
    viewModel: MainViewModel,
    savingsGoals: List<SavingsGoal>,
    transactions: List<Transaction>
) {
    val colors = SolioTheme.colors
    val details = remember(savingsGoals, transactions) {
        AdvancedFeaturesHelper.getEmergencyFundDetails(savingsGoals, transactions)
    }
    var showTargetDialog by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, colors.divider, RoundedCornerShape(16.dp))
            .testTag("emergency_fund_card"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = colors.card)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(imageVector = Icons.Filled.Shield, contentDescription = "Emergency fund", tint = colors.success, modifier = Modifier.size(18.dp))
                    Text("EMERGENCY FUND", color = colors.primaryText, fontSize = 12.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                }
                if (!details.hasGoal) {
                    Button(
                        onClick = { showTargetDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = colors.success.copy(alpha = 0.12f), contentColor = colors.success),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.height(32.dp).testTag("setup_emergency_btn")
                    ) {
                        Text("Setup", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (!details.hasGoal) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.background, RoundedCornerShape(10.dp))
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Protect your future by creating a dedicated offline Emergency Fund savings goal.", color = colors.secondaryText, fontSize = 10.sp, textAlign = TextAlign.Center)
                }
            } else {
                Column {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            Text("SAVED", color = colors.secondaryText, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            Text("₹${details.savedAmount.toInt()}", color = colors.primaryText, fontSize = 18.sp, fontWeight = FontWeight.Black)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("TARGET / REMAINING", color = colors.secondaryText, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            Text("₹${details.targetAmount.toInt()} / ₹${details.remainingAmount.toInt()}", color = colors.primaryText, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    LinearProgressIndicator(
                        progress = { (details.progressPercentage / 100.0).toFloat().coerceIn(0f, 1f) },
                        color = colors.success,
                        trackColor = colors.divider,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("COMPLETION", color = colors.secondaryText, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        Text(details.estimatedCompletionDate.uppercase(), color = colors.success, fontSize = 9.sp, fontWeight = FontWeight.Black)
                    }
                }
            }
        }
    }

    if (showTargetDialog) {
        var targetAmountStr by remember { mutableStateOf("") }
        var savedAmountStr by remember { mutableStateOf("") }

        Dialog(onDismissRequest = { showTargetDialog = false }) {
            Card(
                colors = CardDefaults.cardColors(containerColor = colors.card),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, colors.divider, RoundedCornerShape(20.dp))
            ) {
                Column(modifier = Modifier.padding(20.dp).verticalScroll(rememberScrollState())) {
                    Text("CREATE EMERGENCY FUND", color = colors.success, fontSize = 14.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                    Spacer(modifier = Modifier.height(16.dp))

                    Text("Target Emergency Fund Amount (₹)", color = colors.secondaryText, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = targetAmountStr,
                        onValueChange = { targetAmountStr = it },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        placeholder = { Text("e.g. ₹50000") },
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = colors.success, unfocusedBorderColor = colors.divider),
                        singleLine = true
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    Text("Initial Saved Amount (₹)", color = colors.secondaryText, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = savedAmountStr,
                        onValueChange = { savedAmountStr = it },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        placeholder = { Text("e.g. ₹5000 (0 if none)") },
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = colors.success, unfocusedBorderColor = colors.divider),
                        singleLine = true
                    )

                    Spacer(modifier = Modifier.height(24.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { showTargetDialog = false },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.primaryText)
                        ) {
                            Text("Cancel", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }

                        Button(
                            onClick = {
                                val target = targetAmountStr.toDoubleOrNull() ?: 0.0
                                val initialSaved = savedAmountStr.toDoubleOrNull() ?: 0.0
                                if (target > 0.0) {
                                    viewModel.saveSavingsGoal(
                                        SavingsGoal(
                                            name = "Emergency Fund",
                                            targetAmount = target,
                                            currentSavedAmount = initialSaved,
                                            iconName = "Shield",
                                            colorHex = "#FF2E7D32"
                                        )
                                    )
                                    showTargetDialog = false
                                }
                            },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = colors.success)
                        ) {
                            Text("Create", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun NoSpendChallengeCard(
    viewModel: MainViewModel,
    transactions: List<Transaction>
) {
    val colors = SolioTheme.colors
    val goalDays by viewModel.noSpendGoalDays.collectAsState()
    val state = remember(transactions, goalDays) {
        AdvancedFeaturesHelper.getNoSpendChallengeState(transactions, goalDays)
    }
    var showGoalDialog by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, colors.divider, RoundedCornerShape(16.dp))
            .testTag("no_spend_card"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = colors.card)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(imageVector = Icons.Filled.DateRange, contentDescription = "No-spend challenge", tint = colors.accent, modifier = Modifier.size(18.dp))
                    Text("NO-SPEND CHALLENGE", color = colors.primaryText, fontSize = 12.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                }
                Button(
                    onClick = { showGoalDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent.copy(alpha = 0.12f), contentColor = colors.accent),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.height(32.dp).testTag("no_spend_target_btn")
                ) {
                    Text("Goal: ${goalDays}D", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("CURRENT STREAK", color = colors.secondaryText, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("${state.currentStreak}", color = colors.primaryText, fontSize = 20.sp, fontWeight = FontWeight.Black)
                        Text("DAYS", color = colors.secondaryText, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("BEST STREAK", color = colors.secondaryText, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("${state.bestStreak}", color = colors.primaryText, fontSize = 14.sp, fontWeight = FontWeight.Black)
                        Text("DAYS", color = colors.secondaryText, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("STATUS", color = colors.secondaryText, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                    Text(
                        if (state.isGoalAchieved) "ACHIEVED 🏆" else "ACTIVE 🎯",
                        color = if (state.isGoalAchieved) colors.success else colors.accent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Calendar strip for active month
            val now = Calendar.getInstance()
            val totalDays = now.getActualMaximum(Calendar.DAY_OF_MONTH)
            val currentDay = now.get(Calendar.DAY_OF_MONTH)

            Text("Monthly Calendar Grid".uppercase(), color = colors.secondaryText, fontSize = 8.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(6.dp))

            // Small 7x5 day grid representation
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                for (day in 1..totalDays) {
                    val hasSpent = state.calendarDays[day] ?: false
                    val isPast = day <= currentDay
                    val isToday = day == currentDay

                    val boxBg = when {
                        isToday -> colors.accent.copy(alpha = 0.35f)
                        !isPast -> colors.background
                        hasSpent -> colors.accent.copy(alpha = 0.08f)
                        else -> colors.success.copy(alpha = 0.15f)
                    }

                    val boxBorderColor = when {
                        isToday -> colors.accent
                        hasSpent -> colors.divider
                        else -> colors.success.copy(alpha = 0.4f)
                    }

                    val textColor = when {
                        isToday -> colors.accent
                        hasSpent -> colors.secondaryText
                        else -> colors.success
                    }

                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .background(boxBg, RoundedCornerShape(6.dp))
                            .border(1.dp, boxBorderColor, RoundedCornerShape(6.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("$day", color = textColor, fontSize = 8.sp, fontWeight = FontWeight.Black)
                    }
                }
            }
        }
    }

    if (showGoalDialog) {
        var daysStr by remember { mutableStateOf("") }

        Dialog(onDismissRequest = { showGoalDialog = false }) {
            Card(
                colors = CardDefaults.cardColors(containerColor = colors.card),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, colors.divider, RoundedCornerShape(20.dp))
            ) {
                Column(modifier = Modifier.padding(20.dp).verticalScroll(rememberScrollState())) {
                    Text("SET CHALLENGE GOAL", color = colors.accent, fontSize = 14.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                    Spacer(modifier = Modifier.height(16.dp))

                    Text("Target No-Spend Days This Month", color = colors.secondaryText, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = daysStr,
                        onValueChange = { daysStr = it },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        placeholder = { Text("Current: $goalDays days") },
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = colors.accent, unfocusedBorderColor = colors.divider),
                        singleLine = true
                    )

                    Spacer(modifier = Modifier.height(24.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { showGoalDialog = false },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.primaryText)
                        ) {
                            Text("Cancel", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }

                        Button(
                            onClick = {
                                val d = daysStr.toIntOrNull() ?: 15
                                viewModel.setNoSpendGoalDays(d)
                                showGoalDialog = false
                            },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = colors.accent)
                        ) {
                            Text("Apply", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SpendingForecastCard(
    budgetLimit: Double,
    transactions: List<Transaction>
) {
    val colors = SolioTheme.colors
    val forecast = remember(transactions, budgetLimit) {
        AdvancedFeaturesHelper.getSpendingForecast(transactions, budgetLimit)
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, colors.divider, RoundedCornerShape(16.dp))
            .testTag("forecast_card"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = colors.card)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(imageVector = Icons.Filled.Timeline, contentDescription = "Spending Forecast", tint = colors.accent, modifier = Modifier.size(18.dp))
                Text("SPENDING FORECAST", color = colors.primaryText, fontSize = 12.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Column {
                    Text("PREDICTED SPEND", color = colors.secondaryText, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    Text("₹${forecast.first.toInt()}", color = colors.primaryText, fontSize = 20.sp, fontWeight = FontWeight.Black)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("MONTH LIMIT", color = colors.secondaryText, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    Text("₹${budgetLimit.toInt()}", color = colors.primaryText, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                forecast.second,
                color = if (forecast.first > budgetLimit && budgetLimit > 0) colors.accent else colors.success,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun MerchantIntelligenceCard(
    transactions: List<Transaction>
) {
    val colors = SolioTheme.colors
    val merchants = remember(transactions) {
        AdvancedFeaturesHelper.getMerchantIntelligence(transactions)
    }
    var expandedMerchantIndex by remember { mutableStateOf<Int?>(null) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, colors.divider, RoundedCornerShape(16.dp))
            .testTag("merchant_intelligence_card"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = colors.card)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(imageVector = Icons.Filled.Storefront, contentDescription = "Merchant Intelligence", tint = colors.accent, modifier = Modifier.size(18.dp))
                Text("MERCHANT INTELLIGENCE", color = colors.primaryText, fontSize = 12.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (merchants.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.background, RoundedCornerShape(10.dp))
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Start logging transactions to unlock merchant-specific analysis.", color = colors.secondaryText, fontSize = 10.sp, textAlign = TextAlign.Center)
                }
            } else {
                merchants.take(3).forEachIndexed { index, merchant ->
                    val isExpanded = expandedMerchantIndex == index
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .background(colors.background, RoundedCornerShape(10.dp))
                            .border(1.dp, colors.divider, RoundedCornerShape(10.dp))
                            .clickable { expandedMerchantIndex = if (isExpanded) null else index }
                            .padding(12.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column {
                                Text(merchant.merchantName.uppercase(), color = colors.primaryText, fontSize = 11.sp, fontWeight = FontWeight.Black)
                                Text("${merchant.transactionCount} transactions", color = colors.secondaryText, fontSize = 9.sp)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("₹${merchant.lifetimeSpending.toInt()}", color = colors.accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                Icon(
                                    imageVector = if (isExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                    contentDescription = "Expand details",
                                    tint = colors.secondaryText,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }

                        AnimatedVisibility(visible = isExpanded) {
                            Column(modifier = Modifier.padding(top = 10.dp)) {
                                Divider(color = colors.divider, thickness = 1.dp)
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                    Text("AVERAGE PURCHASE", color = colors.secondaryText, fontSize = 9.sp)
                                    Text("₹${merchant.averageAmount.toInt()}", color = colors.primaryText, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                }
                                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                    Text("TREND", color = colors.secondaryText, fontSize = 9.sp)
                                    Text(merchant.spendingTrend, color = if (merchant.spendingTrend == "Increasing") colors.accent else colors.success, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                }
                                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                    Text("FAVORITE METHOD", color = colors.secondaryText, fontSize = 9.sp)
                                    Text(merchant.favoritePaymentMethod, color = colors.primaryText, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MonthlyReviewCard(
    transactions: List<Transaction>
) {
    val colors = SolioTheme.colors
    var monthOffset by remember { mutableStateOf(0) }
    val details = remember(transactions, monthOffset) {
        AdvancedFeaturesHelper.getMonthlyReview(transactions, monthOffset)
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, colors.divider, RoundedCornerShape(16.dp))
            .testTag("monthly_review_card"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = colors.card)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(imageVector = Icons.Filled.Summarize, contentDescription = "Monthly Review", tint = colors.accent, modifier = Modifier.size(18.dp))
                    Text("MONTHLY REVIEW", color = colors.primaryText, fontSize = 12.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(
                        onClick = { monthOffset++ },
                        modifier = Modifier.size(24.dp)
                    ) {
                        Icon(imageVector = Icons.Filled.ChevronLeft, contentDescription = "Previous Month", tint = colors.accent, modifier = Modifier.size(16.dp))
                    }
                    Text(details.monthName.uppercase(), color = colors.primaryText, fontSize = 9.sp, fontWeight = FontWeight.Black)
                    IconButton(
                        onClick = { if (monthOffset > 0) monthOffset-- },
                        modifier = Modifier.size(24.dp),
                        enabled = monthOffset > 0
                    ) {
                        Icon(imageVector = Icons.Filled.ChevronRight, contentDescription = "Next Month", tint = colors.accent, modifier = Modifier.size(16.dp))
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text("TOTAL INCOME", color = colors.secondaryText, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                    Text("₹${details.totalIncome.toInt()}", color = colors.success, fontSize = 14.sp, fontWeight = FontWeight.Black)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("TOTAL EXPENSES", color = colors.secondaryText, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                    Text("₹${details.totalExpenses.toInt()}", color = colors.accent, fontSize = 14.sp, fontWeight = FontWeight.Black)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("NET SAVINGS", color = colors.secondaryText, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                    Text("₹${details.totalSavings.toInt()}", color = colors.primaryText, fontSize = 14.sp, fontWeight = FontWeight.Black)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Divider(color = colors.divider, thickness = 1.dp)

            Spacer(modifier = Modifier.height(8.dp))

            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Text("MOST EXPENSIVE CATEGORY", color = colors.secondaryText, fontSize = 9.sp)
                Text(details.mostExpensiveCategory.uppercase(), color = colors.primaryText, fontSize = 9.sp, fontWeight = FontWeight.Black)
            }

            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Text("BEST NO-SPEND STREAK", color = colors.secondaryText, fontSize = 9.sp)
                Text("${details.bestNoSpendStreak} DAYS", color = colors.success, fontSize = 9.sp, fontWeight = FontWeight.Black)
            }

            if (details.percentChangeFromPrevMonth != null) {
                val trendIsUp = details.percentChangeFromPrevMonth > 0
                val trendStr = if (trendIsUp) "Increased" else "Decreased"
                val trendColor = if (trendIsUp) colors.accent else colors.success
                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("VS PREVIOUS MONTH", color = colors.secondaryText, fontSize = 9.sp)
                    Text("$trendStr by ${Math.abs(details.percentChangeFromPrevMonth).toInt()}%", color = trendColor, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun FinancialHealthCard(
    viewModel: MainViewModel,
    transactions: List<Transaction>,
    budgetLimit: Double,
    savingsGoals: List<SavingsGoal>
) {
    val colors = SolioTheme.colors
    val budgets by viewModel.categoryBudgets.collectAsState()
    val scoreDetails = remember(transactions, budgetLimit, savingsGoals, budgets) {
        AdvancedFeaturesHelper.calculateFinancialHealthScore(transactions, budgetLimit, savingsGoals, budgets)
    }

    var showExplanationDialog by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, colors.divider, RoundedCornerShape(16.dp))
            .clickable { showExplanationDialog = true }
            .testTag("financial_health_card"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = colors.card)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(imageVector = Icons.Filled.HeartBroken, contentDescription = "Financial Health Score", tint = colors.accent, modifier = Modifier.size(18.dp))
                    Text("FINANCIAL HEALTH SCORE", color = colors.primaryText, fontSize = 12.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                }
                Box(
                    modifier = Modifier
                        .background(colors.accent.copy(alpha = 0.12f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text("Details", color = colors.accent, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                // Beautiful radial visual canvas progress
                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(60.dp)) {
                    Canvas(modifier = Modifier.size(60.dp)) {
                        drawCircle(
                            color = colors.divider,
                            style = Stroke(width = 6.dp.toPx())
                        )
                        drawArc(
                            color = colors.success,
                            startAngle = -90f,
                            sweepAngle = (scoreDetails.score / 100.0 * 360.0).toFloat(),
                            useCenter = false,
                            style = Stroke(width = 6.dp.toPx())
                        )
                    }
                    Text("${scoreDetails.score}", color = colors.primaryText, fontSize = 16.sp, fontWeight = FontWeight.Black)
                }

                Column(modifier = Modifier.weight(1f)) {
                    val statusLabel = when {
                        scoreDetails.score >= 80 -> "EXCELLENT 🛡️"
                        scoreDetails.score >= 60 -> "HEALTHY 🎯"
                        scoreDetails.score >= 40 -> "MODERATE ⚖️"
                        else -> "CRITICAL ⚠️"
                    }
                    Text(statusLabel, color = if (scoreDetails.score >= 60) colors.success else colors.accent, fontSize = 13.sp, fontWeight = FontWeight.Black)
                    Spacer(modifier = Modifier.height(2.dp))
                    Text("Click to see suggestions on how to improve your financial score.", color = colors.secondaryText, fontSize = 10.sp)
                }
            }
        }
    }

    if (showExplanationDialog) {
        Dialog(onDismissRequest = { showExplanationDialog = false }) {
            Card(
                colors = CardDefaults.cardColors(containerColor = colors.card),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, colors.divider, RoundedCornerShape(20.dp))
            ) {
                Column(modifier = Modifier.padding(20.dp).verticalScroll(rememberScrollState())) {
                    Text("FINANCIAL HEALTH ANALYSIS", color = colors.accent, fontSize = 14.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                    Spacer(modifier = Modifier.height(16.dp))

                    Text("Detailed breakdown (Score ${scoreDetails.score}/100):", color = colors.primaryText, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(10.dp))

                    scoreDetails.explanations.forEach { explanation ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .background(colors.background, RoundedCornerShape(10.dp))
                                .padding(12.dp)
                        ) {
                            Text(explanation, color = colors.primaryText, fontSize = 10.sp, fontWeight = FontWeight.Medium)
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    Button(
                        onClick = { showExplanationDialog = false },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = colors.accent)
                    ) {
                        Text("Close", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun DataIntegrityCard(
    viewModel: MainViewModel,
    transactions: List<Transaction>
) {
    val colors = SolioTheme.colors
    val issues = remember(transactions) {
        AdvancedFeaturesHelper.checkDataIntegrity(transactions)
    }

    if (issues.isNotEmpty()) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, colors.accent, RoundedCornerShape(16.dp))
                .testTag("data_integrity_card"),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = colors.card)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(imageVector = Icons.Filled.Warning, contentDescription = "Data Integrity Checker", tint = colors.accent, modifier = Modifier.size(18.dp))
                    Text("DATA INTEGRITY WARNINGS", color = colors.accent, fontSize = 12.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                }

                Spacer(modifier = Modifier.height(8.dp))

                issues.take(2).forEach { issue ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .background(colors.background, RoundedCornerShape(10.dp))
                            .padding(10.dp)
                    ) {
                        Text(issue.description, color = colors.primaryText, fontSize = 9.sp)
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("SUGGESTED ACTION:", color = colors.secondaryText, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                            Button(
                                onClick = {
                                    if (issue.type == "DUPLICATE" && issue.transactionId != null) {
                                        viewModel.deleteTransactionById(issue.transactionId)
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier.height(24.dp)
                            ) {
                                Text(issue.suggestedFix, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ArchiveModeCard(
    viewModel: MainViewModel,
    transactions: List<Transaction>
) {
    val colors = SolioTheme.colors
    val cutoffTimestamp by viewModel.archiveCutoffTimestamp.collectAsState()
    var showArchiveDialog by remember { mutableStateOf(false) }

    val archivedCount = remember(transactions, cutoffTimestamp) {
        transactions.count { it.timestamp < cutoffTimestamp }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, colors.divider, RoundedCornerShape(16.dp))
            .testTag("archive_mode_card"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = colors.card)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(imageVector = Icons.Filled.Archive, contentDescription = "Archive mode", tint = colors.accent, modifier = Modifier.size(18.dp))
                    Text("ARCHIVE MODE", color = colors.primaryText, fontSize = 12.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                }
                Button(
                    onClick = { showArchiveDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent.copy(alpha = 0.12f), contentColor = colors.accent),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.height(32.dp).testTag("open_archive_btn")
                ) {
                    Text("Manage", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Text("ARCHIVED TRANSACTIONS", color = colors.secondaryText, fontSize = 9.sp)
                Text("$archivedCount items archived", color = if (archivedCount > 0) colors.success else colors.secondaryText, fontSize = 9.sp, fontWeight = FontWeight.Bold)
            }
        }
    }

    if (showArchiveDialog) {
        var inputYear by remember { mutableStateOf("") }

        Dialog(onDismissRequest = { showArchiveDialog = false }) {
            Card(
                colors = CardDefaults.cardColors(containerColor = colors.card),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, colors.divider, RoundedCornerShape(20.dp))
            ) {
                Column(modifier = Modifier.padding(20.dp).verticalScroll(rememberScrollState())) {
                    Text("ARCHIVE PREVIOUS YEARS", color = colors.accent, fontSize = 14.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        "Archived transactions are filtered out of your daily dashboard view to boost performance but remain searchable.",
                        color = colors.secondaryText,
                        fontSize = 10.sp
                    )
                    Spacer(modifier = Modifier.height(16.dp))

                    Text("Enter Cutoff Year (e.g. 2025)", color = colors.secondaryText, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = inputYear,
                        onValueChange = { inputYear = it },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        placeholder = { Text("e.g. 2025") },
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = colors.accent, unfocusedBorderColor = colors.divider),
                        singleLine = true
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = {
                                viewModel.setArchiveCutoffTimestamp(0L)
                                showArchiveDialog = false
                            },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.primaryText)
                        ) {
                            Text("Clear Archive", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }

                        Button(
                            onClick = {
                                val year = inputYear.toIntOrNull()
                                if (year != null) {
                                    val calendar = Calendar.getInstance().apply {
                                        set(Calendar.YEAR, year + 1)
                                        set(Calendar.MONTH, Calendar.JANUARY)
                                        set(Calendar.DAY_OF_MONTH, 1)
                                        set(Calendar.HOUR_OF_DAY, 0)
                                        set(Calendar.MINUTE, 0)
                                        set(Calendar.SECOND, 0)
                                        set(Calendar.MILLISECOND, 0)
                                    }
                                    viewModel.setArchiveCutoffTimestamp(calendar.timeInMillis)
                                    showArchiveDialog = false
                                }
                            },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = colors.accent)
                        ) {
                            Text("Archive", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SpendingMapCard(
    viewModel: MainViewModel,
    transactions: List<Transaction>
) {
    val colors = SolioTheme.colors
    val locationEnabled by viewModel.locationEnabled.collectAsState()

    val mappedTxs = remember(transactions) {
        transactions.filter { it.latitude != null && it.longitude != null }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, colors.divider, RoundedCornerShape(16.dp))
            .testTag("spending_map_card"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = colors.card)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(imageVector = Icons.Filled.Map, contentDescription = "Spending Map", tint = colors.accent, modifier = Modifier.size(18.dp))
                    Text("SPENDING LOCATIONS", color = colors.primaryText, fontSize = 12.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                }
                Switch(
                    checked = locationEnabled,
                    onCheckedChange = { viewModel.setLocationEnabled(it) },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = colors.accent,
                        checkedTrackColor = colors.accent.copy(alpha = 0.3f)
                    ),
                    modifier = Modifier.scale(0.8f).testTag("location_toggle")
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (!locationEnabled) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.background, RoundedCornerShape(10.dp))
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Enable location to store expense spending coordinates locally and secure offline.", color = colors.secondaryText, fontSize = 10.sp, textAlign = TextAlign.Center)
                }
            } else if (mappedTxs.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.background, RoundedCornerShape(10.dp))
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("No transactions logged with location coordinates. Add a transaction with location enabled.", color = colors.secondaryText, fontSize = 10.sp, textAlign = TextAlign.Center)
                }
            } else {
                // Interactive 2D Map drawing
                Text("Offline Interactive Grid Map".uppercase(), color = colors.secondaryText, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp)
                        .background(colors.background, RoundedCornerShape(10.dp))
                        .border(1.dp, colors.divider, RoundedCornerShape(10.dp))
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        // Draw grid lines
                        val step = 30.dp.toPx()
                        for (x in 0..size.width.toInt() step step.toInt()) {
                            drawLine(colors.divider, start = androidx.compose.ui.geometry.Offset(x.toFloat(), 0f), end = androidx.compose.ui.geometry.Offset(x.toFloat(), size.height), strokeWidth = 1f)
                        }
                        for (y in 0..size.height.toInt() step step.toInt()) {
                            drawLine(colors.divider, start = androidx.compose.ui.geometry.Offset(0f, y.toFloat()), end = androidx.compose.ui.geometry.Offset(size.width, y.toFloat()), strokeWidth = 1f)
                        }

                        // Plot pins
                        mappedTxs.forEach { tx ->
                            val latVal = tx.latitude ?: 12.9716
                            val lngVal = tx.longitude ?: 77.5946

                            // Project coordinates to Canvas sizing with some scaling
                            val xProjected = (Math.abs(lngVal - 77.5946) * 4000f + size.width / 2f).toFloat().coerceIn(20f, size.width - 20f)
                            val yProjected = (Math.abs(latVal - 12.9716) * 4000f + size.height / 2f).toFloat().coerceIn(20f, size.height - 20f)

                            // Pin body
                            drawCircle(
                                color = colors.accent,
                                radius = 6.dp.toPx(),
                                center = androidx.compose.ui.geometry.Offset(xProjected, yProjected)
                            )
                            drawCircle(
                                color = Color.White,
                                radius = 2.dp.toPx(),
                                center = androidx.compose.ui.geometry.Offset(xProjected, yProjected)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text("${mappedTxs.size} locations secured completely offline.", color = colors.success, fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

// Helper to scale custom Switch
fun Modifier.scale(scale: Float) = this.composeScale(scale)

@Composable
fun YearInReviewCard(
    transactions: List<Transaction>
) {
    val colors = SolioTheme.colors
    var showDialog by remember { mutableStateOf(false) }

    val currentYear = Calendar.getInstance().get(Calendar.YEAR)
    val details = remember(transactions) {
        AdvancedFeaturesHelper.getYearInReview(transactions, currentYear)
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, colors.divider, RoundedCornerShape(16.dp))
            .clickable { showDialog = true }
            .testTag("year_in_review_card"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = colors.card)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(imageVector = Icons.Filled.WorkspacePremium, contentDescription = "Year in review", tint = colors.accent, modifier = Modifier.size(18.dp))
                    Text("YEAR IN REVIEW", color = colors.primaryText, fontSize = 12.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                }
                Box(
                    modifier = Modifier
                        .background(colors.accent.copy(alpha = 0.12f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text("Explore", color = colors.accent, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text("See your comprehensive annual summary of income, expenses, savings, and trends.", color = colors.secondaryText, fontSize = 10.sp)
        }
    }

    if (showDialog) {
        Dialog(onDismissRequest = { showDialog = false }) {
            Card(
                colors = CardDefaults.cardColors(containerColor = colors.card),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, colors.divider, RoundedCornerShape(20.dp))
            ) {
                Column(modifier = Modifier.padding(20.dp).verticalScroll(rememberScrollState())) {
                    Text("ANNUAL REPORT: $currentYear", color = colors.accent, fontSize = 14.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                    Spacer(modifier = Modifier.height(16.dp))

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text("INCOME", color = colors.secondaryText, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                            Text("₹${details.totalIncome.toInt()}", color = colors.success, fontSize = 14.sp, fontWeight = FontWeight.Black)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("EXPENSES", color = colors.secondaryText, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                            Text("₹${details.totalExpenses.toInt()}", color = colors.accent, fontSize = 14.sp, fontWeight = FontWeight.Black)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("SAVINGS", color = colors.secondaryText, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                            Text("₹${details.totalSavings.toInt()}", color = colors.primaryText, fontSize = 14.sp, fontWeight = FontWeight.Black)
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Divider(color = colors.divider, thickness = 1.dp)

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("MOST EXPENSIVE CATEGORY", color = colors.secondaryText, fontSize = 10.sp)
                        Text(details.mostExpensiveCategory.uppercase(), color = colors.primaryText, fontSize = 10.sp, fontWeight = FontWeight.Black)
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Text("TOP MERCHANTS", color = colors.secondaryText, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(4.dp))
                    if (details.topMerchants.isEmpty()) {
                        Text("No merchant data available.", color = colors.secondaryText, fontSize = 10.sp)
                    } else {
                        details.topMerchants.forEach { (name, amt) ->
                            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                Text(name, color = colors.primaryText, fontSize = 10.sp)
                                Text("₹${amt.toInt()}", color = colors.accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    Button(
                        onClick = { showDialog = false },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = colors.accent)
                    ) {
                        Text("Close Report", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun SmartDashboardCustomizer(
    viewModel: MainViewModel,
    onDismiss: () -> Unit
) {
    val colors = SolioTheme.colors
    val cards by viewModel.dashboardCards.collectAsState()
    val hidden by viewModel.hiddenCards.collectAsState()
    val pinned by viewModel.pinnedCards.collectAsState()

    Dialog(onDismissRequest = onDismiss) {
        Card(
            colors = CardDefaults.cardColors(containerColor = colors.card),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, colors.divider, RoundedCornerShape(20.dp))
        ) {
            Column(modifier = Modifier.padding(20.dp).verticalScroll(rememberScrollState())) {
                Text("SMART DASHBOARD LAYOUT", color = colors.accent, fontSize = 14.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                Spacer(modifier = Modifier.height(12.dp))

                cards.forEachIndexed { index, cardId ->
                    val isHidden = hidden.contains(cardId)
                    val isPinned = pinned.contains(cardId)

                    val cardLabel = when (cardId) {
                        "WALLET_BALANCE" -> "Wallet Balance"
                        "FINANCIAL_HEALTH" -> "Financial Health Score"
                        "CATEGORY_BUDGETS" -> "Category Budgets"
                        "EMERGENCY_FUND" -> "Emergency Fund Tracker"
                        "TRANSACTION_TEMPLATES" -> "Quick Templates"
                        "NO_SPEND_CHALLENGE" -> "No-Spend Challenge"
                        "SPENDING_FORECAST" -> "Spending Forecast"
                        "INCOME_EXPENSE" -> "Income & Expenses"
                        "MONTHLY_REVIEW" -> "Monthly Review"
                        "MERCHANT_INTEL" -> "Merchant Intelligence"
                        "ADVANCED_FILTERS" -> "Advanced Filters"
                        "DATA_INTEGRITY" -> "Data Integrity warnings"
                        "SPENDING_MAP" -> "Local Spending Map"
                        "YEAR_IN_REVIEW" -> "Year in Review"
                        "ARCHIVE_MODE" -> "Archive Mode settings"
                        "SAVINGS_GOALS" -> "Savings Goals"
                        "SPENDING_INSIGHTS" -> "Spending Insights"
                        "RECURRING_TXS" -> "Recurring Transactions"
                        "RECENT_TXS" -> "Recent Transactions"
                        else -> cardId
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .background(colors.background, RoundedCornerShape(10.dp))
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(cardLabel, color = colors.primaryText, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Text(if (isPinned) "Pinned" else if (isHidden) "Hidden" else "Visible", color = colors.secondaryText, fontSize = 9.sp)
                        }

                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            // Move Up
                            IconButton(
                                onClick = {
                                    if (index > 0) {
                                        val newList = cards.toMutableList()
                                        newList.removeAt(index)
                                        newList.add(index - 1, cardId)
                                        viewModel.updateDashboardLayout(newList, hidden, pinned)
                                    }
                                },
                                modifier = Modifier.size(24.dp),
                                enabled = index > 0
                            ) {
                                Icon(imageVector = Icons.Filled.ArrowUpward, contentDescription = "Move Up", tint = colors.secondaryText, modifier = Modifier.size(12.dp))
                            }

                            // Move Down
                            IconButton(
                                onClick = {
                                    if (index < cards.size - 1) {
                                        val newList = cards.toMutableList()
                                        newList.removeAt(index)
                                        newList.add(index + 1, cardId)
                                        viewModel.updateDashboardLayout(newList, hidden, pinned)
                                    }
                                },
                                modifier = Modifier.size(24.dp),
                                enabled = index < cards.size - 1
                            ) {
                                Icon(imageVector = Icons.Filled.ArrowDownward, contentDescription = "Move Down", tint = colors.secondaryText, modifier = Modifier.size(12.dp))
                            }

                            // Pin / Unpin Toggle
                            IconButton(
                                onClick = {
                                    val newPinned = pinned.toMutableSet()
                                    if (isPinned) newPinned.remove(cardId) else newPinned.add(cardId)
                                    viewModel.updateDashboardLayout(cards, hidden, newPinned)
                                },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(
                                    imageVector = if (isPinned) Icons.Filled.PushPin else Icons.Filled.PinEnd,
                                    contentDescription = "Pin / Unpin",
                                    tint = if (isPinned) colors.accent else colors.secondaryText,
                                    modifier = Modifier.size(12.dp)
                                )
                            }

                            // Hide / Show Switch
                            Switch(
                                checked = !isHidden,
                                onCheckedChange = { isVisible ->
                                    val newHidden = hidden.toMutableSet()
                                    if (isVisible) newHidden.remove(cardId) else newHidden.add(cardId)
                                    viewModel.updateDashboardLayout(cards, newHidden, pinned)
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = colors.success,
                                    checkedTrackColor = colors.success.copy(alpha = 0.3f)
                                ),
                                modifier = Modifier.scale(0.7f)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                Button(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent)
                ) {
                    Text("Apply Layout", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
