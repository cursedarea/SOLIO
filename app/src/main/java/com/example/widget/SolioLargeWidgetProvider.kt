package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.SolioDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Calendar
import java.util.Locale

class SolioLargeWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        updateLargeWidget(context, appWidgetManager, appWidgetIds)
    }

    companion object {
        fun updateLargeWidget(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
            val db = SolioDatabase.getDatabase(context)
            val dao = db.transactionDao()

            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val transactions = dao.getAllTransactions().first()
                    val budget = dao.getBudgetSetting().first()?.monthlyLimit ?: 50000.0
                    val goals = dao.getAllSavingsGoals().first()

                    // Monthly Spending
                    val cal = Calendar.getInstance()
                    cal.set(Calendar.HOUR_OF_DAY, 0)
                    cal.set(Calendar.MINUTE, 0)
                    cal.set(Calendar.SECOND, 0)
                    cal.set(Calendar.MILLISECOND, 0)
                    cal.set(Calendar.DAY_OF_MONTH, 1)
                    val startOfMonth = cal.timeInMillis

                    val monthlySpending = transactions
                        .filter { it.timestamp >= startOfMonth && it.amount < 0 }
                        .sumOf { -it.amount }

                    val remainingBudget = budget - monthlySpending

                    val formatter = NumberFormat.getCurrencyInstance(Locale("en", "IN")).apply {
                        maximumFractionDigits = 0
                    }
                    val monthlySpendingStr = formatter.format(monthlySpending).replace("INR", "₹").replace("Rs.", "₹")
                    val remainingBudgetStr = formatter.format(remainingBudget).replace("INR", "₹").replace("Rs.", "₹")

                    // Primary goal progress
                    val primaryGoal = goals.firstOrNull()
                    val goalName = primaryGoal?.name ?: "No Goals Created"
                    val goalProgressStr = if (primaryGoal != null) {
                        val progressPct = if (primaryGoal.targetAmount > 0) {
                            (primaryGoal.currentSavedAmount / primaryGoal.targetAmount * 100).toInt()
                        } else 0
                        val savedStr = formatter.format(primaryGoal.currentSavedAmount).replace("INR", "₹").replace("Rs.", "₹")
                        val targetStr = formatter.format(primaryGoal.targetAmount).replace("INR", "₹").replace("Rs.", "₹")
                        "Saved $savedStr / $targetStr ($progressPct%)"
                    } else {
                        "Create a savings goal to track progress here"
                    }

                    val pendingIntent = PendingIntent.getActivity(
                        context,
                        3,
                        Intent(context, MainActivity::class.java),
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )

                    // Quick Add Expense PendingIntent
                    val quickAddIntent = Intent(context, MainActivity::class.java).apply {
                        putExtra("open_add_expense", true)
                    }
                    val quickAddPendingIntent = PendingIntent.getActivity(
                        context,
                        301,
                        quickAddIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )

                    for (widgetId in appWidgetIds) {
                        val views = RemoteViews(context.packageName, R.layout.widget_large)
                        views.setTextViewText(R.id.widget_monthly_spending, monthlySpendingStr)
                        views.setTextViewText(R.id.widget_remaining_budget, remainingBudgetStr)
                        views.setTextViewText(R.id.widget_savings_goal_name, goalName)
                        views.setTextViewText(R.id.widget_savings_goal_progress, goalProgressStr)
                        views.setOnClickPendingIntent(R.id.widget_background, pendingIntent)
                        views.setOnClickPendingIntent(R.id.widget_quick_add, quickAddPendingIntent)

                        appWidgetManager.updateAppWidget(widgetId, views)
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }
    }
}
