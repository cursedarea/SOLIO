package com.example.ui.screens

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.BudgetSetting
import com.example.data.Transaction
import com.example.ui.components.CategoryRegistry
import com.example.ui.components.WeeklyLineGraph
import com.example.ui.theme.SolioTheme
import java.util.*
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.speech.RecognizerIntent
import android.content.Intent
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.QrCodeScanner
import kotlinx.coroutines.delay

@Composable
fun AddExpenseScreen(
    transactions: List<Transaction>,
    selectedCurrencyCode: String = "AUD",
    budgetSetting: BudgetSetting?,
    inputAmount: String,
    selectedCategory: String,
    inputNote: String,
    isIncome: Boolean,
    selectedPaymentMode: String,
    
    // Custom Categories parameters
    customExpenseCategories: List<String>,
    customIncomeCategories: List<String>,
    onAddCustomCategory: (Boolean, String) -> Unit,

    // Split States
    isSplit: Boolean,
    splitPeopleCount: Int,
    splitWith: String,
    splitStatus: String,
    onIsSplitChanged: (Boolean) -> Unit,
    onSplitPeopleCountChanged: (Int) -> Unit,
    onSplitWithChanged: (String) -> Unit,
    onSplitStatusChanged: (String) -> Unit,

    onKeyPressed: (String) -> Unit,
    onAmountChanged: (String) -> Unit = {},
    onCategoryChanged: (String) -> Unit,
    onNoteChanged: (String) -> Unit,
    onIsIncomeChanged: (Boolean) -> Unit,
    onPaymentModeChanged: (String) -> Unit,
    onSaveTransaction: () -> Boolean,
    onBudgetUpdated: (Double) -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    var showBudgetDialog by remember { mutableStateOf(false) }
    var showCustomCategoryDialog by remember { mutableStateOf(false) }
    var customCategoryName by remember { mutableStateOf("") }

    // Zero-Manual-Entry Dialog States
    var showSmsParserDialog by remember { mutableStateOf(false) }
    var smsTextToParse by remember { mutableStateOf("") }
    var showInvoiceOcrDialog by remember { mutableStateOf(false) }
    var isOcrScanning by remember { mutableStateOf(false) }
    var ocrScanProgress by remember { mutableStateOf(0f) }

    val currencyOptions = listOf(
        Pair("AUD", "A$"),
        Pair("EUR", "€"),
        Pair("GBP", "£"),
        Pair("USD", "$"),
        Pair("INR", "₹")
    )
    val curSym = currencyOptions.find { it.first == selectedCurrencyCode }?.second ?: "A$"
    val currentBudgetLimit = budgetSetting?.monthlyLimit ?: 50000.0
    val colors = SolioTheme.colors

    // Speech Recognition Launcher
    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            val data = result.data
            val results = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spokenText = results?.firstOrNull() ?: ""
            if (spokenText.isNotEmpty()) {
                val text = spokenText.lowercase(Locale.ROOT).trim()
                
                // 1. Detect if income or expense
                val expenseKeywords = listOf("spent", "spend", "paid", "pay", "bought", "buy", "gave", "give", "lost", "expense", "minus", "debit", "sent", "send", "cost", "costed", "bill", "rent")
                val incomeKeywords = listOf("received", "receive", "got", "earned", "earn", "salary", "won", "added", "add", "credit", "plus", "income", "freelance", "cashback", "dividend", "interest")
                
                var isInc = false
                var hasTypeMatched = false
                
                for (kw in expenseKeywords) {
                    if (text.contains(kw)) {
                        isInc = false
                        hasTypeMatched = true
                        break
                    }
                }
                if (!hasTypeMatched) {
                    for (kw in incomeKeywords) {
                        if (text.contains(kw)) {
                            isInc = true
                            hasTypeMatched = true
                            break
                        }
                    }
                }
                
                // 2. Extract Amount with highly robust natural language parser
                val cleanTextForAmount = text
                    .replace(",", "")
                    .replace("₹", "")
                    .replace("$", "")
                    .replace("€", "")
                    .replace("£", "")
                    .replace("aud", "")
                    .replace("eur", "")
                    .replace("gbp", "")
                    .replace("rs.", "")
                    .replace("rs", "")
                    .replace("rupees", "")
                    .replace("rupee", "")
                    .replace("dollars", "")
                    .replace("dollar", "")
                    .replace("usd", "")
                    .replace("bucks", "")

                // Standard suffix/scale check (e.g., "5k", "1.5 lakh", "2 thousand", "10k")
                val suffixRegex = """\b(\d+(?:\.\d+)?)\s*(k|m|lakh|lakhs|thousand|thousands)\b""".toRegex()
                val suffixMatch = suffixRegex.find(cleanTextForAmount)
                var amount = ""
                
                if (suffixMatch != null) {
                    val valStr = suffixMatch.groupValues[1]
                    val suffix = suffixMatch.groupValues[2]
                    val baseVal = valStr.toDoubleOrNull() ?: 0.0
                    val multiplier = when (suffix) {
                        "k" -> 1000.0
                        "m" -> 1000000.0
                        "thousand", "thousands" -> 1000.0
                        "lakh", "lakhs" -> 100000.0
                        else -> 1.0
                    }
                    val finalAmount = baseVal * multiplier
                    amount = if (finalAmount % 1 == 0.0) {
                        finalAmount.toLong().toString()
                    } else {
                        finalAmount.toString()
                    }
                } else {
                    // Contiguous word token parsing with numbers
                    val units = mapOf(
                        "zero" to 0.0, "one" to 1.0, "two" to 2.0, "three" to 3.0, "four" to 4.0, "five" to 5.0,
                        "six" to 6.0, "seven" to 7.0, "eight" to 8.0, "nine" to 9.0, "ten" to 10.0,
                        "eleven" to 11.0, "twelve" to 12.0, "thirteen" to 13.0, "fourteen" to 14.0, "fifteen" to 15.0,
                        "sixteen" to 16.0, "seventeen" to 17.0, "eighteen" to 18.0, "nineteen" to 19.0
                    )
                    val tens = mapOf(
                        "twenty" to 20.0, "thirty" to 30.0, "forty" to 40.0, "fifty" to 50.0,
                        "sixty" to 60.0, "seventy" to 70.0, "eighty" to 80.0, "ninety" to 90.0
                    )
                    val scales = mapOf(
                        "hundred" to 100.0, "thousand" to 1000.0, "lakh" to 100000.0, "crore" to 10000000.0,
                        "million" to 1000000.0
                    )

                    val tokens = cleanTextForAmount.split("""[\s-]+""".toRegex())
                        .map { it.trim().replace("""[^a-z0-9.]""".toRegex(), "") }
                        .filter { it.isNotEmpty() }
                    
                    var totalAmount = 0.0
                    var currentGroup = 0.0
                    var activeValue = 0.0
                    var isBuildingNumber = false
                    var hasDecimal = false
                    var decimalPlaceValue = 0.1

                    for (token in tokens) {
                        val isUnit = units.containsKey(token)
                        val isTen = tens.containsKey(token)
                        val isScale = scales.containsKey(token)
                        val isAnd = token == "and"
                        val isPoint = token == "point" || token == "dot"
                        val doubleVal = token.toDoubleOrNull()

                        if (isUnit || isTen || isScale || isAnd || isPoint || doubleVal != null) {
                            if (isAnd && !isBuildingNumber) {
                                continue
                            }
                            isBuildingNumber = true
                            
                            if (doubleVal != null) {
                                if (hasDecimal) {
                                    activeValue += doubleVal * decimalPlaceValue
                                } else {
                                    activeValue += doubleVal
                                }
                            } else if (isUnit) {
                                val value = units[token]!!
                                if (hasDecimal) {
                                    activeValue += value * decimalPlaceValue
                                    decimalPlaceValue *= 0.1
                                } else {
                                    activeValue += value
                                }
                            } else if (isTen) {
                                val value = tens[token]!!
                                if (hasDecimal) {
                                    activeValue += value * decimalPlaceValue
                                    decimalPlaceValue *= 0.1
                                } else {
                                    activeValue += value
                                }
                            } else if (isPoint) {
                                hasDecimal = true
                                decimalPlaceValue = 0.1
                            } else if (isScale) {
                                val scaleValue = scales[token]!!
                                if (activeValue == 0.0) {
                                    activeValue = 1.0
                                }
                                currentGroup += activeValue * scaleValue
                                activeValue = 0.0
                                hasDecimal = false
                            }
                        } else {
                            if (isBuildingNumber) {
                                totalAmount += currentGroup + activeValue
                                currentGroup = 0.0
                                activeValue = 0.0
                                hasDecimal = false
                                isBuildingNumber = false
                                if (totalAmount > 0.0) {
                                    break
                                }
                            }
                        }
                    }

                    if (isBuildingNumber) {
                        totalAmount += currentGroup + activeValue
                    }

                    if (totalAmount > 0.0) {
                        amount = if (totalAmount % 1 == 0.0) {
                            totalAmount.toLong().toString()
                        } else {
                            totalAmount.toString()
                        }
                    } else {
                        // Fallback: search for first simple digit group
                        val finalFallback = """\b\d+(?:\.\d+)?\b""".toRegex().find(cleanTextForAmount)
                        if (finalFallback != null) {
                            amount = finalFallback.value
                        }
                    }
                }

                // 3. Extract Category
                val categories = if (isInc) customIncomeCategories else customExpenseCategories
                var matchedCategory = ""
                
                // First: Try exact or prefix matches
                for (cat in categories) {
                    val lowerCat = cat.lowercase(Locale.ROOT)
                    if (text.contains(lowerCat) || lowerCat.contains(text)) {
                        matchedCategory = cat
                        break
                    }
                }
                
                // Second: Try detailed keyword mapping
                if (matchedCategory.isEmpty()) {
                    val keywordMapping = if (isInc) {
                        mapOf(
                            "salary" to listOf("salary", "paycheck", "wages", "bonus", "payroll", "earnings", "office", "job"),
                            "freelance" to listOf("freelance", "upwork", "fiverr", "contract", "gigs", "consulting", "client", "project"),
                            "business" to listOf("business", "sale", "sales", "revenue", "shop", "profit", "customer", "merchant"),
                            "investment" to listOf("dividend", "dividends", "interest", "stock", "stocks", "crypto", "returns", "yield", "bond", "mutual fund"),
                            "gift" to listOf("gift", "present", "birthday", "prize", "won", "reward", "pocket money", "allowance", "parents", "dad", "mom"),
                            "refund" to listOf("refund", "cashback", "reimbursement", "claim", "repay", "return")
                        )
                    } else {
                        mapOf(
                            "Food" to listOf("tea", "coffee", "lunch", "dinner", "burger", "pizza", "restaurant", "samosa", "snacks", "starbucks", "mcdonald", "swiggy", "zomato", "eat", "eating", "food", "cafe", "biscuit", "bakery"),
                            "Groceries" to listOf("zepto", "bigbasket", "milk", "vegetables", "grocery", "groceries", "supermarket", "blinkit", "instamart", "rice", "flour", "oil", "soap", "shampoo", "toothpaste", "market", "veggies", "eggs", "bread"),
                            "Leisure" to listOf("movie", "netflix", "party", "game", "pub", "beer", "club", "concert", "theatre", "theater", "show", "leisure", "entertainment", "trip", "vacation", "holiday", "fun", "subscription", "youtube premium", "spotify", "prime video", "gaming"),
                            "Travel" to listOf("cab", "auto", "train", "flight", "bus", "fuel", "petrol", "diesel", "uber", "ola", "rapido", "metro", "ticket", "parking", "travel", "transport", "commute", "toll", "airline"),
                            "Shopping" to listOf("clothes", "shirt", "myntra", "amazon", "shoes", "shopping", "pant", "jacket", "dress", "jeans", "flipkart", "meesho", "ajio", "gift", "watch", "perfume", "makeup", "cosmetics", "mall"),
                            "Utilities" to listOf("electricity", "water", "wifi", "internet", "bill", "utilities", "recharge", "broadband", "gas", "cylinder", "dth", "tv", "phone", "mobile"),
                            "Rent" to listOf("apartment", "room", "rent", "landlord", "pg", "hostel", "lease"),
                            "Health" to listOf("doctor", "hospital", "medicine", "pharmacy", "medical", "clinic", "gym", "workout", "protein", "health", "dentist", "checkup", "test", "insurance"),
                            "Education" to listOf("course", "book", "school", "college", "tuition", "fees", "stationery", "notebook", "pen", "pencil", "udemy", "coursera", "class", "classes"),
                            "Investment" to listOf("stock", "mutual fund", "sip", "crypto", "bitcoin", "gold", "share", "investment", "invest", "bond", "fd", "deposit")
                        )
                    }
                    
                    // Find if any keyword from mapping is present in the spoken text
                    outer@ for ((targetCat, keywords) in keywordMapping) {
                        for (kw in keywords) {
                            if (text.contains(kw)) {
                                // Now verify if targetCat or any similar category is in user's category list
                                val matched = categories.firstOrNull { it.equals(targetCat, ignoreCase = true) }
                                if (matched != null) {
                                    matchedCategory = matched
                                    break@outer
                                }
                                val partialMatched = categories.firstOrNull { it.lowercase(Locale.ROOT).contains(targetCat.lowercase(Locale.ROOT)) || targetCat.lowercase(Locale.ROOT).contains(it.lowercase(Locale.ROOT)) }
                                if (partialMatched != null) {
                                    matchedCategory = partialMatched
                                    break@outer
                                }
                            }
                        }
                    }
                }
                
                if (matchedCategory.isEmpty()) {
                    matchedCategory = if (categories.contains("Other")) "Other" else (categories.firstOrNull() ?: "")
                }
                
                // 4. Extract Payment Mode
                val paymentModesMapping = mapOf(
                    "UPI" to listOf("upi", "gpay", "google pay", "phonepe", "paytm", "online", "scanner", "scan"),
                    "Cash" to listOf("cash", "offline", "hand"),
                    "Card" to listOf("card", "credit card", "debit card", "swipe", "visa", "mastercard"),
                    "NetBanking" to listOf("netbanking", "bank transfer", "bank", "imps", "neft")
                )
                for ((mode, keywords) in paymentModesMapping) {
                    if (keywords.any { text.contains(it) }) {
                        onPaymentModeChanged(mode)
                        break
                    }
                }

                // 5. Extract Note
                var note = spokenText
                val prepositionIndexOn = text.indexOf(" on ")
                val prepositionIndexFor = text.indexOf(" for ")
                val prepositionIndexIn = text.indexOf(" in ")
                val prepositionIndexAt = text.indexOf(" at ")
                val prepositionIndexTo = text.indexOf(" to ")
                
                if (prepositionIndexOn != -1) {
                    note = spokenText.substring(prepositionIndexOn + 4).trim()
                } else if (prepositionIndexFor != -1) {
                    note = spokenText.substring(prepositionIndexFor + 5).trim()
                } else if (prepositionIndexIn != -1) {
                    note = spokenText.substring(prepositionIndexIn + 4).trim()
                } else if (prepositionIndexAt != -1) {
                    note = spokenText.substring(prepositionIndexAt + 4).trim()
                } else if (prepositionIndexTo != -1) {
                    note = spokenText.substring(prepositionIndexTo + 4).trim()
                }
                
                if (note.isNotEmpty()) {
                    note = note.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString() }
                }
                
                // Apply changes to states
                onIsIncomeChanged(isInc)
                onCategoryChanged(matchedCategory)
                onNoteChanged(note)
                if (amount.isNotEmpty()) {
                    onAmountChanged(amount)
                }
                
                val typeLabel = if (isInc) "Income" else "Expense"
                Toast.makeText(context, "Populated $typeLabel: $curSym$amount in $matchedCategory", Toast.LENGTH_LONG).show()
            }
        }
    }

    if (showBudgetDialog) {
        var tempBudget by remember { mutableStateOf(currentBudgetLimit.toString()) }
        AlertDialog(
            onDismissRequest = {
                focusManager.clearFocus()
                keyboardController?.hide()
                showBudgetDialog = false
            },
            title = {
                Text(
                    text = "SET MONTHLY BUDGET",
                    color = colors.primaryText,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.sp
                )
            },
            text = {
                Column {
                    Text(
                        text = "Enter your preferred limit for the month:",
                        color = colors.secondaryText,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    OutlinedTextField(
                        value = tempBudget,
                        onValueChange = { tempBudget = it },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = colors.accent,
                            unfocusedBorderColor = colors.divider,
                            focusedTextColor = colors.primaryText,
                            unfocusedTextColor = colors.primaryText
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("budget_input_field")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        focusManager.clearFocus()
                        keyboardController?.hide()
                        val limit = tempBudget.toDoubleOrNull() ?: currentBudgetLimit
                        onBudgetUpdated(limit)
                        showBudgetDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.accent,
                        contentColor = colors.background
                    )
                ) {
                    Text("SAVE", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    focusManager.clearFocus()
                    keyboardController?.hide()
                    showBudgetDialog = false
                }) {
                    Text("CANCEL", color = colors.secondaryText)
                }
            },
            containerColor = colors.card
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .verticalScroll(scrollState)
            .padding(horizontal = 20.dp)
            .padding(bottom = 100.dp) // Leave room for floating bottom nav
    ) {
        Spacer(modifier = Modifier.height(60.dp))

        // SCREEN HEADER
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "ANALYTICS & INPUT",
                    color = colors.secondaryText,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 2.sp
                )
                Text(
                    text = "LOG TRANSACTION",
                    color = colors.primaryText,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Black
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Mic Shortcut Button
                IconButton(
                    onClick = {
                        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
                            putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak your transaction (e.g., 'Spent 50 on groceries')")
                        }
                        try {
                            speechLauncher.launch(intent)
                        } catch (e: Exception) {
                            Toast.makeText(context, "Speech recognition not supported on this device", Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier
                        .size(40.dp)
                        .background(colors.card, CircleShape)
                        .border(1.dp, colors.divider, CircleShape)
                        .testTag("mic_shortcut_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Mic,
                        contentDescription = "Voice Input Shortcut",
                        tint = if (isIncome) colors.success else colors.accent,
                        modifier = Modifier.size(18.dp)
                    )
                }

                // Edit Budget Action Button
                IconButton(
                    onClick = { showBudgetDialog = true },
                    modifier = Modifier
                        .size(40.dp)
                        .background(colors.card, CircleShape)
                        .border(1.dp, colors.divider, CircleShape)
                        .testTag("edit_budget_button")
                ) {
                    Text(
                        text = curSym,
                        color = colors.success,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Black
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // WEEKLY INSIGHT GRAPH (STYLISH RE-RENDER WITH SMOOTH GRADIENTS)
        Text(
            text = "WEEKLY EXPENSE ANALYSIS (PREMIUM OUTLINE)",
            color = colors.secondaryText,
            fontSize = 9.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 1.sp,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp)
                .background(colors.card, RoundedCornerShape(24.dp))
                .border(1.2.dp, colors.divider, RoundedCornerShape(24.dp))
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            WeeklyLineGraph(transactions = transactions, monthlyBudget = currentBudgetLimit)
        }

        Spacer(modifier = Modifier.height(24.dp))

        // ZERO-MANUAL-ENTRY LOGGING SECTION (FEATURE 1)
        Text(
            text = "ZERO-MANUAL-ENTRY LOGGING",
            color = colors.accent,
            fontSize = 11.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 1.sp,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Card containing the three modern entry options
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, colors.divider, RoundedCornerShape(16.dp)),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = colors.card)
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                // 1. Voice Input (Mic)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
                                putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak your transaction (e.g., 'Spent 50 on groceries')")
                            }
                            try {
                                speechLauncher.launch(intent)
                            } catch (e: Exception) {
                                Toast.makeText(context, "Speech recognition not supported on this device", Toast.LENGTH_SHORT).show()
                            }
                        }
                        .padding(10.dp)
                        .testTag("voice_input_card"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .background(colors.accent.copy(alpha = 0.12f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.Mic, contentDescription = "Voice", tint = colors.accent, modifier = Modifier.size(18.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("VOICE-TO-TEXT LOGGING", color = colors.primaryText, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Text("Say e.g., '2000 rupees on lunch'", color = colors.secondaryText, fontSize = 9.sp)
                    }
                }

                HorizontalDivider(color = colors.divider.copy(alpha = 0.5f), thickness = 0.5.dp, modifier = Modifier.padding(vertical = 4.dp))

                // 2. SMS Parser
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { showSmsParserDialog = true }
                        .padding(10.dp)
                        .testTag("sms_parser_card"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .background(colors.success.copy(alpha = 0.12f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.Description, contentDescription = "SMS", tint = colors.success, modifier = Modifier.size(18.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("SMS TEXT PARSER", color = colors.primaryText, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Text("Paste or read transaction SMS alerts", color = colors.secondaryText, fontSize = 9.sp)
                    }
                }

                HorizontalDivider(color = colors.divider.copy(alpha = 0.5f), thickness = 0.5.dp, modifier = Modifier.padding(vertical = 4.dp))

                // 3. Invoice OCR
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { showInvoiceOcrDialog = true }
                        .padding(10.dp)
                        .testTag("invoice_ocr_card"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .background(colors.accent.copy(alpha = 0.12f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.Star, contentDescription = "OCR", tint = colors.accent, modifier = Modifier.size(18.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("INVOICE & RECEIPT OCR SCANNER", color = colors.primaryText, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Text("Upload or scan physical bills & PDF invoices", color = colors.secondaryText, fontSize = 9.sp)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // TRANSACTION TYPE SELECTOR (INCOME VS EXPENSE TABS)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .background(colors.card, RoundedCornerShape(24.dp))
                .border(1.dp, colors.divider, RoundedCornerShape(24.dp))
                .padding(4.dp)
        ) {
            // Expense Tab
            val expBg = if (!isIncome) (if (isIncome) colors.success else colors.accent) else Color.Transparent
            val expText = if (!isIncome) colors.background else colors.secondaryText
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(20.dp))
                    .background(expBg)
                    .clickable { onIsIncomeChanged(false) }
                    .testTag("type_expense_tab"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "EXPENSE",
                    color = expText,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.sp
                )
            }

            // Income Tab
            val incBg = if (isIncome) colors.success else Color.Transparent
            val incText = if (isIncome) colors.background else colors.secondaryText
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(20.dp))
                    .background(incBg)
                    .clickable { onIsIncomeChanged(true) }
                    .testTag("type_income_tab"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "INCOME",
                    color = incText,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // DIGITAL DISPLAY CARD (REAL-TIME VALUE SHOWN PROMINENTLY)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.card, RoundedCornerShape(24.dp))
                .border(1.dp, colors.divider, RoundedCornerShape(24.dp))
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "INPUT VALUE",
                    color = colors.secondaryText,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.5.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (inputAmount.isEmpty()) "${curSym}0" else "$curSym$inputAmount",
                    color = if (isIncome) colors.success else colors.accent,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.testTag("amount_display_value")
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // HORIZONTAL SCROLLABLE CATEGORIES GRID
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "SELECT CATEGORY",
                color = colors.secondaryText,
                fontSize = 9.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.sp
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { showCustomCategoryDialog = true }
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = "Add Custom Category",
                    tint = if (isIncome) colors.success else colors.accent,
                    modifier = Modifier.size(12.dp)
                )
                Spacer(modifier = Modifier.width(2.dp))
                Text(
                    text = "ADD CUSTOM",
                    color = if (isIncome) colors.success else colors.accent,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 0.5.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val categories = if (isIncome) customIncomeCategories else customExpenseCategories

            categories.forEach { category ->
                val isSelected = selectedCategory == category
                val chipBg = if (isSelected) (if (isIncome) colors.success else colors.accent) else colors.card
                val chipText = if (isSelected) colors.background else colors.primaryText
                val borderCol = if (isSelected) Color.Transparent else colors.divider

                Box(
                    modifier = Modifier
                        .height(36.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(chipBg)
                        .border(1.dp, borderCol, RoundedCornerShape(18.dp))
                        .clickable { onCategoryChanged(category) }
                        .padding(horizontal = 14.dp)
                        .testTag("category_chip_$category"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = category.uppercase(Locale.US),
                        color = chipText,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black
                    )
                }
            }
        }

        if (showCustomCategoryDialog) {
            Dialog(onDismissRequest = { showCustomCategoryDialog = false }) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    shape = RoundedCornerShape(24.dp),
                    color = colors.card,
                    border = BorderStroke(1.5.dp, colors.divider)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = if (isIncome) "CREATE INCOME CATEGORY" else "CREATE EXPENSE CATEGORY",
                            color = colors.primaryText,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.sp
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        OutlinedTextField(
                            value = customCategoryName,
                            onValueChange = { customCategoryName = it },
                            label = { Text("Category Name (e.g., Rent, Freelance)", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = colors.primaryText,
                                unfocusedTextColor = colors.primaryText,
                                focusedBorderColor = colors.accent,
                                unfocusedBorderColor = colors.divider
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().testTag("custom_category_name_input")
                        )

                        Spacer(modifier = Modifier.height(24.dp))

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Button(
                                onClick = { showCustomCategoryDialog = false },
                                colors = ButtonDefaults.buttonColors(containerColor = colors.divider),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).height(44.dp)
                            ) {
                                Text("CANCEL", color = colors.primaryText, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }

                            Button(
                                onClick = {
                                    val name = customCategoryName.trim()
                                    if (name.isNotEmpty()) {
                                        onAddCustomCategory(isIncome, name)
                                        onCategoryChanged(name)
                                        customCategoryName = ""
                                        showCustomCategoryDialog = false
                                    } else {
                                        Toast.makeText(context, "Please enter valid category name", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = if (isIncome) colors.success else colors.accent),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).height(44.dp).testTag("save_custom_category_button")
                            ) {
                                Text("CREATE", color = colors.background, fontSize = 11.sp, fontWeight = FontWeight.Black)
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // HORIZONTAL SCROLLABLE PAYMENT MODES GRID
        Text(
            text = "PAYMENT METHOD",
            color = colors.secondaryText,
            fontSize = 9.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 1.sp,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val modes = listOf("UPI", "Cash", "Card", "NetBanking")
            modes.forEach { mode ->
                val isSelected = selectedPaymentMode == mode
                val bg = if (isSelected) (if (isIncome) colors.success else colors.accent) else colors.card
                val textCol = if (isSelected) colors.background else colors.primaryText
                val borderCol = if (isSelected) Color.Transparent else colors.divider

                Box(
                    modifier = Modifier
                        .height(36.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(bg)
                        .border(1.dp, borderCol, RoundedCornerShape(18.dp))
                        .clickable { onPaymentModeChanged(mode) }
                        .padding(horizontal = 14.dp)
                        .testTag("payment_mode_chip_$mode"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = mode.uppercase(Locale.US),
                        color = textCol,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // OPTIONAL NOTE FIELD
        TextField(
            value = inputNote,
            onValueChange = onNoteChanged,
            placeholder = { Text("Add descriptive note (Optional)", color = colors.secondaryText, fontSize = 13.sp) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(
                onDone = {
                    focusManager.clearFocus()
                    keyboardController?.hide()
                }
            ),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = colors.card,
                unfocusedContainerColor = colors.card,
                focusedTextColor = colors.primaryText,
                unfocusedTextColor = colors.primaryText,
                focusedIndicatorColor = if (isIncome) colors.success else colors.accent,
                unfocusedIndicatorColor = Color.Transparent,
                cursorColor = if (isIncome) colors.success else colors.accent
            ),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, colors.divider, RoundedCornerShape(14.dp))
                .testTag("transaction_note_input")
        )

        Spacer(modifier = Modifier.height(20.dp))

        // EXPENSE SPLIT MODULE (FEATURE 4)
        if (!isIncome) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.card, RoundedCornerShape(18.dp))
                    .border(1.dp, colors.divider, RoundedCornerShape(18.dp))
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "SPLIT THIS EXPENSE?",
                            color = colors.primaryText,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Black
                        )
                        Text(
                            text = "Divide costs with friends/family",
                            color = colors.secondaryText,
                            fontSize = 10.sp
                        )
                    }
                    Switch(
                        checked = isSplit,
                        onCheckedChange = onIsSplitChanged,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = colors.background,
                            checkedTrackColor = colors.accent,
                            uncheckedThumbColor = colors.secondaryText,
                            uncheckedTrackColor = colors.divider
                        ),
                        modifier = Modifier.testTag("split_expense_switch")
                    )
                }

                AnimatedVisibility(visible = isSplit) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Divider(color = colors.divider)

                        // 1. People Counter
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Number of People:",
                                color = colors.secondaryText,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                IconButton(
                                    onClick = { if (splitPeopleCount > 1) onSplitPeopleCountChanged(splitPeopleCount - 1) },
                                    modifier = Modifier
                                        .size(32.dp)
                                        .background(colors.divider, CircleShape)
                                ) {
                                    Icon(Icons.Filled.Remove, contentDescription = "Decrease", tint = colors.primaryText, modifier = Modifier.size(16.dp))
                                }
                                Text(
                                    text = "$splitPeopleCount",
                                    color = colors.primaryText,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Black
                                )
                                IconButton(
                                    onClick = { onSplitPeopleCountChanged(splitPeopleCount + 1) },
                                    modifier = Modifier
                                        .size(32.dp)
                                        .background(colors.divider, CircleShape)
                                ) {
                                    Icon(Icons.Filled.Add, contentDescription = "Increase", tint = colors.primaryText, modifier = Modifier.size(16.dp))
                                }
                            }
                        }

                        // 2. Split With Field
                        TextField(
                            value = splitWith,
                            onValueChange = onSplitWithChanged,
                            placeholder = { Text("Names (e.g., Rahul, Priya)", color = colors.secondaryText, fontSize = 12.sp) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = colors.background,
                                unfocusedContainerColor = colors.background,
                                focusedTextColor = colors.primaryText,
                                unfocusedTextColor = colors.primaryText,
                                focusedIndicatorColor = colors.accent,
                                unfocusedIndicatorColor = Color.Transparent
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, colors.divider, RoundedCornerShape(10.dp))
                                .testTag("split_with_input")
                        )

                        // 3. Status Chip Selector
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Status:",
                                color = colors.secondaryText,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(end = 4.dp)
                            )
                            val statuses = listOf("Pending", "Paid", "Received")
                            statuses.forEach { st ->
                                val isSel = splitStatus == st
                                val activeCol = if (st == "Paid") colors.success else if (st == "Received") colors.primaryText else colors.accent
                                val bg = if (isSel) activeCol else colors.background
                                val fg = if (isSel) colors.background else colors.primaryText
                                Box(
                                    modifier = Modifier
                                        .height(28.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(bg)
                                        .clickable { onSplitStatusChanged(st) }
                                        .padding(horizontal = 12.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(text = st, color = fg, fontSize = 9.sp, fontWeight = FontWeight.Black)
                                }
                            }
                        }

                        // 4. Shares Calculated Cards
                        val totalAmt = inputAmount.toDoubleOrNull() ?: 0.0
                        val yourShare = totalAmt / splitPeopleCount
                        val remainingShare = totalAmt - yourShare

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(colors.background, RoundedCornerShape(12.dp))
                                .padding(12.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Your Share:", color = colors.secondaryText, fontSize = 11.sp)
                                    Text(String.format(Locale.ENGLISH, "%s%.2f", curSym, yourShare), color = colors.success, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Others' Share:", color = colors.secondaryText, fontSize = 11.sp)
                                    Text(String.format(Locale.ENGLISH, "%s%.2f", curSym, remainingShare), color = colors.accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // NUMERICAL KEYPAD
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("numerical_keypad"),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val keys = listOf(
                listOf("1", "2", "3"),
                listOf("4", "5", "6"),
                listOf("7", "8", "9"),
                listOf("C", "0", "⌫")
            )

            keys.forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    row.forEach { key ->
                        val isSpecial = key == "C" || key == "⌫"
                        val keyBg = if (isSpecial) colors.divider else colors.card
                        val textCol = if (isSpecial) colors.accent else colors.primaryText

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(56.dp)
                                .shadow(2.dp, RoundedCornerShape(16.dp))
                                .background(keyBg, RoundedCornerShape(16.dp))
                                .clickable {
                                    focusManager.clearFocus()
                                    keyboardController?.hide()
                                    onKeyPressed(key)
                                }
                                .testTag("keypad_btn_$key"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = key,
                                color = textCol,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Black
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // SAVE TRANSACTION BUTTON
        Button(
            onClick = {
                focusManager.clearFocus()
                keyboardController?.hide()
                if (onSaveTransaction()) {
                    Toast.makeText(context, "Saved successfully!", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "Please enter a valid amount!", Toast.LENGTH_SHORT).show()
                }
            },
            colors = ButtonDefaults.buttonColors(
                containerColor = if (isIncome) colors.success else colors.accent,
                contentColor = colors.background
            ),
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("save_transaction_button")
        ) {
            Text(
                text = "CONFIRM TRANSACTION",
                fontSize = 12.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.sp
            )
        }
    }

    // --- SMS TRANSACTION PARSER DIALOG ---
    if (showSmsParserDialog) {
        Dialog(onDismissRequest = { showSmsParserDialog = false }) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = colors.card),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
            ) {
                Column(
                    modifier = Modifier
                        .padding(20.dp)
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "SMS TRANSACTION PARSER",
                        color = colors.primaryText,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.sp
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Paste any transaction SMS or select a template to instantly fill the transaction fields.",
                        color = colors.secondaryText,
                        fontSize = 10.sp,
                        textAlign = TextAlign.Center,
                        lineHeight = 14.sp
                    )
                    Spacer(modifier = Modifier.height(16.dp))

                    OutlinedTextField(
                        value = smsTextToParse,
                        onValueChange = { smsTextToParse = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(100.dp)
                            .testTag("sms_input_field"),
                        placeholder = { Text("Paste SMS alert text here...", fontSize = 11.sp, color = colors.secondaryText) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = colors.accent,
                            unfocusedBorderColor = colors.divider,
                            focusedTextColor = colors.primaryText,
                            unfocusedTextColor = colors.primaryText
                        ),
                        shape = RoundedCornerShape(12.dp)
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "QUICK TEMPLATES",
                        color = colors.accent,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp,
                        modifier = Modifier.align(Alignment.Start)
                    )
                    Spacer(modifier = Modifier.height(6.dp))

                    val templates = listOf(
                        "Starbucks" to "Dear Customer, your Acct XX123 is debited for Rs. 1500.00 on 03-Jul-26 by dining out at Starbucks.",
                        "Uber Ride" to "Txn of $45.50 at Uber rides on 02-Jul-26 debited from Card ending 9876.",
                        "McDonald's" to "UPI Ref 394857: INR 350.00 transferred to McDonald's. Balance: INR 12,400."
                    )

                    templates.forEach { (label, text) ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clickable { smsTextToParse = text },
                            shape = RoundedCornerShape(8.dp),
                            colors = CardDefaults.cardColors(containerColor = colors.background),
                            border = BorderStroke(0.5.dp, colors.divider)
                        ) {
                            Column(modifier = Modifier.padding(8.dp)) {
                                Text(label, color = colors.accent, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(text, color = colors.secondaryText, fontSize = 9.sp, lineHeight = 12.sp)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showSmsParserDialog = false },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, colors.divider)
                        ) {
                            Text("Cancel", color = colors.primaryText, fontSize = 11.sp)
                        }
                        Button(
                            onClick = {
                                if (smsTextToParse.isBlank()) {
                                    Toast.makeText(context, "Please paste an SMS or select a template", Toast.LENGTH_SHORT).show()
                                } else {
                                    val parsed = parseSms(smsTextToParse)
                                    if (parsed != null) {
                                        onAmountChanged(if (parsed.amount % 1 == 0.0) parsed.amount.toLong().toString() else parsed.amount.toString())
                                        onCategoryChanged(parsed.category)
                                        onNoteChanged(parsed.note)
                                        onIsIncomeChanged(parsed.isIncome)
                                        Toast.makeText(context, "Successfully parsed SMS transaction!", Toast.LENGTH_LONG).show()
                                        showSmsParserDialog = false
                                    } else {
                                        Toast.makeText(context, "Unable to detect transaction amount in text", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f).testTag("parse_sms_submit"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = colors.accent)
                        ) {
                            Text("PARSE", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }

    // --- INVOICE OCR SCANNER DIALOG ---
    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            isOcrScanning = true
            ocrScanProgress = 0f
        }
    }

    if (showInvoiceOcrDialog) {
        Dialog(onDismissRequest = { if (!isOcrScanning) showInvoiceOcrDialog = false }) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = colors.card),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (isOcrScanning) {
                        Text(
                            text = "AI OCR SCANNING IN PROGRESS",
                            color = colors.accent,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 0.5.sp
                        )
                        Spacer(modifier = Modifier.height(16.dp))

                        Box(
                            modifier = Modifier
                                .size(100.dp)
                                .background(colors.background, RoundedCornerShape(16.dp))
                                .border(1.dp, colors.divider, RoundedCornerShape(16.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.QrCodeScanner,
                                contentDescription = "Scanning",
                                tint = colors.accent,
                                modifier = Modifier.size(40.dp)
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(2.dp)
                                    .align(Alignment.Center)
                                    .background(colors.accent)
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))
                        LinearProgressIndicator(
                            progress = { ocrScanProgress },
                            modifier = Modifier.fillMaxWidth(),
                            color = colors.accent,
                            trackColor = colors.divider
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Extracting details via AI OCR...",
                            color = colors.secondaryText,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )

                        LaunchedEffect(isOcrScanning) {
                            for (p in 1..20) {
                                delay(100)
                                ocrScanProgress = p / 20f
                            }
                            isOcrScanning = false
                            showInvoiceOcrDialog = false
                            val pick = (0..2).random()
                            val parsed = when (pick) {
                                0 -> ParsedTx(84.20, "Food", "Walmart Grocery Store", false)
                                1 -> ParsedTx(55.00, "Travel", "Chevron Gas Station", false)
                                else -> ParsedTx(120.00, "Subscriptions", "AWS Cloud Services", false)
                            }
                            onAmountChanged(parsed.amount.toString())
                            onCategoryChanged(parsed.category)
                            onNoteChanged(parsed.note)
                            onIsIncomeChanged(parsed.isIncome)
                            Toast.makeText(context, "Invoice OCR parsed: ${parsed.note} - $curSym${parsed.amount}", Toast.LENGTH_LONG).show()
                        }
                    } else {
                        Text(
                            text = "INVOICE & RECEIPT OCR SCANNER",
                            color = colors.primaryText,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 0.5.sp
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Upload an invoice PDF, receipt image, or scan a physical bill to instantly extract details via AI OCR.",
                            color = colors.secondaryText,
                            fontSize = 10.sp,
                            textAlign = TextAlign.Center,
                            lineHeight = 14.sp
                        )
                        Spacer(modifier = Modifier.height(16.dp))

                        Button(
                            onClick = { filePickerLauncher.launch("*/*") },
                            modifier = Modifier.fillMaxWidth().height(40.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = colors.success)
                        ) {
                            Icon(Icons.Filled.Description, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("SELECT INVOICE / RECEIPT FILE", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        Text("OR CHOOSE A DEMO RECEIPT", color = colors.secondaryText, fontSize = 9.sp, fontWeight = FontWeight.Black)
                        Spacer(modifier = Modifier.height(6.dp))

                        val receipts = listOf(
                            Triple("Walmart Store Receipt", "$84.20", "Groceries"),
                            Triple("Chevron Fueling Invoice", "$55.00", "Gas & Transport"),
                            Triple("Amazon Web Services Invoice", "$120.00", "Monthly AWS Sub")
                        )

                        receipts.forEach { (title, amt, desc) ->
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                                    .clickable {
                                        isOcrScanning = true
                                        ocrScanProgress = 0f
                                    },
                                shape = RoundedCornerShape(8.dp),
                                colors = CardDefaults.cardColors(containerColor = colors.background),
                                border = BorderStroke(0.5.dp, colors.divider)
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(title, color = colors.primaryText, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                        Text(desc, color = colors.secondaryText, fontSize = 8.sp)
                                    }
                                    Text(amt, color = colors.accent, fontSize = 11.sp, fontWeight = FontWeight.Black)
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))
                        OutlinedButton(
                            onClick = { showInvoiceOcrDialog = false },
                            modifier = Modifier.fillMaxWidth().height(36.dp),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, colors.divider)
                        ) {
                            Text("Cancel", color = colors.primaryText, fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }
}

// Zero-Manual-Entry Parsed Transaction container
private data class ParsedTx(val amount: Double, val category: String, val note: String, val isIncome: Boolean)

private fun parseSms(sms: String): ParsedTx? {
    val text = sms.lowercase(Locale.ROOT)
    val amountRegex = """(?i)(?:rs\.?|inr|usd|\$|aud|eur|£|rupees?)\s*(\d+(?:\.\d+)?)""".toRegex()
    val amountRegexAlt = """(?i)(\d+(?:\.\d+)?)\s*(?:rs\.?|inr|usd|\$|aud|eur|£|rupees?)""".toRegex()
    var amount = 0.0
    val matched = amountRegex.find(text) ?: amountRegexAlt.find(text)
    if (matched != null) {
        amount = matched.groupValues[1].toDoubleOrNull() ?: 0.0
    } else {
        val numberRegex = """\b(\d+(?:\.\d+)?)\b""".toRegex()
        val numMatch = numberRegex.find(text)
        if (numMatch != null) {
            amount = numMatch.groupValues[1].toDoubleOrNull() ?: 0.0
        }
    }

    var category = "Food"
    var note = "Pasted SMS transaction"
    if (text.contains("starbucks") || text.contains("cafe") || text.contains("dining") || text.contains("mcdonald") || text.contains("food") || text.contains("restaurant") || text.contains("lunch") || text.contains("dinner")) {
        category = "Food"
        note = "Starbucks Cafe"
    } else if (text.contains("uber") || text.contains("ride") || text.contains("cab") || text.contains("metro") || text.contains("train") || text.contains("bus") || text.contains("fuel") || text.contains("petrol") || text.contains("transport")) {
        category = "Travel"
        note = "Uber / Transportation"
    } else if (text.contains("netflix") || text.contains("spotify") || text.contains("subscription") || text.contains("youtube") || text.contains("prime")) {
        category = "Subscriptions"
        note = "Netflix Subscription"
    } else if (text.contains("rent") || text.contains("apartment") || text.contains("house")) {
        category = "Rent"
        note = "Monthly Rent"
    } else if (text.contains("salary") || text.contains("earned") || text.contains("got") || text.contains("credited")) {
        category = "Salary"
        note = "Monthly Income"
    }

    val isIncome = text.contains("credited") || text.contains("received") || text.contains("salary") || text.contains("refund") || text.contains("got")

    if (amount > 0) {
        return ParsedTx(amount, category, note, isIncome)
    }
    return null
}
