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

class SolioSmallWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        updateSmallWidget(context, appWidgetManager, appWidgetIds)
    }

    companion object {
        fun updateSmallWidget(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
            val db = SolioDatabase.getDatabase(context)
            val dao = db.transactionDao()

            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val transactions = dao.getAllTransactions().first()
                    val budget = dao.getBudgetSetting().first()?.monthlyLimit ?: 50000.0

                    // Calculate Today's Spending
                    val cal = Calendar.getInstance()
                    cal.set(Calendar.HOUR_OF_DAY, 0)
                    cal.set(Calendar.MINUTE, 0)
                    cal.set(Calendar.SECOND, 0)
                    cal.set(Calendar.MILLISECOND, 0)
                    val startOfToday = cal.timeInMillis

                    val todaySpending = transactions
                        .filter { it.timestamp >= startOfToday && it.amount < 0 }
                        .sumOf { -it.amount }

                    val dailyBudget = budget / 30.0
                    val remainingDailyBudget = dailyBudget - todaySpending

                    val formatter = NumberFormat.getCurrencyInstance(Locale("en", "IN")).apply {
                        maximumFractionDigits = 0
                    }
                    val todaySpendingStr = formatter.format(todaySpending).replace("INR", "₹").replace("Rs.", "₹")
                    val remBudgetStr = "Rem. Budget: " + formatter.format(remainingDailyBudget).replace("INR", "₹").replace("Rs.", "₹")

                    val pendingIntent = PendingIntent.getActivity(
                        context,
                        1,
                        Intent(context, MainActivity::class.java),
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )

                    for (widgetId in appWidgetIds) {
                        val views = RemoteViews(context.packageName, R.layout.widget_small)
                        views.setTextViewText(R.id.widget_today_spending, todaySpendingStr)
                        views.setTextViewText(R.id.widget_remaining_budget, remBudgetStr)
                        views.setOnClickPendingIntent(R.id.widget_background, pendingIntent)

                        appWidgetManager.updateAppWidget(widgetId, views)
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }
    }
}
