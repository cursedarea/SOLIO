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

class SolioMediumWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        updateMediumWidget(context, appWidgetManager, appWidgetIds)
    }

    companion object {
        fun updateMediumWidget(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
            val db = SolioDatabase.getDatabase(context)
            val dao = db.transactionDao()

            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val transactions = dao.getAllTransactions().first()

                    // Today's Spending
                    val cal = Calendar.getInstance()
                    cal.set(Calendar.HOUR_OF_DAY, 0)
                    cal.set(Calendar.MINUTE, 0)
                    cal.set(Calendar.SECOND, 0)
                    cal.set(Calendar.MILLISECOND, 0)
                    val startOfToday = cal.timeInMillis

                    val todaySpending = transactions
                        .filter { it.timestamp >= startOfToday && it.amount < 0 }
                        .sumOf { -it.amount }

                    // Monthly Spending
                    cal.set(Calendar.DAY_OF_MONTH, 1)
                    val startOfMonth = cal.timeInMillis
                    val monthlySpending = transactions
                        .filter { it.timestamp >= startOfMonth && it.amount < 0 }
                        .sumOf { -it.amount }

                    val formatter = NumberFormat.getCurrencyInstance(Locale("en", "IN")).apply {
                        maximumFractionDigits = 0
                    }
                    val todaySpendingStr = formatter.format(todaySpending).replace("INR", "₹").replace("Rs.", "₹")
                    val monthlySpendingStr = formatter.format(monthlySpending).replace("INR", "₹").replace("Rs.", "₹")

                    val pendingIntent = PendingIntent.getActivity(
                        context,
                        2,
                        Intent(context, MainActivity::class.java),
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )

                    // Quick Add Expense PendingIntent
                    val quickAddIntent = Intent(context, MainActivity::class.java).apply {
                        putExtra("open_add_expense", true)
                    }
                    val quickAddPendingIntent = PendingIntent.getActivity(
                        context,
                        201,
                        quickAddIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )

                    for (widgetId in appWidgetIds) {
                        val views = RemoteViews(context.packageName, R.layout.widget_medium)
                        views.setTextViewText(R.id.widget_today_spending, todaySpendingStr)
                        views.setTextViewText(R.id.widget_monthly_spending, monthlySpendingStr)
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
