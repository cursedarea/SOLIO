package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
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
import java.util.Locale

class SolioWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        updateWidgetData(context, appWidgetManager, appWidgetIds)
    }

    companion object {
        fun triggerUpdate(context: Context) {
            val appWidgetManager = AppWidgetManager.getInstance(context)
            
            // Standard Widget
            val thisWidget = ComponentName(context, SolioWidgetProvider::class.java)
            val appWidgetIds = appWidgetManager.getAppWidgetIds(thisWidget)
            val intent = Intent(context, SolioWidgetProvider::class.java).apply {
                action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, appWidgetIds)
            }
            context.sendBroadcast(intent)

            // Small Widget
            val smallWidget = ComponentName(context, SolioSmallWidgetProvider::class.java)
            val smallWidgetIds = appWidgetManager.getAppWidgetIds(smallWidget)
            val smallIntent = Intent(context, SolioSmallWidgetProvider::class.java).apply {
                action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, smallWidgetIds)
            }
            context.sendBroadcast(smallIntent)

            // Medium Widget
            val mediumWidget = ComponentName(context, SolioMediumWidgetProvider::class.java)
            val mediumWidgetIds = appWidgetManager.getAppWidgetIds(mediumWidget)
            val mediumIntent = Intent(context, SolioMediumWidgetProvider::class.java).apply {
                action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, mediumWidgetIds)
            }
            context.sendBroadcast(mediumIntent)

            // Large Widget
            val largeWidget = ComponentName(context, SolioLargeWidgetProvider::class.java)
            val largeWidgetIds = appWidgetManager.getAppWidgetIds(largeWidget)
            val largeIntent = Intent(context, SolioLargeWidgetProvider::class.java).apply {
                action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, largeWidgetIds)
            }
            context.sendBroadcast(largeIntent)
        }

        fun updateWidgetData(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
            val db = SolioDatabase.getDatabase(context)
            val dao = db.transactionDao()

            CoroutineScope(Dispatchers.IO).launch {
                try {
                    // Fetch budget
                    val budget = dao.getBudgetSetting().first()?.monthlyLimit ?: 50000.0
                    // Fetch transactions
                    val transactions = dao.getAllTransactions().first()
                    val totalExpense = transactions.filter { it.amount < 0 }.sumOf { -it.amount }

                    val formatter = NumberFormat.getCurrencyInstance(Locale("en", "IN")).apply {
                        maximumFractionDigits = 0
                    }
                    val expenseStr = formatter.format(totalExpense).replace("INR", "₹").replace("Rs.", "₹")
                    val budgetStr = "Budget: " + formatter.format(budget).replace("INR", "₹").replace("Rs.", "₹")

                    val pendingIntent = PendingIntent.getActivity(
                        context,
                        0,
                        Intent(context, MainActivity::class.java),
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )

                    for (widgetId in appWidgetIds) {
                        val views = RemoteViews(context.packageName, R.layout.solio_widget)
                        views.setTextViewText(R.id.widget_expense, expenseStr)
                        views.setTextViewText(R.id.widget_budget, budgetStr)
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
