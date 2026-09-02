package com.example.ui.components

import android.content.Context
import com.example.data.SavingsGoal
import com.example.data.Transaction
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.*

// Advanced features models
data class FilterPreset(
    val name: String,
    val noteKeyword: String = "",
    val categories: List<String> = emptyList(),
    val paymentModes: List<String> = emptyList(),
    val minAmount: Double? = null,
    val maxAmount: Double? = null,
    val note: String = ""
) {
    fun toJson(): String {
        val obj = JSONObject()
        obj.put("name", name)
        obj.put("noteKeyword", noteKeyword)
        obj.put("categories", JSONArray(categories))
        obj.put("paymentModes", JSONArray(paymentModes))
        obj.put("minAmount", minAmount ?: -1.0)
        obj.put("maxAmount", maxAmount ?: -1.0)
        obj.put("note", note)
        return obj.toString()
    }

    companion object {
        fun fromJson(jsonStr: String): FilterPreset {
            val obj = JSONObject(jsonStr)
            val cats = mutableListOf<String>()
            val catsArr = obj.optJSONArray("categories")
            if (catsArr != null) {
                for (i in 0 until catsArr.length()) {
                    cats.add(catsArr.getString(i))
                }
            }
            val modes = mutableListOf<String>()
            val modesArr = obj.optJSONArray("paymentModes")
            if (modesArr != null) {
                for (i in 0 until modesArr.length()) {
                    modes.add(modesArr.getString(i))
                }
            }
            val minAmt = obj.optDouble("minAmount", -1.0)
            val maxAmt = obj.optDouble("maxAmount", -1.0)
            return FilterPreset(
                name = obj.getString("name"),
                noteKeyword = obj.optString("noteKeyword", ""),
                categories = cats,
                paymentModes = modes,
                minAmount = if (minAmt == -1.0) null else minAmt,
                maxAmount = if (maxAmt == -1.0) null else maxAmt,
                note = obj.optString("note", "")
            )
        }
    }
}

data class TransactionTemplate(
    val name: String,
    val amount: Double,
    val category: String,
    val note: String,
    val paymentMode: String,
    val isIncome: Boolean
) {
    fun toJson(): String {
        val obj = JSONObject()
        obj.put("name", name)
        obj.put("amount", amount)
        obj.put("category", category)
        obj.put("note", note)
        obj.put("paymentMode", paymentMode)
        obj.put("isIncome", isIncome)
        return obj.toString()
    }

    companion object {
        fun fromJson(jsonStr: String): TransactionTemplate {
            val obj = JSONObject(jsonStr)
            return TransactionTemplate(
                name = obj.getString("name"),
                amount = obj.getDouble("amount"),
                category = obj.getString("category"),
                note = obj.optString("note", ""),
                paymentMode = obj.optString("paymentMode", "UPI"),
                isIncome = obj.optBoolean("isIncome", false)
            )
        }
    }
}

data class FinancialHealthScore(
    val score: Int, // 0 to 100
    val budgetAdherenceScore: Int,
    val savingsRateScore: Int,
    val consistencyScore: Int,
    val noSpendScore: Int,
    val emergencyFundScore: Int,
    val explanations: List<String>
)

data class MonthlyReviewDetails(
    val monthName: String,
    val totalIncome: Double,
    val totalExpenses: Double,
    val totalSavings: Double,
    val biggestPurchase: Transaction?,
    val mostExpensiveCategory: String,
    val bestNoSpendStreak: Int,
    val percentChangeFromPrevMonth: Double?, // null if no prev month
    val topMerchants: List<Pair<String, Double>> // merchant name and amount
)

data class MerchantIntel(
    val merchantName: String,
    val lifetimeSpending: Double,
    val transactionCount: Int,
    val averageAmount: Double,
    val firstVisit: Long,
    val lastVisit: Long,
    val spendingTrend: String, // "Increasing", "Decreasing", "Stable"
    val favoritePaymentMethod: String
)

data class NoSpendChallengeState(
    val currentStreak: Int,
    val bestStreak: Int,
    val calendarDays: Map<Int, Boolean>, // day of month -> has spent
    val challengeDaysGoal: Int,
    val isGoalAchieved: Boolean
)

data class EmergencyFundDetails(
    val hasGoal: Boolean,
    val targetAmount: Double,
    val savedAmount: Double,
    val remainingAmount: Double,
    val progressPercentage: Double,
    val estimatedCompletionDate: String // e.g. "3 months" or a specific date
)

data class DataIntegrityIssue(
    val id: String,
    val type: String, // "DUPLICATE", "INVALID_VALUE", "MISSING_CATEGORY", "NEGATIVE_BALANCE", "BROKEN_REFERENCE"
    val description: String,
    val transactionId: Int? = null,
    val suggestedFix: String
)

object AdvancedFeaturesHelper {

    // 1. FINANCIAL HEALTH SCORE CALCULATOR
    fun calculateFinancialHealthScore(
        transactions: List<Transaction>,
        budgetLimit: Double,
        savingsGoals: List<SavingsGoal>,
        categoryBudgets: Map<String, Double>
    ): FinancialHealthScore {
        val now = Calendar.getInstance()
        val currentMonth = now.get(Calendar.MONTH)
        val currentYear = now.get(Calendar.YEAR)
        val dayOfMonth = now.get(Calendar.DAY_OF_MONTH)

        // Filter active transactions for current month
        val thisMonthTxs = transactions.filter { tx ->
            val cal = Calendar.getInstance().apply { timeInMillis = tx.timestamp }
            cal.get(Calendar.MONTH) == currentMonth && cal.get(Calendar.YEAR) == currentYear
        }

        val expenses = thisMonthTxs.filter { it.amount < 0 }
        val incomes = thisMonthTxs.filter { it.amount > 0 }

        val totalExpenses = expenses.sumOf { -it.amount }
        val totalIncome = incomes.sumOf { it.amount }

        // A. Budget Adherence Score (Max 30 pts)
        val budgetAdherenceScore: Int
        val budgetExplanation: String
        if (budgetLimit <= 0) {
            budgetAdherenceScore = 15
            budgetExplanation = "ℹ️ No monthly budget limit is set. Set one to track adherence."
        } else if (totalExpenses <= budgetLimit) {
            val ratio = totalExpenses / budgetLimit
            val points = 30 - (ratio * 15).toInt() // starts at 30, goes down to 15 when near budget limit
            budgetAdherenceScore = points.coerceIn(15, 30)
            budgetExplanation = "📈 Under Budget: You've utilized ${(ratio * 100).toInt()}% of your ₹${budgetLimit.toInt()} limit (+${budgetAdherenceScore} pts)"
        } else {
            budgetAdherenceScore = 5
            budgetExplanation = "⚠️ Over Budget: Spent ₹${(totalExpenses - budgetLimit).toInt()} more than your ₹${budgetLimit.toInt()} limit."
        }

        // B. Savings Rate Score (Max 20 pts)
        val savingsRateScore: Int
        val savingsExplanation: String
        val savings = totalIncome - totalExpenses
        if (totalIncome > 0) {
            val savingsRate = savings / totalIncome
            if (savingsRate > 0) {
                val points = (savingsRate * 20).toInt()
                savingsRateScore = points.coerceIn(0, 20)
                savingsExplanation = "💰 Saving Rate: You've saved ${(savingsRate * 100).toInt()}% of your income (+${savingsRateScore} pts)"
            } else {
                savingsRateScore = 0
                savingsExplanation = "⚠️ Negative Savings: You spent more than you earned this month."
            }
        } else {
            savingsRateScore = 10
            savingsExplanation = "ℹ️ No income recorded this month yet."
        }

        // C. Spending Consistency (Max 15 pts)
        // High scores for avoiding single massive impulse purchases (e.g. any purchase > 30% of total expenses)
        val consistencyScore: Int
        val consistencyExplanation: String
        if (totalExpenses > 0) {
            val maxExpense = expenses.maxOfOrNull { -it.amount } ?: 0.0
            val maxRatio = maxExpense / totalExpenses
            if (maxRatio < 0.25) {
                consistencyScore = 15
                consistencyExplanation = "⚖️ Consistent spending: No single expense dominates your monthly budget (+15 pts)"
            } else if (maxRatio < 0.5) {
                consistencyScore = 10
                consistencyExplanation = "⚖️ Moderate spending consistency. Largest purchase was ${(maxRatio * 100).toInt()}% of total spend."
            } else {
                consistencyScore = 5
                consistencyExplanation = "⚠️ Volatile spending: A single item accounted for ${(maxRatio * 100).toInt()}% of your total expenses."
            }
        } else {
            consistencyScore = 15
            consistencyExplanation = "⚖️ No spending recorded this month yet (+15 pts)"
        }

        // D. No-Spend Days Score (Max 20 pts)
        // Ratio of no-spend days in the current elapsed month
        val expenseDays = expenses.map {
            val cal = Calendar.getInstance().apply { timeInMillis = it.timestamp }
            cal.get(Calendar.DAY_OF_MONTH)
        }.toSet()
        val noSpendDaysCount = (1..dayOfMonth).count { !expenseDays.contains(it) }
        val noSpendRatio = noSpendDaysCount.toDouble() / dayOfMonth
        val noSpendScore = (noSpendRatio * 20).toInt().coerceIn(0, 20)
        val noSpendExplanation = "📅 No-Spend Days: You had $noSpendDaysCount out of $dayOfMonth days with zero expenses (+${noSpendScore} pts)"

        // E. Emergency Fund Score (Max 15 pts)
        val emergencyGoal = savingsGoals.firstOrNull { it.name.contains("emergency", ignoreCase = true) }
        val emergencyFundScore: Int
        val emergencyExplanation: String
        if (emergencyGoal != null) {
            val progress = (emergencyGoal.currentSavedAmount / emergencyGoal.targetAmount).coerceIn(0.0, 1.0)
            val points = (progress * 15).toInt()
            emergencyFundScore = points
            emergencyExplanation = "🛡️ Emergency Fund: Your fund is ${(progress * 100).toInt()}% completed (+${points} pts)"
        } else {
            emergencyFundScore = 0
            emergencyExplanation = "🛡️ Setup an 'Emergency Fund' savings goal to protect your finances."
        }

        val totalScore = budgetAdherenceScore + savingsRateScore + consistencyScore + noSpendScore + emergencyFundScore

        return FinancialHealthScore(
            score = totalScore.coerceIn(0, 100),
            budgetAdherenceScore = budgetAdherenceScore,
            savingsRateScore = savingsRateScore,
            consistencyScore = consistencyScore,
            noSpendScore = noSpendScore,
            emergencyFundScore = emergencyFundScore,
            explanations = listOf(budgetExplanation, savingsExplanation, consistencyExplanation, noSpendExplanation, emergencyExplanation)
        )
    }

    // 2. MONTHLY REVIEW GENERATOR
    fun getMonthlyReview(
        transactions: List<Transaction>,
        monthOffset: Int // 0 for current, 1 for last month, etc.
    ): MonthlyReviewDetails {
        val cal = Calendar.getInstance()
        cal.add(Calendar.MONTH, -monthOffset)
        val targetMonth = cal.get(Calendar.MONTH)
        val targetYear = cal.get(Calendar.YEAR)

        val sFormat = SimpleDateFormat("MMMM yyyy", Locale.ENGLISH)
        val monthName = sFormat.format(cal.time)

        // Filter transactions for this month
        val monthTxs = transactions.filter { tx ->
            val tCal = Calendar.getInstance().apply { timeInMillis = tx.timestamp }
            tCal.get(Calendar.MONTH) == targetMonth && tCal.get(Calendar.YEAR) == targetYear
        }

        val expenses = monthTxs.filter { it.amount < 0 }
        val incomes = monthTxs.filter { it.amount > 0 }

        val totalIncome = incomes.sumOf { it.amount }
        val totalExpenses = expenses.sumOf { -it.amount }
        val totalSavings = totalIncome - totalExpenses

        val biggestPurchase = expenses.minByOrNull { it.amount } // most negative amount

        val categorySpending = expenses.groupBy { it.category }
            .mapValues { entry -> entry.value.sumOf { -it.amount } }
        val mostExpensiveCategory = categorySpending.maxByOrNull { it.value }?.key ?: "None"

        // Calculate best no-spend streak
        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val expenseDays = expenses.map {
            val dCal = Calendar.getInstance().apply { timeInMillis = it.timestamp }
            dCal.get(Calendar.DAY_OF_MONTH)
        }.toSet()

        var currentStreak = 0
        var bestStreak = 0
        for (day in 1..daysInMonth) {
            if (!expenseDays.contains(day)) {
                currentStreak++
                if (currentStreak > bestStreak) {
                    bestStreak = currentStreak
                }
            } else {
                currentStreak = 0
            }
        }

        // Compare with previous month spending
        val prevCal = Calendar.getInstance().apply {
            timeInMillis = cal.timeInMillis
            add(Calendar.MONTH, -1)
        }
        val prevMonth = prevCal.get(Calendar.MONTH)
        val prevYear = prevCal.get(Calendar.YEAR)
        val prevMonthExpenses = transactions.filter { tx ->
            val tCal = Calendar.getInstance().apply { timeInMillis = tx.timestamp }
            tCal.get(Calendar.MONTH) == prevMonth && tCal.get(Calendar.YEAR) == prevYear && tx.amount < 0
        }.sumOf { -it.amount }

        val percentChange = if (prevMonthExpenses > 0) {
            ((totalExpenses - prevMonthExpenses) / prevMonthExpenses) * 100.0
        } else {
            null
        }

        // Top Merchants (group by notes)
        val topMerchants = expenses.groupBy { it.note.ifEmpty { it.category } }
            .mapValues { entry -> entry.value.sumOf { -it.amount } }
            .toList()
            .sortedByDescending { it.second }
            .take(5)

        return MonthlyReviewDetails(
            monthName = monthName,
            totalIncome = totalIncome,
            totalExpenses = totalExpenses,
            totalSavings = totalSavings,
            biggestPurchase = biggestPurchase,
            mostExpensiveCategory = mostExpensiveCategory,
            bestNoSpendStreak = bestStreak,
            percentChangeFromPrevMonth = percentChange,
            topMerchants = topMerchants
        )
    }

    // 3. MERCHANT INTELLIGENCE GENERATOR
    fun getMerchantIntelligence(transactions: List<Transaction>): List<MerchantIntel> {
        val expenses = transactions.filter { it.amount < 0 }
        val grouped = expenses.groupBy { it.note.ifEmpty { it.category }.trim() }

        return grouped.map { (merchantName, txs) ->
            val sortedTxs = txs.sortedBy { it.timestamp }
            val lifetimeSpending = sortedTxs.sumOf { -it.amount }
            val transactionCount = sortedTxs.size
            val averageAmount = lifetimeSpending / transactionCount
            val firstVisit = sortedTxs.first().timestamp
            val lastVisit = sortedTxs.last().timestamp

            // Spending trend (Comparing first half vs last half)
            val spendingTrend = if (transactionCount >= 2) {
                val midPoint = transactionCount / 2
                val firstHalfAvg = sortedTxs.take(midPoint).sumOf { -it.amount } / midPoint
                val secondHalfAvg = sortedTxs.drop(midPoint).sumOf { -it.amount } / (transactionCount - midPoint)
                if (secondHalfAvg > firstHalfAvg * 1.1) {
                    "Increasing"
                } else if (secondHalfAvg < firstHalfAvg * 0.9) {
                    "Decreasing"
                } else {
                    "Stable"
                }
            } else {
                "Stable"
            }

            // Favorite payment method
            val favMethod = sortedTxs.groupBy { it.paymentMode }
                .maxByOrNull { it.value.size }?.key ?: "Cash"

            MerchantIntel(
                merchantName = merchantName,
                lifetimeSpending = lifetimeSpending,
                transactionCount = transactionCount,
                averageAmount = averageAmount,
                firstVisit = firstVisit,
                lastVisit = lastVisit,
                spendingTrend = spendingTrend,
                favoritePaymentMethod = favMethod
            )
        }.sortedByDescending { it.lifetimeSpending }
    }

    // 4. SPENDING FORECAST CALCULATOR
    fun getSpendingForecast(
        transactions: List<Transaction>,
        budgetLimit: Double
    ): Pair<Double, String> {
        val now = Calendar.getInstance()
        val currentDay = now.get(Calendar.DAY_OF_MONTH)
        val maxDays = now.getActualMaximum(Calendar.DAY_OF_MONTH)
        val currentMonth = now.get(Calendar.MONTH)
        val currentYear = now.get(Calendar.YEAR)

        val thisMonthExpenses = transactions.filter { tx ->
            val cal = Calendar.getInstance().apply { timeInMillis = tx.timestamp }
            cal.get(Calendar.MONTH) == currentMonth && cal.get(Calendar.YEAR) == currentYear && tx.amount < 0
        }.sumOf { -it.amount }

        if (thisMonthExpenses <= 0) {
            return Pair(0.0, "No transactions recorded yet this month.")
        }

        val dailyRunRate = thisMonthExpenses / currentDay
        val predictedSpending = dailyRunRate * maxDays

        val message = if (budgetLimit > 0) {
            if (predictedSpending > budgetLimit) {
                "⚠️ Warning: At your current rate, you will exceed your monthly budget by ₹${(predictedSpending - budgetLimit).toInt()}."
            } else {
                "✅ Great: You are projected to finish the month ₹${(budgetLimit - predictedSpending).toInt()} under budget."
            }
        } else {
            "Forecasted month-end spending: ₹${predictedSpending.toInt()}."
        }

        return Pair(predictedSpending, message)
    }

    // 5. NO-SPEND CHALLENGE STATE
    fun getNoSpendChallengeState(
        transactions: List<Transaction>,
        challengeGoalDays: Int = 15
    ): NoSpendChallengeState {
        val now = Calendar.getInstance()
        val currentMonth = now.get(Calendar.MONTH)
        val currentYear = now.get(Calendar.YEAR)
        val daysInMonth = now.getActualMaximum(Calendar.DAY_OF_MONTH)
        val today = now.get(Calendar.DAY_OF_MONTH)

        // Find expenses in current month
        val monthlyExpenses = transactions.filter { tx ->
            val cal = Calendar.getInstance().apply { timeInMillis = tx.timestamp }
            cal.get(Calendar.MONTH) == currentMonth && cal.get(Calendar.YEAR) == currentYear && tx.amount < 0
        }

        val expenseDays = monthlyExpenses.map {
            val cal = Calendar.getInstance().apply { timeInMillis = it.timestamp }
            cal.get(Calendar.DAY_OF_MONTH)
        }.toSet()

        val calendarDays = (1..daysInMonth).associateWith { day ->
            expenseDays.contains(day)
        }

        // Calculate streaks
        var currentStreak = 0
        var bestStreak = 0
        var tempStreak = 0

        // Calculate best streak across the entire month
        for (day in 1..daysInMonth) {
            if (!expenseDays.contains(day)) {
                tempStreak++
                if (tempStreak > bestStreak) {
                    bestStreak = tempStreak
                }
            } else {
                tempStreak = 0
            }
        }

        // Calculate current streak backwards from today
        for (day in today downTo 1) {
            if (!expenseDays.contains(day)) {
                currentStreak++
            } else {
                break
            }
        }

        val achievedDays = (1..today).count { !expenseDays.contains(it) }
        val isGoalAchieved = achievedDays >= challengeGoalDays

        return NoSpendChallengeState(
            currentStreak = currentStreak,
            bestStreak = bestStreak,
            calendarDays = calendarDays,
            challengeDaysGoal = challengeGoalDays,
            isGoalAchieved = isGoalAchieved
        )
    }

    // 6. EMERGENCY FUND TRACKER
    fun getEmergencyFundDetails(savingsGoals: List<SavingsGoal>, transactions: List<Transaction>): EmergencyFundDetails {
        val goal = savingsGoals.firstOrNull { it.name.contains("emergency", ignoreCase = true) }
            ?: return EmergencyFundDetails(false, 0.0, 0.0, 0.0, 0.0, "Create goal")

        val remaining = (goal.targetAmount - goal.currentSavedAmount).coerceAtLeast(0.0)
        val progress = (goal.currentSavedAmount / goal.targetAmount * 100.0).coerceIn(0.0, 100.0)

        // Estimated completion based on user's income/savings rate
        // Look at average savings added to this goal (assuming savings goals are funded)
        // Let's compute average savings rate from recent transactions
        val monthlySavingsRate = transactions.filter { it.amount > 0 }.sumOf { it.amount } - 
                                  transactions.filter { it.amount < 0 }.sumOf { -it.amount }
        
        val estCompletion = if (remaining <= 0) {
            "Goal achieved! 🎉"
        } else if (monthlySavingsRate > 0) {
            val months = remaining / monthlySavingsRate
            if (months < 1.0) {
                "This month"
            } else {
                "${months.toInt()} months"
            }
        } else {
            "Add monthly savings contributions to estimate completion"
        }

        return EmergencyFundDetails(
            hasGoal = true,
            targetAmount = goal.targetAmount,
            savedAmount = goal.currentSavedAmount,
            remainingAmount = remaining,
            progressPercentage = progress,
            estimatedCompletionDate = estCompletion
        )
    }

    // 13. YEAR IN REVIEW
    fun getYearInReview(transactions: List<Transaction>, year: Int = Calendar.getInstance().get(Calendar.YEAR)): MonthlyReviewDetails {
        val yearTxs = transactions.filter { tx ->
            val cal = Calendar.getInstance().apply { timeInMillis = tx.timestamp }
            cal.get(Calendar.YEAR) == year
        }

        val expenses = yearTxs.filter { it.amount < 0 }
        val incomes = yearTxs.filter { it.amount > 0 }

        val totalIncome = incomes.sumOf { it.amount }
        val totalExpenses = expenses.sumOf { -it.amount }
        val totalSavings = totalIncome - totalExpenses

        val biggestPurchase = expenses.minByOrNull { it.amount }

        val categorySpending = expenses.groupBy { it.category }
            .mapValues { entry -> entry.value.sumOf { -it.amount } }
        val mostExpensiveCategory = categorySpending.maxByOrNull { it.value }?.key ?: "None"

        // Top merchants for the year
        val topMerchants = expenses.groupBy { it.note.ifEmpty { it.category } }
            .mapValues { entry -> entry.value.sumOf { -it.amount } }
            .toList()
            .sortedByDescending { it.second }
            .take(5)

        return MonthlyReviewDetails(
            monthName = "Year $year",
            totalIncome = totalIncome,
            totalExpenses = totalExpenses,
            totalSavings = totalSavings,
            biggestPurchase = biggestPurchase,
            mostExpensiveCategory = mostExpensiveCategory,
            bestNoSpendStreak = 0,
            percentChangeFromPrevMonth = null,
            topMerchants = topMerchants
        )
    }

    // 14. DATA INTEGRITY CHECKER
    fun checkDataIntegrity(transactions: List<Transaction>): List<DataIntegrityIssue> {
        val issues = mutableListOf<DataIntegrityIssue>()
        val duplicates = mutableListOf<Transaction>()

        // 1. Detect duplicates: same amount, category, note, timestamp within 1 minute
        for (i in transactions.indices) {
            for (j in i + 1 until transactions.size) {
                val t1 = transactions[i]
                val t2 = transactions[j]
                if (t1.amount == t2.amount && t1.category == t2.category && t1.note == t2.note &&
                    Math.abs(t1.timestamp - t2.timestamp) < 60 * 1000L
                ) {
                    duplicates.add(t2)
                }
            }
        }

        duplicates.distinctBy { it.id }.forEach { tx ->
            issues.add(
                DataIntegrityIssue(
                    id = "dup_${tx.id}",
                    type = "DUPLICATE",
                    description = "Potential duplicate transaction found: ₹${Math.abs(tx.amount)} for ${tx.note} on Category '${tx.category}'.",
                    transactionId = tx.id,
                    suggestedFix = "Delete duplicate entry"
                )
            )
        }

        // 2. Invalid Values: Amount is exactly 0
        transactions.filter { it.amount == 0.0 }.forEach { tx ->
            issues.add(
                DataIntegrityIssue(
                    id = "val_${tx.id}",
                    type = "INVALID_VALUE",
                    description = "Transaction has zero amount value.",
                    transactionId = tx.id,
                    suggestedFix = "Update amount value"
                )
            )
        }

        // 3. Missing Categories
        transactions.filter { it.category.isBlank() }.forEach { tx ->
            issues.add(
                DataIntegrityIssue(
                    id = "cat_${tx.id}",
                    type = "MISSING_CATEGORY",
                    description = "Transaction is missing a category classification.",
                    transactionId = tx.id,
                    suggestedFix = "Assign to 'Food' / default category"
                )
            )
        }

        // 4. Broken split reference (split status pending but no split person)
        transactions.filter { it.isSplit && it.splitWith.isBlank() }.forEach { tx ->
            issues.add(
                DataIntegrityIssue(
                    id = "split_${tx.id}",
                    type = "BROKEN_REFERENCE",
                    description = "Split transaction labeled but no participants specified.",
                    transactionId = tx.id,
                    suggestedFix = "Add participant details"
                )
            )
        }

        return issues
    }
}
