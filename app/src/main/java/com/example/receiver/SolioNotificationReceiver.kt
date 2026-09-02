package com.example.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.data.SolioDatabase
import com.google.android.gms.tasks.Tasks
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class SolioNotificationReceiver : BroadcastReceiver() {
    private val TAG = "SolioNotificationReceiver"

    override fun onReceive(context: Context, intent: Intent) {
        Log.d(TAG, "Alarm triggered. Action: ${intent.action}")

        if (intent.action == "com.example.solio.ACTION_TRIGGER_REMINDER") {
            // First, reschedule the next run to keep the chain active
            NotificationScheduler.scheduleReminder(context)

            // Perform async DB querying for smart notifications
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    // Query Firestore notification preferences if user is logged in
                    var remindersEnabled = true
                    try {
                        val auth = FirebaseAuth.getInstance()
                        val currentUser = auth.currentUser
                        if (currentUser != null) {
                            val db = FirebaseFirestore.getInstance()
                            val docRef = db.collection("users").document(currentUser.uid)
                                .collection("notification_preferences").document("preferences")
                            val snapshot = Tasks.await(docRef.get())
                            if (snapshot.exists()) {
                                remindersEnabled = snapshot.getBoolean("enabled") ?: true
                                Log.d(TAG, "Successfully fetched preferences from Firestore. Enabled: $remindersEnabled")
                            }
                        } else {
                            val prefs = context.getSharedPreferences("solio_settings", Context.MODE_PRIVATE)
                            remindersEnabled = prefs.getBoolean("goal_reminders_enabled", true)
                        }
                    } catch (e: Exception) {
                        Log.e(TAG, "Could not fetch preferences from Firestore, falling back to local SharedPreferences.", e)
                        val prefs = context.getSharedPreferences("solio_settings", Context.MODE_PRIVATE)
                        remindersEnabled = prefs.getBoolean("goal_reminders_enabled", true)
                    }

                    if (!remindersEnabled) {
                        Log.d(TAG, "Reminders are disabled. Skipping notification alert.")
                        return@launch
                    }

                    val db = SolioDatabase.getDatabase(context)
                    val dao = db.transactionDao()
                    val goals = dao.getAllSavingsGoals().first()
                    val activeGoals = goals.filter { it.currentSavedAmount < it.targetAmount }

                    val title: String
                    val message: String

                    if (activeGoals.isNotEmpty()) {
                        // Select one goal to focus on
                        val goal = activeGoals.random()
                        val pct = if (goal.targetAmount > 0) ((goal.currentSavedAmount / goal.targetAmount) * 100).toInt() else 0
                        val left = (goal.targetAmount - goal.currentSavedAmount).toInt()

                        title = "🎯 Stay on track with '${goal.name}'!"
                        message = if (pct >= 80) {
                            "You are so close! You have saved $pct% (₹${goal.currentSavedAmount.toInt()}) of your target. Only ₹$left left to achieve it! 🎉"
                        } else {
                            "You've completed $pct% of your goal. Saving just a little today will bring you closer to your ₹${goal.targetAmount.toInt()} milestone! 💪"
                        }
                    } else {
                        title = "📈 Build a healthier money habit!"
                        message = "You don't have any active savings goals. Create a new savings target today and start securing your future! 🚀"
                    }

                    NotificationScheduler.triggerImmediateNotification(context, title, message)
                } catch (e: Exception) {
                    Log.e(TAG, "Error compiling notification message", e)
                    // Fallback generic notification
                    NotificationScheduler.triggerImmediateNotification(
                        context,
                        "🎯 Keep up your Solio savings habit!",
                        "Review your budgets and goals today to stay on track with your financial freedom journey!"
                    )
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }
}
