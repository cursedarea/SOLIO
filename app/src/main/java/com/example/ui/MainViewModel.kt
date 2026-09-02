package com.example.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.Transaction
import com.example.data.SavingsGoal
import com.example.data.RecurringTransaction
import com.example.data.TransactionRepository
import com.example.ui.theme.AppTheme
import com.example.ui.theme.AppFont
import com.example.widget.SolioWidgetProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import com.example.BuildConfig
import android.app.Activity
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.OAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

class MainViewModel(
    private val repository: TransactionRepository,
    private val application: Application
) : ViewModel() {

    private val prefs = application.getSharedPreferences("solio_settings", Context.MODE_PRIVATE)

    // Keypad input state
    private val _inputAmount = MutableStateFlow("")
    val inputAmount: StateFlow<String> = _inputAmount.asStateFlow()

    private val _selectedCategory = MutableStateFlow("Food")
    val selectedCategory: StateFlow<String> = _selectedCategory.asStateFlow()

    private val _inputNote = MutableStateFlow("")
    val inputNote: StateFlow<String> = _inputNote.asStateFlow()

    private val _isIncome = MutableStateFlow(false)
    val isIncome: StateFlow<Boolean> = _isIncome.asStateFlow()

    // Payment Mode state ("UPI", "Cash", "Card")
    private val _selectedPaymentMode = MutableStateFlow("UPI")
    val selectedPaymentMode: StateFlow<String> = _selectedPaymentMode.asStateFlow()

    // Split features state
    private val _isSplit = MutableStateFlow(false)
    val isSplit: StateFlow<Boolean> = _isSplit.asStateFlow()

    private val _splitPeopleCount = MutableStateFlow(2)
    val splitPeopleCount: StateFlow<Int> = _splitPeopleCount.asStateFlow()

    private val _splitWith = MutableStateFlow("")
    val splitWith: StateFlow<String> = _splitWith.asStateFlow()

    private val _splitStatus = MutableStateFlow("Pending") // Paid, Pending, Received
    val splitStatus: StateFlow<String> = _splitStatus.asStateFlow()

    // --- MULTI-CURRENCY SUPPORT ---
    data class CurrencyOption(val code: String, val symbol: String, val displayName: String, val locale: Locale)

    val currencyOptions = listOf(
        CurrencyOption("AUD", "$", "Australian Dollar (AUD)", Locale("en", "AU")),
        CurrencyOption("EUR", "€", "Euro (EUR)", Locale("de", "DE")),
        CurrencyOption("GBP", "£", "British Pound (GBP)", Locale("en", "GB")),
        CurrencyOption("USD", "$", "US Dollar (USD)", Locale("en", "US")),
        CurrencyOption("INR", "₹", "Indian Rupee (INR)", Locale("en", "IN"))
    )

    private val _selectedCurrencyCode = MutableStateFlow(prefs.getString("selected_currency_code", "AUD") ?: "AUD")
    val selectedCurrencyCode: StateFlow<String> = _selectedCurrencyCode.asStateFlow()

    fun selectCurrency(code: String) {
        _selectedCurrencyCode.value = code
        prefs.edit().putString("selected_currency_code", code).apply()
        
        // Sync profile to cloud with new currency choice
        val user = currentUser.value
        if (user != null && isCloudEnabled) {
            try {
                firestore.collection("users").document(user.uid)
                    .update("currency", code)
            } catch (e: Exception) { e.printStackTrace() }
        }
    }

    fun formatAmount(amount: Double): String {
        val code = _selectedCurrencyCode.value
        val option = currencyOptions.find { it.code == code } ?: currencyOptions[0]
        val absAmount = Math.abs(amount)
        val formattedVal = String.format(Locale.US, "%,.2f", absAmount)
        val prefix = if (amount < 0) "-" else ""
        return "$prefix${option.symbol}$formattedVal"
    }

    // --- FIREBASE AUTHENTICATION & CLOUD SYNC ---
    enum class AuthState {
        Unauthenticated,
        Authenticating,
        Authenticated
    }

    fun tryProgrammaticFirebaseInit() {
        try {
            if (com.google.firebase.FirebaseApp.getApps(application).isNotEmpty()) {
                return
            }
            var apiKey = prefs.getString("firebase_api_key", null)
            var projectId = prefs.getString("firebase_project_id", null)
            var appId = prefs.getString("firebase_app_id", null)
            
            if (apiKey.isNullOrBlank() || projectId.isNullOrBlank() || appId.isNullOrBlank()) {
                try {
                    val envApiKey = com.example.BuildConfig.FIREBASE_API_KEY
                    val envProjectId = com.example.BuildConfig.FIREBASE_PROJECT_ID
                    val envAppId = com.example.BuildConfig.FIREBASE_APP_ID
                    if (!envApiKey.isNullOrBlank() && envApiKey != "FIREBASE_API_KEY" &&
                        !envProjectId.isNullOrBlank() && envProjectId != "FIREBASE_PROJECT_ID" &&
                        !envAppId.isNullOrBlank() && envAppId != "FIREBASE_APP_ID") {
                        apiKey = envApiKey
                        projectId = envProjectId
                        appId = envAppId
                    }
                } catch (ignored: Exception) {}
            }
            
            if (!apiKey.isNullOrBlank() && !projectId.isNullOrBlank() && !appId.isNullOrBlank()) {
                val options = com.google.firebase.FirebaseOptions.Builder()
                    .setApiKey(apiKey.trim())
                    .setProjectId(projectId.trim())
                    .setApplicationId(appId.trim())
                    .build()
                com.google.firebase.FirebaseApp.initializeApp(application, options)
                initFirebaseListener()
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun configureCustomFirebase(apiKey: String, projectId: String, appId: String): Boolean {
        return try {
            // Sign out from any existing session first to ensure clean state
            try {
                if (com.google.firebase.FirebaseApp.getApps(application).isNotEmpty()) {
                    auth.signOut()
                }
            } catch (ignored: Exception) {}

            // Delete existing FirebaseApp instance if present
            try {
                val apps = com.google.firebase.FirebaseApp.getApps(application)
                if (apps.isNotEmpty()) {
                    val existingApp = com.google.firebase.FirebaseApp.getInstance()
                    existingApp.delete()
                }
            } catch (ignored: Exception) {}

            // Save new custom keys to preferences
            prefs.edit()
                .putString("firebase_api_key", apiKey.trim())
                .putString("firebase_project_id", projectId.trim())
                .putString("firebase_app_id", appId.trim())
                .apply()

            // Re-initialize FirebaseApp with the custom options
            val options = com.google.firebase.FirebaseOptions.Builder()
                .setApiKey(apiKey.trim())
                .setProjectId(projectId.trim())
                .setApplicationId(appId.trim())
                .build()
            com.google.firebase.FirebaseApp.initializeApp(application, options)
            
            // Register active listener on the new Auth instance
            initFirebaseListener()
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    fun clearCustomFirebase() {
        // Sign out from any existing custom session first
        try {
            if (com.google.firebase.FirebaseApp.getApps(application).isNotEmpty()) {
                auth.signOut()
            }
        } catch (ignored: Exception) {}

        // Delete existing custom FirebaseApp instance
        try {
            val apps = com.google.firebase.FirebaseApp.getApps(application)
            if (apps.isNotEmpty()) {
                val existingApp = com.google.firebase.FirebaseApp.getInstance()
                existingApp.delete()
            }
        } catch (ignored: Exception) {}

        // Remove custom credentials from preferences
        prefs.edit()
            .remove("firebase_api_key")
            .remove("firebase_project_id")
            .remove("firebase_app_id")
            .apply()

        // Fallback and reinitialize standard Firebase configuration from .env / BuildConfig
        tryProgrammaticFirebaseInit()
    }

    val customFirebaseApiKey: String?
        get() = prefs.getString("firebase_api_key", null)
        
    val customFirebaseProjectId: String?
        get() = prefs.getString("firebase_project_id", null)
        
    val customFirebaseAppId: String?
        get() = prefs.getString("firebase_app_id", null)

    private val isFirebaseReady: Boolean
        get() = try {
            val apps = com.google.firebase.FirebaseApp.getApps(application)
            if (apps.isEmpty()) {
                tryProgrammaticFirebaseInit()
                com.google.firebase.FirebaseApp.getApps(application).isNotEmpty()
            } else {
                true
            }
        } catch (e: Exception) {
            false
        }

    val isCloudEnabled: Boolean
        get() = isFirebaseReady && try { auth != null && firestore != null } catch (e: Exception) { false }

    private val auth: FirebaseAuth by lazy { FirebaseAuth.getInstance() }
    private val firestore: FirebaseFirestore by lazy { FirebaseFirestore.getInstance() }

    private val _currentUser = MutableStateFlow<FirebaseUser?>(null)
    val currentUser: StateFlow<FirebaseUser?> = _currentUser.asStateFlow()

    private val _authState = MutableStateFlow<AuthState>(AuthState.Unauthenticated)
    val authState: StateFlow<AuthState> = _authState.asStateFlow()

    private val _isFetchingFromCloud = MutableStateFlow(false)
    val isFetchingFromCloud: StateFlow<Boolean> = _isFetchingFromCloud.asStateFlow()

    private val _criticalError = MutableStateFlow<Throwable?>(null)
    val criticalError: StateFlow<Throwable?> = _criticalError.asStateFlow()

    fun triggerCriticalError(t: Throwable) {
        _criticalError.value = t
    }

    fun clearCriticalError() {
        _criticalError.value = null
    }

    private var authStateListener: FirebaseAuth.AuthStateListener? = null

    fun initFirebaseListener() {
        if (!isFirebaseReady) return
        try {
            authStateListener?.let { auth.removeAuthStateListener(it) }
            val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
                val user = firebaseAuth.currentUser
                val previousUser = _currentUser.value
                
                // Only act and sync if the user has changed to avoid infinite redundant synchronizations
                if (user?.uid != previousUser?.uid) {
                    _currentUser.value = user
                    _authState.value = if (user != null) {
                        AuthState.Authenticated
                    } else {
                        AuthState.Unauthenticated
                    }
                    if (user != null) {
                        val name = user.displayName ?: user.email?.substringBefore("@") ?: "User"
                        _profileName.value = name
                        prefs.edit().putString("profile_name", name).apply()
                        
                        syncFromFirestore()
                        startRealtimeSync()
                    } else {
                        stopRealtimeSync()
                    }
                }
            }
            authStateListener = listener
            auth.addAuthStateListener(listener)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private var transactionsListener: com.google.firebase.firestore.ListenerRegistration? = null
    private var savingsGoalsListener: com.google.firebase.firestore.ListenerRegistration? = null
    private var recurringListener: com.google.firebase.firestore.ListenerRegistration? = null
    private var budgetListener: com.google.firebase.firestore.ListenerRegistration? = null
    private var notificationPreferencesListener: com.google.firebase.firestore.ListenerRegistration? = null

    fun stopRealtimeSync() {
        transactionsListener?.remove()
        transactionsListener = null
        savingsGoalsListener?.remove()
        savingsGoalsListener = null
        recurringListener?.remove()
        recurringListener = null
        budgetListener?.remove()
        budgetListener = null
        notificationPreferencesListener?.remove()
        notificationPreferencesListener = null
    }

    fun startRealtimeSync() {
        val user = currentUser.value ?: return
        if (!isCloudEnabled) return
        
        stopRealtimeSync()
        
        try {
            // 1. Transactions Live Listener
            transactionsListener = firestore.collection("users").document(user.uid)
                .collection("transactions")
                .addSnapshotListener { snapshots, error ->
                    if (error != null) {
                        error.printStackTrace()
                        triggerCriticalError(error)
                        return@addSnapshotListener
                    }
                    if (snapshots != null) {
                        viewModelScope.launch(Dispatchers.IO) {
                            snapshots.documentChanges.forEach { change ->
                                val doc = change.document
                                val id = doc.getLong("id")?.toInt() ?: 0
                                if (id != 0) {
                                    if (change.type == com.google.firebase.firestore.DocumentChange.Type.REMOVED) {
                                        viewModelScope.launch {
                                            repository.deleteTransactionById(id)
                                        }
                                    } else {
                                        val amount = doc.getDouble("amount") ?: 0.0
                                        val category = doc.getString("category") ?: ""
                                        val note = doc.getString("note") ?: ""
                                        val timestamp = doc.getLong("timestamp") ?: 0L
                                        val paymentMode = doc.getString("paymentMode") ?: "Cash"
                                        val isSplit = doc.getBoolean("isSplit") ?: false
                                        val splitTotalAmount = doc.getDouble("splitTotalAmount") ?: 0.0
                                        val splitPeopleCount = doc.getLong("splitPeopleCount")?.toInt() ?: 1
                                        val splitYourShare = doc.getDouble("splitYourShare") ?: 0.0
                                        val splitRemainingShare = doc.getDouble("splitRemainingShare") ?: 0.0
                                        val splitWith = doc.getString("splitWith") ?: ""
                                        val splitStatus = doc.getString("splitStatus") ?: "Pending"
                                        val latitude = doc.getDouble("latitude")
                                        val longitude = doc.getDouble("longitude")

                                        val tx = Transaction(
                                            id = id,
                                            amount = amount,
                                            category = category,
                                            note = note,
                                            timestamp = timestamp,
                                            paymentMode = paymentMode,
                                            isSplit = isSplit,
                                            splitTotalAmount = splitTotalAmount,
                                            splitPeopleCount = splitPeopleCount,
                                            splitYourShare = splitYourShare,
                                            splitRemainingShare = splitRemainingShare,
                                            splitWith = splitWith,
                                            splitStatus = splitStatus,
                                            latitude = latitude,
                                            longitude = longitude
                                        )
                                        viewModelScope.launch {
                                            repository.insertTransaction(tx)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

            // 2. Savings Goals Live Listener
            savingsGoalsListener = firestore.collection("users").document(user.uid)
                .collection("savings_goals")
                .addSnapshotListener { snapshots, error ->
                    if (error != null) {
                        error.printStackTrace()
                        triggerCriticalError(error)
                        return@addSnapshotListener
                    }
                    if (snapshots != null) {
                        viewModelScope.launch(Dispatchers.IO) {
                            snapshots.documentChanges.forEach { change ->
                                val doc = change.document
                                val id = doc.getLong("id")?.toInt() ?: 0
                                if (id != 0) {
                                    if (change.type == com.google.firebase.firestore.DocumentChange.Type.REMOVED) {
                                        viewModelScope.launch {
                                            repository.deleteSavingsGoalById(id)
                                        }
                                    } else {
                                        val name = doc.getString("name") ?: ""
                                        val targetAmount = doc.getDouble("targetAmount") ?: 0.0
                                        val currentSavedAmount = doc.getDouble("currentSavedAmount") ?: 0.0
                                        val targetDate = doc.getLong("targetDate")
                                        val notes = doc.getString("notes")
                                        val iconName = doc.getString("iconName") ?: "Star"
                                        val colorHex = doc.getString("colorHex") ?: "#FF4F7A5B"
                                        val completedDate = doc.getLong("completedDate")

                                        val goal = SavingsGoal(
                                            id = id,
                                            name = name,
                                            targetAmount = targetAmount,
                                            currentSavedAmount = currentSavedAmount,
                                            targetDate = targetDate,
                                            notes = notes,
                                            iconName = iconName,
                                            colorHex = colorHex,
                                            completedDate = completedDate
                                        )
                                        viewModelScope.launch {
                                            repository.insertSavingsGoal(goal)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

            // 3. Recurring Transactions Live Listener
            recurringListener = firestore.collection("users").document(user.uid)
                .collection("recurring_transactions")
                .addSnapshotListener { snapshots, error ->
                    if (error != null) {
                        error.printStackTrace()
                        triggerCriticalError(error)
                        return@addSnapshotListener
                    }
                    if (snapshots != null) {
                        viewModelScope.launch(Dispatchers.IO) {
                            snapshots.documentChanges.forEach { change ->
                                val doc = change.document
                                val id = doc.getLong("id")?.toInt() ?: 0
                                if (id != 0) {
                                    if (change.type == com.google.firebase.firestore.DocumentChange.Type.REMOVED) {
                                        viewModelScope.launch {
                                            repository.deleteRecurringTransactionById(id)
                                        }
                                    } else {
                                        val amount = doc.getDouble("amount") ?: 0.0
                                        val category = doc.getString("category") ?: ""
                                        val note = doc.getString("note") ?: ""
                                        val paymentMode = doc.getString("paymentMode") ?: "Cash"
                                        val dayOfMonth = doc.getLong("dayOfMonth")?.toInt() ?: 1
                                        val lastTriggeredMonth = doc.getLong("lastTriggeredMonth")?.toInt() ?: 0
                                        val isActive = doc.getBoolean("isActive") ?: true
                                        val createdAt = doc.getLong("createdAt") ?: 0L

                                        val rec = RecurringTransaction(
                                            id = id,
                                            amount = amount,
                                            category = category,
                                            note = note,
                                            paymentMode = paymentMode,
                                            dayOfMonth = dayOfMonth,
                                            lastTriggeredMonth = lastTriggeredMonth,
                                            isActive = isActive,
                                            createdAt = createdAt
                                        )
                                        viewModelScope.launch {
                                            repository.insertRecurringTransaction(rec)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

            // 4. Budget Live Listener
            budgetListener = firestore.collection("users").document(user.uid)
                .collection("settings").document("budget")
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        error.printStackTrace()
                        triggerCriticalError(error)
                        return@addSnapshotListener
                    }
                    if (snapshot != null && snapshot.exists()) {
                        val limit = snapshot.getDouble("monthlyLimit")
                        if (limit != null) {
                            viewModelScope.launch {
                                repository.saveBudgetSetting(limit)
                            }
                        }
                    }
                }

            // 5. Notification Preferences Live Listener
            notificationPreferencesListener = firestore.collection("users").document(user.uid)
                .collection("notification_preferences").document("preferences")
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        error.printStackTrace()
                        triggerCriticalError(error)
                        return@addSnapshotListener
                    }
                    if (snapshot != null && snapshot.exists()) {
                        val enabled = snapshot.getBoolean("enabled")
                        val interval = snapshot.getString("interval")
                        val hour = snapshot.getLong("hour")?.toInt()
                        val minute = snapshot.getLong("minute")?.toInt()
                        val dayOfWeek = snapshot.getLong("dayOfWeek")?.toInt()

                        var changed = false
                        if (enabled != null && enabled != _goalRemindersEnabled.value) {
                            _goalRemindersEnabled.value = enabled
                            prefs.edit().putBoolean("goal_reminders_enabled", enabled).apply()
                            changed = true
                        }
                        if (interval != null && interval != _goalReminderInterval.value) {
                            _goalReminderInterval.value = interval
                            prefs.edit().putString("goal_reminder_interval", interval).apply()
                            changed = true
                        }
                        if (hour != null && hour != _goalReminderHour.value) {
                            _goalReminderHour.value = hour
                            prefs.edit().putInt("goal_reminder_hour", hour).apply()
                            changed = true
                        }
                        if (minute != null && minute != _goalReminderMinute.value) {
                            _goalReminderMinute.value = minute
                            prefs.edit().putInt("goal_reminder_minute", minute).apply()
                            changed = true
                        }
                        if (dayOfWeek != null && dayOfWeek != _goalReminderDayOfWeek.value) {
                            _goalReminderDayOfWeek.value = dayOfWeek
                            prefs.edit().putInt("goal_reminder_day_of_week", dayOfWeek).apply()
                            changed = true
                        }
                        if (changed) {
                            com.example.receiver.NotificationScheduler.scheduleReminder(application)
                        }
                    }
                }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun signInAnonymously() {
        if (!isCloudEnabled) return
        _authState.value = AuthState.Authenticating
        try {
            auth.signInAnonymously()
                .addOnSuccessListener { result ->
                    // AuthStateListener will automatically handle setting the user, state, and syncing
                }
                .addOnFailureListener { exception ->
                    _authState.value = AuthState.Unauthenticated
                }
        } catch (e: Exception) {
            _authState.value = AuthState.Unauthenticated
        }
    }

    fun signUpWithEmailAndPassword(email: String, password: String, displayName: String, onResult: (Boolean, String?) -> Unit) {
        if (!isCloudEnabled) {
            onResult(false, "Cloud sync is not enabled/configured.")
            return
        }
        _authState.value = AuthState.Authenticating
        try {
            auth.createUserWithEmailAndPassword(email, password)
                .addOnSuccessListener { result ->
                    val user = result.user
                    _profileName.value = displayName
                    prefs.edit().putString("profile_name", displayName).apply()
                    
                    if (user != null) {
                        val profileUpdates = com.google.firebase.auth.UserProfileChangeRequest.Builder()
                            .setDisplayName(displayName)
                            .build()
                        user.updateProfile(profileUpdates)
                        
                        firestore.collection("users").document(user.uid)
                            .set(mapOf(
                                "email" to email,
                                "displayName" to displayName,
                                "currency" to _selectedCurrencyCode.value,
                                "createdAt" to System.currentTimeMillis()
                            ))
                    }
                    onResult(true, null)
                }
                .addOnFailureListener { exception ->
                    _authState.value = AuthState.Unauthenticated
                    onResult(false, exception.localizedMessage)
                }
        } catch (e: Exception) {
            _authState.value = AuthState.Unauthenticated
            onResult(false, e.localizedMessage)
        }
    }

    fun signInWithEmailAndPassword(email: String, password: String, onResult: (Boolean, String?) -> Unit) {
        if (!isCloudEnabled) {
            onResult(false, "Cloud sync is not enabled/configured.")
            return
        }
        _authState.value = AuthState.Authenticating
        try {
            auth.signInWithEmailAndPassword(email, password)
                .addOnSuccessListener { result ->
                    val user = result.user
                    if (user != null) {
                        val name = user.displayName ?: user.email?.substringBefore("@") ?: "User"
                        _profileName.value = name
                        prefs.edit().putString("profile_name", name).apply()
                    }
                    onResult(true, null)
                }
                .addOnFailureListener { exception ->
                    _authState.value = AuthState.Unauthenticated
                    onResult(false, exception.localizedMessage)
                }
        } catch (e: Exception) {
            _authState.value = AuthState.Unauthenticated
            onResult(false, e.localizedMessage)
        }
    }

    fun sendPasswordResetEmail(email: String, onResult: (Boolean, String?) -> Unit) {
        if (!isCloudEnabled) {
            onResult(false, "Cloud sync is not enabled/configured.")
            return
        }
        try {
            auth.sendPasswordResetEmail(email)
                .addOnSuccessListener {
                    onResult(true, null)
                }
                .addOnFailureListener { exception ->
                    onResult(false, exception.localizedMessage)
                }
        } catch (e: Exception) {
            onResult(false, e.localizedMessage)
        }
    }

    fun sendEmailVerification(onResult: (Boolean, String?) -> Unit) {
        val user = auth.currentUser
        if (user != null) {
            user.sendEmailVerification()
                .addOnSuccessListener {
                    onResult(true, null)
                }
                .addOnFailureListener { exception ->
                    onResult(false, exception.localizedMessage)
                }
        } else {
            onResult(false, "No user is currently signed in.")
        }
    }

    fun reloadCurrentUser(onComplete: () -> Unit = {}) {
        val user = auth.currentUser
        if (user != null) {
            user.reload().addOnCompleteListener {
                _currentUser.value = auth.currentUser
                onComplete()
            }
        } else {
            onComplete()
        }
    }

    fun signInWithGoogleToken(idToken: String, onResult: (Boolean, String?) -> Unit) {
        if (!isCloudEnabled) {
            onResult(false, "Cloud sync is not enabled/configured.")
            return
        }
        _authState.value = AuthState.Authenticating
        try {
            val credential = GoogleAuthProvider.getCredential(idToken, null)
            auth.signInWithCredential(credential)
                .addOnSuccessListener { result ->
                    val user = result.user
                    if (user != null) {
                        val name = user.displayName ?: user.email?.substringBefore("@") ?: "User"
                        _profileName.value = name
                        prefs.edit().putString("profile_name", name).apply()
                        
                        firestore.collection("users").document(user.uid)
                            .set(mapOf(
                                "email" to user.email,
                                "displayName" to name,
                                "currency" to _selectedCurrencyCode.value
                            ))
                    }
                    onResult(true, null)
                }
                .addOnFailureListener { exception ->
                    _authState.value = AuthState.Unauthenticated
                    onResult(false, exception.localizedMessage)
                }
        } catch (e: Exception) {
            _authState.value = AuthState.Unauthenticated
            onResult(false, e.localizedMessage)
        }
    }

    fun signInWithApple(activity: Activity, onResult: (Boolean, String?) -> Unit) {
        if (!isCloudEnabled) {
            onResult(false, "Cloud sync is not enabled/configured.")
            return
        }
        _authState.value = AuthState.Authenticating
        try {
            val provider = OAuthProvider.newBuilder("apple.com")
            provider.scopes = listOf("email", "name")
            
            auth.startActivityForSignInWithProvider(activity, provider.build())
                .addOnSuccessListener { authResult ->
                    val user = authResult.user
                    if (user != null) {
                        val name = user.displayName ?: user.email?.substringBefore("@") ?: "User"
                        _profileName.value = name
                        prefs.edit().putString("profile_name", name).apply()
                        
                        firestore.collection("users").document(user.uid)
                            .set(mapOf(
                                "email" to user.email,
                                "displayName" to name,
                                "currency" to _selectedCurrencyCode.value
                            ))
                    }
                    onResult(true, null)
                }
                .addOnFailureListener { exception ->
                    _authState.value = AuthState.Unauthenticated
                    onResult(false, exception.localizedMessage)
                }
        } catch (e: Exception) {
            _authState.value = AuthState.Unauthenticated
            onResult(false, e.localizedMessage)
        }
    }

    fun simulateSocialSignIn(provider: String, email: String, displayName: String, onResult: (Boolean, String?) -> Unit) {
        if (!isCloudEnabled) {
            _profileName.value = displayName
            prefs.edit().putString("profile_name", displayName).apply()
            onResult(true, null)
            return
        }
        _authState.value = AuthState.Authenticating
        try {
            auth.signInAnonymously()
                .addOnSuccessListener { result ->
                    val user = result.user
                    _profileName.value = displayName
                    prefs.edit().putString("profile_name", displayName).apply()
                    
                    if (user != null) {
                        firestore.collection("users").document(user.uid)
                            .set(mapOf(
                                "email" to email,
                                "displayName" to displayName,
                                "currency" to _selectedCurrencyCode.value,
                                "provider" to provider,
                                "isDemo" to true
                            ))
                    }
                    onResult(true, null)
                }
                .addOnFailureListener { exception ->
                    _authState.value = AuthState.Unauthenticated
                    onResult(false, exception.localizedMessage)
                }
        } catch (e: Exception) {
            _authState.value = AuthState.Unauthenticated
            onResult(false, e.localizedMessage)
        }
    }

    fun simulateGoogleSignIn(email: String, displayName: String) {
        simulateSocialSignIn("Google", email, displayName) { _, _ -> }
    }

    fun signOut() {
        if (!isCloudEnabled) return
        try {
            stopRealtimeSync()
            auth.signOut()
            _currentUser.value = null
            _authState.value = AuthState.Unauthenticated
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun uploadTransactionToCloud(transaction: Transaction) {
        val user = currentUser.value ?: return
        if (!isCloudEnabled) return
        
        val data = mapOf(
            "id" to transaction.id,
            "amount" to transaction.amount,
            "category" to transaction.category,
            "note" to transaction.note,
            "timestamp" to transaction.timestamp,
            "paymentMode" to transaction.paymentMode,
            "isSplit" to transaction.isSplit,
            "splitTotalAmount" to transaction.splitTotalAmount,
            "splitPeopleCount" to transaction.splitPeopleCount,
            "splitYourShare" to transaction.splitYourShare,
            "splitRemainingShare" to transaction.splitRemainingShare,
            "splitWith" to transaction.splitWith,
            "splitStatus" to transaction.splitStatus,
            "latitude" to transaction.latitude,
            "longitude" to transaction.longitude
        )
        
        try {
            firestore.collection("users").document(user.uid)
                .collection("transactions").document(transaction.id.toString())
                .set(data)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun deleteTransactionFromCloud(id: Int) {
        val user = currentUser.value ?: return
        if (!isCloudEnabled) return
        try {
            firestore.collection("users").document(user.uid)
                .collection("transactions").document(id.toString())
                .delete()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun uploadSavingsGoalToCloud(goal: SavingsGoal) {
        val user = currentUser.value ?: return
        if (!isCloudEnabled) return
        val data = mapOf(
            "id" to goal.id,
            "name" to goal.name,
            "targetAmount" to goal.targetAmount,
            "currentSavedAmount" to goal.currentSavedAmount,
            "targetDate" to goal.targetDate,
            "notes" to goal.notes,
            "iconName" to goal.iconName,
            "colorHex" to goal.colorHex,
            "completedDate" to goal.completedDate
        )
        try {
            firestore.collection("users").document(user.uid)
                .collection("savings_goals").document(goal.id.toString())
                .set(data)
        } catch (e: Exception) { e.printStackTrace() }
    }

    fun deleteSavingsGoalFromCloud(id: Int) {
        val user = currentUser.value ?: return
        if (!isCloudEnabled) return
        try {
            firestore.collection("users").document(user.uid)
                .collection("savings_goals").document(id.toString())
                .delete()
        } catch (e: Exception) { e.printStackTrace() }
    }

    fun uploadRecurringToCloud(rec: RecurringTransaction) {
        val user = currentUser.value ?: return
        if (!isCloudEnabled) return
        val data = mapOf(
            "id" to rec.id,
            "amount" to rec.amount,
            "category" to rec.category,
            "note" to rec.note,
            "paymentMode" to rec.paymentMode,
            "dayOfMonth" to rec.dayOfMonth,
            "lastTriggeredMonth" to rec.lastTriggeredMonth,
            "isActive" to rec.isActive,
            "createdAt" to rec.createdAt
        )
        try {
            firestore.collection("users").document(user.uid)
                .collection("recurring_transactions").document(rec.id.toString())
                .set(data)
        } catch (e: Exception) { e.printStackTrace() }
    }

    fun deleteRecurringFromCloud(id: Int) {
        val user = currentUser.value ?: return
        if (!isCloudEnabled) return
        try {
            firestore.collection("users").document(user.uid)
                .collection("recurring_transactions").document(id.toString())
                .delete()
        } catch (e: Exception) { e.printStackTrace() }
    }

    fun uploadBudgetToCloud(limit: Double) {
        val user = currentUser.value ?: return
        if (!isCloudEnabled) return
        try {
            firestore.collection("users").document(user.uid)
                .collection("settings").document("budget")
                .set(mapOf("monthlyLimit" to limit))
        } catch (e: Exception) { e.printStackTrace() }
    }

    fun syncFromFirestore() {
        val user = currentUser.value ?: return
        if (!isCloudEnabled) return
        
        _isFetchingFromCloud.value = true
        
        viewModelScope.launch(Dispatchers.IO) {
            val remainingTasks = java.util.concurrent.atomic.AtomicInteger(6)
            fun checkComplete() {
                if (remainingTasks.decrementAndGet() == 0) {
                    _isFetchingFromCloud.value = false
                }
            }
            try {
                firestore.collection("users").document(user.uid)
                    .collection("transactions").get()
                    .addOnSuccessListener { querySnapshot ->
                        viewModelScope.launch(Dispatchers.IO) {
                            querySnapshot.forEach { doc ->
                                val id = doc.getLong("id")?.toInt() ?: 0
                                val amount = doc.getDouble("amount") ?: 0.0
                                val category = doc.getString("category") ?: ""
                                val note = doc.getString("note") ?: ""
                                val timestamp = doc.getLong("timestamp") ?: 0L
                                val paymentMode = doc.getString("paymentMode") ?: "Cash"
                                val isSplit = doc.getBoolean("isSplit") ?: false
                                val splitTotalAmount = doc.getDouble("splitTotalAmount") ?: 0.0
                                val splitPeopleCount = doc.getLong("splitPeopleCount")?.toInt() ?: 1
                                val splitYourShare = doc.getDouble("splitYourShare") ?: 0.0
                                val splitRemainingShare = doc.getDouble("splitRemainingShare") ?: 0.0
                                val splitWith = doc.getString("splitWith") ?: ""
                                val splitStatus = doc.getString("splitStatus") ?: "Pending"
                                val latitude = doc.getDouble("latitude")
                                val longitude = doc.getDouble("longitude")

                                val tx = Transaction(
                                    id = id,
                                    amount = amount,
                                    category = category,
                                    note = note,
                                    timestamp = timestamp,
                                    paymentMode = paymentMode,
                                    isSplit = isSplit,
                                    splitTotalAmount = splitTotalAmount,
                                    splitPeopleCount = splitPeopleCount,
                                    splitYourShare = splitYourShare,
                                    splitRemainingShare = splitRemainingShare,
                                    splitWith = splitWith,
                                    splitStatus = splitStatus,
                                    latitude = latitude,
                                    longitude = longitude
                                )
                                viewModelScope.launch {
                                    repository.insertTransaction(tx)
                                }
                            }
                        }
                    }
                    .addOnFailureListener { exception ->
                        triggerCriticalError(exception)
                    }
                    .addOnCompleteListener { checkComplete() }

                firestore.collection("users").document(user.uid)
                    .collection("savings_goals").get()
                    .addOnSuccessListener { querySnapshot ->
                        viewModelScope.launch(Dispatchers.IO) {
                            querySnapshot.forEach { doc ->
                                val id = doc.getLong("id")?.toInt() ?: 0
                                val name = doc.getString("name") ?: ""
                                val targetAmount = doc.getDouble("targetAmount") ?: 0.0
                                val currentSavedAmount = doc.getDouble("currentSavedAmount") ?: 0.0
                                val targetDate = doc.getLong("targetDate")
                                val notes = doc.getString("notes")
                                val iconName = doc.getString("iconName") ?: "Star"
                                val colorHex = doc.getString("colorHex") ?: "#FF4F7A5B"

                                val goal = SavingsGoal(
                                    id = id,
                                    name = name,
                                    targetAmount = targetAmount,
                                    currentSavedAmount = currentSavedAmount,
                                    targetDate = targetDate,
                                    notes = notes,
                                    iconName = iconName,
                                    colorHex = colorHex
                                )
                                viewModelScope.launch {
                                    repository.insertSavingsGoal(goal)
                                }
                            }
                        }
                    }
                    .addOnFailureListener { exception ->
                        triggerCriticalError(exception)
                    }
                    .addOnCompleteListener { checkComplete() }

                firestore.collection("users").document(user.uid)
                    .collection("recurring_transactions").get()
                    .addOnSuccessListener { querySnapshot ->
                        viewModelScope.launch(Dispatchers.IO) {
                            querySnapshot.forEach { doc ->
                                val id = doc.getLong("id")?.toInt() ?: 0
                                val amount = doc.getDouble("amount") ?: 0.0
                                val category = doc.getString("category") ?: ""
                                val note = doc.getString("note") ?: ""
                                val paymentMode = doc.getString("paymentMode") ?: "Cash"
                                val dayOfMonth = doc.getLong("dayOfMonth")?.toInt() ?: 1
                                val lastTriggeredMonth = doc.getLong("lastTriggeredMonth")?.toInt() ?: 0
                                val isActive = doc.getBoolean("isActive") ?: true
                                val createdAt = doc.getLong("createdAt") ?: 0L

                                val rec = RecurringTransaction(
                                    id = id,
                                    amount = amount,
                                    category = category,
                                    note = note,
                                    paymentMode = paymentMode,
                                    dayOfMonth = dayOfMonth,
                                    lastTriggeredMonth = lastTriggeredMonth,
                                    isActive = isActive,
                                    createdAt = createdAt
                                )
                                viewModelScope.launch {
                                    repository.insertRecurringTransaction(rec)
                                }
                            }
                        }
                    }
                    .addOnFailureListener { exception ->
                        triggerCriticalError(exception)
                    }
                    .addOnCompleteListener { checkComplete() }

                firestore.collection("users").document(user.uid)
                    .collection("settings").document("budget").get()
                    .addOnSuccessListener { doc ->
                        val limit = doc.getDouble("monthlyLimit")
                        if (limit != null) {
                            viewModelScope.launch {
                                repository.saveBudgetSetting(limit)
                            }
                        }
                    }
                    .addOnFailureListener { exception ->
                        triggerCriticalError(exception)
                    }
                    .addOnCompleteListener { checkComplete() }

                firestore.collection("users").document(user.uid).get()
                    .addOnSuccessListener { doc ->
                        val name = doc.getString("displayName")
                        if (name != null) {
                            _profileName.value = name
                            prefs.edit().putString("profile_name", name).apply()
                        }
                        val currency = doc.getString("currency")
                        if (currency != null) {
                            _selectedCurrencyCode.value = currency
                            prefs.edit().putString("selected_currency_code", currency).apply()
                        }
                    }
                    .addOnFailureListener { exception ->
                        triggerCriticalError(exception)
                    }
                    .addOnCompleteListener { checkComplete() }

                firestore.collection("users").document(user.uid)
                    .collection("notification_preferences").document("preferences").get()
                    .addOnSuccessListener { doc ->
                        if (doc != null && doc.exists()) {
                            val enabled = doc.getBoolean("enabled")
                            val interval = doc.getString("interval")
                            val hour = doc.getLong("hour")?.toInt()
                            val minute = doc.getLong("minute")?.toInt()
                            val dayOfWeek = doc.getLong("dayOfWeek")?.toInt()

                            if (enabled != null) {
                                _goalRemindersEnabled.value = enabled
                                prefs.edit().putBoolean("goal_reminders_enabled", enabled).apply()
                            }
                            if (interval != null) {
                                _goalReminderInterval.value = interval
                                prefs.edit().putString("goal_reminder_interval", interval).apply()
                            }
                            if (hour != null) {
                                _goalReminderHour.value = hour
                                prefs.edit().putInt("goal_reminder_hour", hour).apply()
                            }
                            if (minute != null) {
                                _goalReminderMinute.value = minute
                                prefs.edit().putInt("goal_reminder_minute", minute).apply()
                            }
                            if (dayOfWeek != null) {
                                _goalReminderDayOfWeek.value = dayOfWeek
                                prefs.edit().putInt("goal_reminder_day_of_week", dayOfWeek).apply()
                            }
                            com.example.receiver.NotificationScheduler.scheduleReminder(application)
                        }
                    }
                    .addOnFailureListener { exception ->
                        triggerCriticalError(exception)
                    }
                    .addOnCompleteListener { checkComplete() }

            } catch (e: Exception) {
                e.printStackTrace()
                _isFetchingFromCloud.value = false
            }
        }
    }

    // Customizable User Profile Settings
    private val _profileName = MutableStateFlow(prefs.getString("profile_name", "Aryan") ?: "Aryan")
    val profileName: StateFlow<String> = _profileName.asStateFlow()

    private val _upiId = MutableStateFlow(prefs.getString("upi_id", "aryan@okaxis") ?: "aryan@okaxis")
    val upiId: StateFlow<String> = _upiId.asStateFlow()

    private val _biometricEnabled = MutableStateFlow(prefs.getBoolean("biometric_enabled", false))
    val biometricEnabled: StateFlow<Boolean> = _biometricEnabled.asStateFlow()

    // Backup states
    private val _backupStatus = MutableStateFlow("")
    val backupStatus: StateFlow<String> = _backupStatus.asStateFlow()

    private val _lastBackupDate = MutableStateFlow(prefs.getLong("last_backup_date", 0L))
    val lastBackupDate: StateFlow<Long> = _lastBackupDate.asStateFlow()

    private val _backupSize = MutableStateFlow(prefs.getString("backup_size", "0 B") ?: "0 B")
    val backupSize: StateFlow<String> = _backupSize.asStateFlow()

    private val _selectedTheme = MutableStateFlow(
        run {
            val saved = prefs.getString("selected_theme", AppTheme.SANDSTONE.name) ?: AppTheme.SANDSTONE.name
            try {
                AppTheme.valueOf(saved)
            } catch (e: Exception) {
                AppTheme.SANDSTONE
            }
        }
    )
    val selectedTheme: StateFlow<AppTheme> = _selectedTheme.asStateFlow()

    private val _selectedFont = MutableStateFlow(
        run {
            val saved = prefs.getString("selected_font", AppFont.DEFAULT.name) ?: AppFont.DEFAULT.name
            try {
                AppFont.valueOf(saved)
            } catch (e: Exception) {
                AppFont.DEFAULT
            }
        }
    )
    val selectedFont: StateFlow<AppFont> = _selectedFont.asStateFlow()

    private val _appPasscode = MutableStateFlow(prefs.getString("app_passcode", "1234") ?: "1234")
    val appPasscode: StateFlow<String> = _appPasscode.asStateFlow()

    // Custom categories persistent state
    private fun loadCustomCategories(key: String, defaults: List<String>): List<String> {
        val saved = prefs.getString(key, null) ?: return defaults
        return saved.split(",").filter { it.isNotEmpty() }
    }

    private val _customExpenseCategories = MutableStateFlow(
        loadCustomCategories(
            "custom_expense_categories",
            listOf("Food", "Shopping", "Rent", "Groceries", "Utilities", "Leisure", "Travel", "Other")
        )
    )
    val customExpenseCategories: StateFlow<List<String>> = _customExpenseCategories.asStateFlow()

    private val _customIncomeCategories = MutableStateFlow(
        loadCustomCategories(
            "custom_income_categories",
            listOf("Salary", "Investment", "Refund", "Gifts", "Other")
        )
    )
    val customIncomeCategories: StateFlow<List<String>> = _customIncomeCategories.asStateFlow()

    fun addCustomCategory(isIncome: Boolean, name: String) {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return
        val key = if (isIncome) "custom_income_categories" else "custom_expense_categories"
        val flow = if (isIncome) _customIncomeCategories else _customExpenseCategories
        
        val current = flow.value.toMutableList()
        if (!current.any { it.equals(cleanName, ignoreCase = true) }) {
            val index = current.indexOf("Other")
            if (index != -1) {
                current.add(index, cleanName)
            } else {
                current.add(cleanName)
            }
            flow.value = current
            prefs.edit().putString(key, current.joinToString(",")).apply()
        }
    }

    // --- ADVANCED FEATURES PERSISTENT STATE ---
    
    // Category Budgets State (JSON Map of Category -> Double)
    private val _categoryBudgets = MutableStateFlow<Map<String, Double>>(
        run {
            val saved = prefs.getString("category_budgets", "{}") ?: "{}"
            try {
                val obj = org.json.JSONObject(saved)
                val map = mutableMapOf<String, Double>()
                obj.keys().forEach { key ->
                    map[key] = obj.getDouble(key)
                }
                map
            } catch (e: Exception) {
                emptyMap()
            }
        }
    )
    val categoryBudgets: StateFlow<Map<String, Double>> = _categoryBudgets.asStateFlow()

    fun setCategoryBudget(category: String, amount: Double) {
        val current = _categoryBudgets.value.toMutableMap()
        if (amount <= 0.0) {
            current.remove(category)
        } else {
            current[category] = amount
        }
        _categoryBudgets.value = current
        val obj = org.json.JSONObject()
        current.forEach { (k, v) -> obj.put(k, v) }
        prefs.edit().putString("category_budgets", obj.toString()).apply()
    }

    // No-Spend Challenge Target Days
    private val _noSpendGoalDays = MutableStateFlow(prefs.getInt("no_spend_goal_days", 15))
    val noSpendGoalDays: StateFlow<Int> = _noSpendGoalDays.asStateFlow()

    fun setNoSpendGoalDays(days: Int) {
        _noSpendGoalDays.value = days
        prefs.edit().putInt("no_spend_goal_days", days).apply()
    }

    // Smart Dashboard Layout List
    private val _dashboardCards = MutableStateFlow<List<String>>(
        run {
            val saved = prefs.getString("dashboard_cards_layout_v2", "") ?: ""
            if (saved.isNotEmpty()) {
                saved.split(",")
            } else {
                listOf(
                    "WALLET_BALANCE",
                    "FINANCIAL_HEALTH",
                    "CATEGORY_BUDGETS",
                    "EMERGENCY_FUND",
                    "TRANSACTION_TEMPLATES",
                    "NO_SPEND_CHALLENGE",
                    "SPENDING_FORECAST",
                    "INCOME_EXPENSE",
                    "MONTHLY_REVIEW",
                    "MERCHANT_INTEL",
                    "ADVANCED_FILTERS",
                    "DATA_INTEGRITY",
                    "SPENDING_MAP",
                    "YEAR_IN_REVIEW",
                    "ARCHIVE_MODE",
                    "SAVINGS_GOALS",
                    "SPENDING_INSIGHTS",
                    "RECURRING_TXS",
                    "RECENT_TXS"
                )
            }
        }
    )
    val dashboardCards: StateFlow<List<String>> = _dashboardCards.asStateFlow()

    private val _hiddenCards = MutableStateFlow<Set<String>>(
        run {
            val saved = prefs.getStringSet("dashboard_hidden_cards_v2", emptySet()) ?: emptySet()
            saved
        }
    )
    val hiddenCards: StateFlow<Set<String>> = _hiddenCards.asStateFlow()

    private val _pinnedCards = MutableStateFlow<Set<String>>(
        run {
            val saved = prefs.getStringSet("dashboard_pinned_cards_v2", emptySet()) ?: emptySet()
            saved
        }
    )
    val pinnedCards: StateFlow<Set<String>> = _pinnedCards.asStateFlow()

    fun updateDashboardLayout(cards: List<String>, hidden: Set<String>, pinned: Set<String>) {
        _dashboardCards.value = cards
        _hiddenCards.value = hidden
        _pinnedCards.value = pinned
        prefs.edit()
            .putString("dashboard_cards_layout_v2", cards.joinToString(","))
            .putStringSet("dashboard_hidden_cards_v2", hidden)
            .putStringSet("dashboard_pinned_cards_v2", pinned)
            .apply()
    }

    // Transaction Templates State
    private val _transactionTemplates = MutableStateFlow<List<com.example.ui.components.TransactionTemplate>>(
        run {
            val saved = prefs.getString("transaction_templates", "[]") ?: "[]"
            try {
                val arr = org.json.JSONArray(saved)
                val list = mutableListOf<com.example.ui.components.TransactionTemplate>()
                for (i in 0 until arr.length()) {
                    list.add(com.example.ui.components.TransactionTemplate.fromJson(arr.getString(i)))
                }
                list
            } catch (e: Exception) {
                emptyList()
            }
        }
    )
    val transactionTemplates: StateFlow<List<com.example.ui.components.TransactionTemplate>> = _transactionTemplates.asStateFlow()

    fun addTransactionTemplate(template: com.example.ui.components.TransactionTemplate) {
        val current = _transactionTemplates.value.toMutableList()
        current.add(template)
        _transactionTemplates.value = current
        val arr = org.json.JSONArray()
        current.forEach { arr.put(it.toJson()) }
        prefs.edit().putString("transaction_templates", arr.toString()).apply()
    }

    fun deleteTransactionTemplate(template: com.example.ui.components.TransactionTemplate) {
        val current = _transactionTemplates.value.toMutableList()
        current.remove(template)
        _transactionTemplates.value = current
        val arr = org.json.JSONArray()
        current.forEach { arr.put(it.toJson()) }
        prefs.edit().putString("transaction_templates", arr.toString()).apply()
    }

    // Filter Presets State
    private val _filterPresets = MutableStateFlow<List<com.example.ui.components.FilterPreset>>(
        run {
            val saved = prefs.getString("filter_presets", "[]") ?: "[]"
            try {
                val arr = org.json.JSONArray(saved)
                val list = mutableListOf<com.example.ui.components.FilterPreset>()
                for (i in 0 until arr.length()) {
                    list.add(com.example.ui.components.FilterPreset.fromJson(arr.getString(i)))
                }
                list
            } catch (e: Exception) {
                emptyList()
            }
        }
    )
    val filterPresets: StateFlow<List<com.example.ui.components.FilterPreset>> = _filterPresets.asStateFlow()

    fun addFilterPreset(preset: com.example.ui.components.FilterPreset) {
        val current = _filterPresets.value.toMutableList()
        current.add(preset)
        _filterPresets.value = current
        val arr = org.json.JSONArray()
        current.forEach { arr.put(it.toJson()) }
        prefs.edit().putString("filter_presets", arr.toString()).apply()
    }

    fun deleteFilterPreset(preset: com.example.ui.components.FilterPreset) {
        val current = _filterPresets.value.toMutableList()
        current.remove(preset)
        _filterPresets.value = current
        val arr = org.json.JSONArray()
        current.forEach { arr.put(it.toJson()) }
        prefs.edit().putString("filter_presets", arr.toString()).apply()
    }

    // Location Enabled / Coordinates (Spending Map)
    private val _locationEnabled = MutableStateFlow(prefs.getBoolean("spending_location_enabled", false))
    val locationEnabled: StateFlow<Boolean> = _locationEnabled.asStateFlow()

    fun setLocationEnabled(enabled: Boolean) {
        _locationEnabled.value = enabled
        prefs.edit().putBoolean("spending_location_enabled", enabled).apply()
    }

    // Smart Reminders
    private val _smartRemindersEnabled = MutableStateFlow(prefs.getBoolean("smart_reminders_enabled", false))
    val smartRemindersEnabled: StateFlow<Boolean> = _smartRemindersEnabled.asStateFlow()

    fun setSmartRemindersEnabled(enabled: Boolean) {
        _smartRemindersEnabled.value = enabled
        prefs.edit().putBoolean("smart_reminders_enabled", enabled).apply()
    }

    // Goal Achievement Reminders
    private val _goalRemindersEnabled = MutableStateFlow(prefs.getBoolean("goal_reminders_enabled", true))
    val goalRemindersEnabled: StateFlow<Boolean> = _goalRemindersEnabled.asStateFlow()

    private val _goalReminderInterval = MutableStateFlow(prefs.getString("goal_reminder_interval", "daily") ?: "daily")
    val goalReminderInterval: StateFlow<String> = _goalReminderInterval.asStateFlow()

    private val _goalReminderHour = MutableStateFlow(prefs.getInt("goal_reminder_hour", 9))
    val goalReminderHour: StateFlow<Int> = _goalReminderHour.asStateFlow()

    private val _goalReminderMinute = MutableStateFlow(prefs.getInt("goal_reminder_minute", 0))
    val goalReminderMinute: StateFlow<Int> = _goalReminderMinute.asStateFlow()

    private val _goalReminderDayOfWeek = MutableStateFlow(prefs.getInt("goal_reminder_day_of_week", Calendar.SUNDAY))
    val goalReminderDayOfWeek: StateFlow<Int> = _goalReminderDayOfWeek.asStateFlow()

    fun uploadNotificationPreferencesToCloud() {
        val user = currentUser.value ?: return
        if (!isCloudEnabled) return
        val data = mapOf(
            "enabled" to _goalRemindersEnabled.value,
            "interval" to _goalReminderInterval.value,
            "hour" to _goalReminderHour.value,
            "minute" to _goalReminderMinute.value,
            "dayOfWeek" to _goalReminderDayOfWeek.value,
            "updatedAt" to System.currentTimeMillis()
        )
        try {
            firestore.collection("users").document(user.uid)
                .collection("notification_preferences").document("preferences")
                .set(data)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun setGoalRemindersEnabled(enabled: Boolean) {
        _goalRemindersEnabled.value = enabled
        prefs.edit().putBoolean("goal_reminders_enabled", enabled).apply()
        com.example.receiver.NotificationScheduler.scheduleReminder(application)
        uploadNotificationPreferencesToCloud()
    }

    fun setGoalReminderInterval(interval: String) {
        _goalReminderInterval.value = interval
        prefs.edit().putString("goal_reminder_interval", interval).apply()
        com.example.receiver.NotificationScheduler.scheduleReminder(application)
        uploadNotificationPreferencesToCloud()
    }

    fun setGoalReminderTime(hour: Int, minute: Int) {
        _goalReminderHour.value = hour
        _goalReminderMinute.value = minute
        prefs.edit().putInt("goal_reminder_hour", hour).putInt("goal_reminder_minute", minute).apply()
        com.example.receiver.NotificationScheduler.scheduleReminder(application)
        uploadNotificationPreferencesToCloud()
    }

    fun setGoalReminderDayOfWeek(dayOfWeek: Int) {
        _goalReminderDayOfWeek.value = dayOfWeek
        prefs.edit().putInt("goal_reminder_day_of_week", dayOfWeek).apply()
        com.example.receiver.NotificationScheduler.scheduleReminder(application)
        uploadNotificationPreferencesToCloud()
    }

    // Archive Cutoff Timestamp
    private val _archiveCutoffTimestamp = MutableStateFlow(prefs.getLong("archive_cutoff_timestamp", 0L))
    val archiveCutoffTimestamp: StateFlow<Long> = _archiveCutoffTimestamp.asStateFlow()

    fun setArchiveCutoffTimestamp(timestamp: Long) {
        _archiveCutoffTimestamp.value = timestamp
        prefs.edit().putLong("archive_cutoff_timestamp", timestamp).apply()
    }

    // Observable DB states
    val allTransactions: StateFlow<List<Transaction>> = repository.allTransactions
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val unarchivedTransactions: StateFlow<List<Transaction>> = kotlinx.coroutines.flow.combine(
        repository.allTransactions,
        _archiveCutoffTimestamp
    ) { txs, cutoff ->
        txs.filter { it.timestamp >= cutoff }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val budgetSetting = repository.budgetSetting
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

    val allSavingsGoals: StateFlow<List<SavingsGoal>> = repository.allSavingsGoals
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val allRecurringTransactions: StateFlow<List<RecurringTransaction>> = repository.allRecurringTransactions
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // Prepopulate DB with realistic visual data if empty, but ONLY ONCE
    init {
        initFirebaseListener()
        viewModelScope.launch {
            val hasPrepopulated = prefs.getBoolean("has_prepopulated_v5", false)
            if (!hasPrepopulated) {
                val list = repository.allTransactions.first()
                if (list.isEmpty()) {
                    prepopulateData()
                }
                prefs.edit().putBoolean("has_prepopulated_v5", true).apply()
            }
            // Auto-cleanup "Europe Trip" savings goal if it exists on older database versions
            try {
                val goals = repository.allSavingsGoals.first()
                val europeTrip = goals.find { it.name.equals("Europe Trip", ignoreCase = true) }
                if (europeTrip != null) {
                    repository.deleteSavingsGoal(europeTrip)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
            
            // Run processing for recurring transactions
            processRecurringTransactions()

            // Schedule financial goal reminders and evening check-ins
            com.example.receiver.NotificationScheduler.scheduleReminder(application)
        }
    }

    fun processRecurringTransactions() {
        viewModelScope.launch {
            val recurringList = repository.allRecurringTransactions.first()
            val currentCal = Calendar.getInstance()
            val currentYearMonth = currentCal.get(Calendar.YEAR) * 100 + (currentCal.get(Calendar.MONTH) + 1)
            val currentDay = currentCal.get(Calendar.DAY_OF_MONTH)

            for (recurring in recurringList) {
                if (!recurring.isActive) continue

                var lastTriggered = recurring.lastTriggeredMonth
                val targetDay = recurring.dayOfMonth
                var updated = false

                while (true) {
                    val lastYear = lastTriggered / 100
                    val lastMonth = lastTriggered % 100 // 1-12
                    
                    var nextYear = lastYear
                    var nextMonth = lastMonth + 1
                    if (nextMonth > 12) {
                        nextMonth = 1
                        nextYear += 1
                    }
                    val nextYearMonth = nextYear * 100 + nextMonth

                    if (nextYearMonth < currentYearMonth) {
                        // Past month, trigger
                        triggerRecurringTransaction(recurring, nextYear, nextMonth, targetDay)
                        lastTriggered = nextYearMonth
                        updated = true
                    } else if (nextYearMonth == currentYearMonth) {
                        // Current month, only trigger if day is reached or passed
                        if (currentDay >= targetDay) {
                            triggerRecurringTransaction(recurring, nextYear, nextMonth, targetDay)
                            lastTriggered = nextYearMonth
                            updated = true
                        } else {
                            break
                        }
                    } else {
                        // Future month
                        break
                    }
                }

                if (updated) {
                    val updatedRecurring = recurring.copy(lastTriggeredMonth = lastTriggered)
                    repository.insertRecurringTransaction(updatedRecurring)
                }
            }
        }
    }

    private suspend fun triggerRecurringTransaction(
        recurring: RecurringTransaction,
        year: Int,
        month: Int,
        day: Int
    ) {
        val triggerCal = Calendar.getInstance()
        // Note: Month in Calendar is 0-indexed (0 to 11)
        triggerCal.set(Calendar.YEAR, year)
        triggerCal.set(Calendar.MONTH, month - 1)
        
        // Handle days beyond the max day of that specific month gracefully (e.g. 31st of Feb -> 28th of Feb)
        val maxDay = triggerCal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val actualDay = if (day > maxDay) maxDay else day
        triggerCal.set(Calendar.DAY_OF_MONTH, actualDay)
        triggerCal.set(Calendar.HOUR_OF_DAY, 9) // Trigger at 9 AM standard
        triggerCal.set(Calendar.MINUTE, 0)
        triggerCal.set(Calendar.SECOND, 0)
        triggerCal.set(Calendar.MILLISECOND, 0)

        val transaction = Transaction(
            amount = recurring.amount,
            category = recurring.category,
            note = "${recurring.note} (Recurring)",
            timestamp = triggerCal.timeInMillis,
            paymentMode = recurring.paymentMode
        )
        repository.insertTransaction(transaction)
    }

    fun saveRecurringTransaction(
        amount: Double,
        category: String,
        note: String,
        paymentMode: String,
        dayOfMonth: Int,
        isIncome: Boolean,
        startCurrentMonth: Boolean
    ) {
        viewModelScope.launch {
            val currentCal = Calendar.getInstance()
            val currentYear = currentCal.get(Calendar.YEAR)
            val currentMonth = currentCal.get(Calendar.MONTH) + 1 // 1-indexed
            
            val lastTrigger = if (startCurrentMonth) {
                var prevYear = currentYear
                var prevMonth = currentMonth - 1
                if (prevMonth == 0) {
                    prevMonth = 12
                    prevYear -= 1
                }
                prevYear * 100 + prevMonth
            } else {
                currentYear * 100 + currentMonth
            }

            val uniqueId = ((System.currentTimeMillis() % 1000000000L) + (1..1000).random()).toInt()
            val recurring = RecurringTransaction(
                id = uniqueId,
                amount = if (isIncome) amount else -amount,
                category = category,
                note = note,
                paymentMode = paymentMode,
                dayOfMonth = dayOfMonth,
                lastTriggeredMonth = lastTrigger,
                isActive = true
            )
            repository.insertRecurringTransaction(recurring)
            uploadRecurringToCloud(recurring)
            processRecurringTransactions()
        }
    }

    fun toggleRecurringTransactionActive(recurring: RecurringTransaction) {
        viewModelScope.launch {
            val updated = recurring.copy(isActive = !recurring.isActive)
            repository.insertRecurringTransaction(updated)
            uploadRecurringToCloud(updated)
            if (updated.isActive) {
                processRecurringTransactions()
            }
        }
    }

    fun deleteRecurringTransaction(recurring: RecurringTransaction) {
        viewModelScope.launch {
            repository.deleteRecurringTransaction(recurring)
            deleteRecurringFromCloud(recurring.id)
        }
    }

    private suspend fun prepopulateData() {
        val calendar = Calendar.getInstance()
        
        // Save default budget of ₹50,000
        repository.saveBudgetSetting(50000.0)

        // Today
        val now = calendar.timeInMillis

        // Create sample transactions over the past few days/weeks to make charts look gorgeous
        val samples = listOf(
            Transaction(amount = 95000.0, category = "Salary", note = "Monthly Salary Credit", timestamp = now - 15 * 24 * 3600 * 1000L, paymentMode = "Bank Transfer"),
            Transaction(amount = -18000.0, category = "Rent", note = "PG / Apartment Rent", timestamp = now - 14 * 24 * 3600 * 1000L, paymentMode = "Bank Transfer"),
            Transaction(amount = -3500.0, category = "Groceries", note = "Zepto / BigBasket Delivery", timestamp = now - 10 * 24 * 3600 * 1000L, paymentMode = "UPI"),
            Transaction(amount = -499.0, category = "Leisure", note = "Netflix Premium Plan", timestamp = now - 8 * 24 * 3600 * 1000L, paymentMode = "Card"),
            Transaction(amount = -1800.0, category = "Utilities", note = "Electricity Bill Payment", timestamp = now - 6 * 24 * 3600 * 1000L, paymentMode = "UPI"),
            Transaction(amount = -320.0, category = "Food", note = "Chai Tapri & Samosas", timestamp = now - 4 * 24 * 3600 * 1000L, paymentMode = "Cash"),
            Transaction(amount = -4500.0, category = "Shopping", note = "Myntra Fashion Haul", timestamp = now - 3 * 24 * 3600 * 1000L, paymentMode = "UPI"),
            Transaction(amount = -1250.0, category = "Food", note = "Zomato / Swiggy Gourmet", timestamp = now - 2 * 24 * 3600 * 1000L, paymentMode = "UPI"),
            Transaction(amount = -250.0, category = "Travel", note = "Ola Cab / Auto Ride", timestamp = now - 1 * 24 * 3600 * 1000L, paymentMode = "UPI"),
            Transaction(amount = -450.0, category = "Food", note = "Haldiram's Family Lunch", timestamp = now - 12 * 3600 * 1000L, paymentMode = "Cash")
        )

        for (item in samples) {
            repository.insertTransaction(item)
        }

        // Prepopulate one premium Savings Goal (Removed Europe Trip per user request)
        repository.insertSavingsGoal(
            SavingsGoal(
                name = "MacBook Air",
                targetAmount = 95000.0,
                currentSavedAmount = 37450.0,
                targetDate = now + 60 * 24 * 3600 * 1000L,
                notes = "To be used for android programming and mobile designs.",
                iconName = "Laptop",
                colorHex = "#FFC2A878"
            )
        )

        SolioWidgetProvider.triggerUpdate(application)
    }

    // Keypad Logic
    fun onKeyPressed(key: String) {
        val current = _inputAmount.value
        when (key) {
            "C" -> {
                _inputAmount.value = ""
            }
            "⌫" -> {
                if (current.isNotEmpty()) {
                    _inputAmount.value = current.substring(0, current.length - 1)
                }
            }
            "." -> {
                if (!current.contains(".")) {
                    _inputAmount.value = if (current.isEmpty()) "0." else "$current."
                }
            }
            else -> {
                // Limit to 2 decimal places and reasonable length
                val dotIndex = current.indexOf(".")
                if (dotIndex == -1 || current.length - dotIndex <= 2) {
                    if (current.length < 9) {
                        _inputAmount.value = current + key
                    }
                }
            }
        }
    }

    fun setCategory(category: String) {
        _selectedCategory.value = category
    }

    fun setInputAmount(amount: String) {
        _inputAmount.value = amount
    }

    fun setNote(note: String) {
        _inputNote.value = note
    }

    fun setPaymentMode(mode: String) {
        _selectedPaymentMode.value = mode
    }

    fun setIsSplit(split: Boolean) {
        _isSplit.value = split
    }

    fun setSplitPeopleCount(count: Int) {
        _splitPeopleCount.value = count.coerceAtLeast(1)
    }

    fun setSplitWith(with: String) {
        _splitWith.value = with
    }

    fun setSplitStatus(status: String) {
        _splitStatus.value = status
    }

    fun updateProfileName(name: String) {
        val cleanName = name.ifEmpty { "Aryan" }
        _profileName.value = cleanName
        prefs.edit().putString("profile_name", cleanName).apply()
    }

    fun updateUpiId(id: String) {
        val cleanId = id.ifEmpty { "aryan@okaxis" }
        _upiId.value = cleanId
        prefs.edit().putString("upi_id", cleanId).apply()
    }

    fun setBiometricEnabled(enabled: Boolean) {
        _biometricEnabled.value = enabled
        prefs.edit().putBoolean("biometric_enabled", enabled).apply()
    }

    fun selectTheme(theme: AppTheme) {
        _selectedTheme.value = theme
        prefs.edit().putString("selected_theme", theme.name).apply()
    }

    fun selectFont(font: AppFont) {
        _selectedFont.value = font
        prefs.edit().putString("selected_font", font.name).apply()
    }

    fun setAppPasscode(passcode: String) {
        _appPasscode.value = passcode
        prefs.edit().putString("app_passcode", passcode).apply()
    }

    fun setIsIncome(isIncome: Boolean) {
        _isIncome.value = isIncome
        // Autoselect logical category
        if (isIncome) {
            _selectedCategory.value = "Salary"
        } else {
            _selectedCategory.value = "Food"
        }
    }

    fun saveTransaction(): Boolean {
        val amountStr = _inputAmount.value
        val amountVal = amountStr.toDoubleOrNull() ?: 0.0
        if (amountVal <= 0.0) return false

        // Calculate values based on Split settings
        val finalIsSplit = _isSplit.value
        val finalPeopleCount = _splitPeopleCount.value
        val totalAmount = amountVal
        val yourShare = if (finalIsSplit) (totalAmount / finalPeopleCount) else totalAmount
        val remainingShare = if (finalIsSplit) (totalAmount - yourShare) else 0.0
        val withPeople = _splitWith.value
        val statusVal = _splitStatus.value

        val finalAmount = if (_isIncome.value) yourShare else -yourShare
        val categoryVal = _selectedCategory.value
        val noteVal = _inputNote.value.ifEmpty { categoryVal }
        val modeVal = _selectedPaymentMode.value

        val hasLoc = _locationEnabled.value
        val lat = if (hasLoc) 12.9716 + (Math.random() - 0.5) * 0.02 else null
        val lng = if (hasLoc) 77.5946 + (Math.random() - 0.5) * 0.02 else null

        val uniqueId = ((System.currentTimeMillis() % 1000000000L) + (1..1000).random()).toInt()
        val newTx = Transaction(
            id = uniqueId,
            amount = finalAmount,
            category = categoryVal,
            note = noteVal,
            timestamp = System.currentTimeMillis(),
            paymentMode = modeVal,
            isSplit = finalIsSplit,
            splitTotalAmount = totalAmount,
            splitPeopleCount = finalPeopleCount,
            splitYourShare = yourShare,
            splitRemainingShare = remainingShare,
            splitWith = withPeople,
            splitStatus = statusVal,
            latitude = lat,
            longitude = lng
        )

        viewModelScope.launch {
            repository.insertTransaction(newTx)
            uploadTransactionToCloud(newTx)

            // Clear input fields
            _inputAmount.value = ""
            _inputNote.value = ""
            _isIncome.value = false
            _isSplit.value = false
            _splitPeopleCount.value = 2
            _splitWith.value = ""
            _splitStatus.value = "Pending"
            _selectedCategory.value = "Food"
            _selectedPaymentMode.value = "UPI"
            SolioWidgetProvider.triggerUpdate(application)
        }
        return true
    }

    fun deleteTransaction(transaction: Transaction) {
        viewModelScope.launch {
            repository.deleteTransaction(transaction)
            deleteTransactionFromCloud(transaction.id)
            SolioWidgetProvider.triggerUpdate(application)
        }
    }

    fun deleteTransactionById(id: Int) {
        viewModelScope.launch {
            repository.deleteTransactionById(id)
            deleteTransactionFromCloud(id)
            SolioWidgetProvider.triggerUpdate(application)
        }
    }

    // Zero-Manual-Entry (OCR, SMS, Shared Intent) States
    private val _sharedSmsText = MutableStateFlow<String?>(null)
    val sharedSmsText: StateFlow<String?> = _sharedSmsText.asStateFlow()

    private val _sharedImageUri = MutableStateFlow<String?>(null)
    val sharedImageUri: StateFlow<String?> = _sharedImageUri.asStateFlow()

    private val _isSharedIntentActive = MutableStateFlow(false)
    val isSharedIntentActive: StateFlow<Boolean> = _isSharedIntentActive.asStateFlow()

    fun setSharedSmsText(text: String?) {
        _sharedSmsText.value = text
        _isSharedIntentActive.value = text != null
    }

    fun setSharedImageUri(uri: String?) {
        _sharedImageUri.value = uri
        _isSharedIntentActive.value = uri != null
    }

    fun clearSharedIntent() {
        _sharedSmsText.value = null
        _sharedImageUri.value = null
        _isSharedIntentActive.value = false
    }

    fun bulkImportTransactions(list: List<Transaction>) {
        viewModelScope.launch {
            list.forEach { tx ->
                repository.insertTransaction(tx)
                uploadTransactionToCloud(tx)
            }
            SolioWidgetProvider.triggerUpdate(application)
        }
    }

    fun updateBudget(limit: Double) {
        viewModelScope.launch {
            repository.saveBudgetSetting(limit)
            uploadBudgetToCloud(limit)
            SolioWidgetProvider.triggerUpdate(application)
        }
    }

    // Savings Goals Operations
    fun saveSavingsGoal(goal: SavingsGoal) {
        val uniqueId = if (goal.id == 0) ((System.currentTimeMillis() % 1000000000L) + (1..1000).random()).toInt() else goal.id
        val isCompletedNow = goal.currentSavedAmount >= goal.targetAmount
        val finalGoal = goal.copy(
            id = uniqueId,
            completedDate = if (isCompletedNow) (goal.completedDate ?: System.currentTimeMillis()) else null
        )
        viewModelScope.launch {
            repository.insertSavingsGoal(finalGoal)
            uploadSavingsGoalToCloud(finalGoal)
            SolioWidgetProvider.triggerUpdate(application)
        }
    }

    fun deleteSavingsGoal(goal: SavingsGoal) {
        viewModelScope.launch {
            repository.deleteSavingsGoal(goal)
            deleteSavingsGoalFromCloud(goal.id)
            SolioWidgetProvider.triggerUpdate(application)
        }
    }

    fun addMoneyToSavingsGoal(goal: SavingsGoal, amount: Double) {
        viewModelScope.launch {
            val newAmount = goal.currentSavedAmount + amount
            val isCompletedNow = newAmount >= goal.targetAmount
            val updated = goal.copy(
                currentSavedAmount = newAmount,
                completedDate = if (isCompletedNow) (goal.completedDate ?: System.currentTimeMillis()) else null
            )
            repository.insertSavingsGoal(updated)
            uploadSavingsGoalToCloud(updated)
            SolioWidgetProvider.triggerUpdate(application)
        }
    }

    // Estimated completion date based on daily net savings rate
    fun getEstimatedCompletionString(goal: SavingsGoal): String {
        val transactions = allTransactions.value
        if (transactions.isEmpty()) return "N/A (No transactions recorded)"
        
        val totalIncome = transactions.filter { it.amount > 0 }.sumOf { it.amount }
        val totalExpense = transactions.filter { it.amount < 0 }.sumOf { -it.amount }
        val netSavings = totalIncome - totalExpense

        // Calculate days elapsed from oldest transaction to today
        val oldestTx = transactions.minByOrNull { it.timestamp }
        val elapsedDays = if (oldestTx != null) {
            val diffMs = System.currentTimeMillis() - oldestTx.timestamp
            (diffMs / (24 * 3600 * 1000.0)).coerceAtLeast(1.0)
        } else {
            1.0
        }

        val dailySavingRate = netSavings / elapsedDays
        val remaining = goal.targetAmount - goal.currentSavedAmount
        if (remaining <= 0) return "Goal Achieved!"

        return if (dailySavingRate > 0) {
            val remainingDays = remaining / dailySavingRate
            val calendar = Calendar.getInstance()
            calendar.add(Calendar.DAY_OF_YEAR, remainingDays.toInt().coerceAtLeast(1))
            val sdf = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH)
            "Est. Date: " + sdf.format(calendar.time)
        } else {
            "Est. Date: -- (Net savings is negative/zero)"
        }
    }

    // Spendings Insights Engine (LOCAL CALCULATION, NO AI)
    fun getSpendingInsights(): List<String> {
        val txs = allTransactions.value
        val insights = mutableListOf<String>()

        if (txs.isEmpty()) {
            return listOf("Start adding transactions to unlock spending insights!")
        }

        val cal = Calendar.getInstance()
        val currentYear = cal.get(Calendar.YEAR)
        val currentMonth = cal.get(Calendar.MONTH)

        // Filter this month's transactions
        val thisMonthTxs = txs.filter {
            val tCal = Calendar.getInstance().apply { timeInMillis = it.timestamp }
            tCal.get(Calendar.YEAR) == currentYear && tCal.get(Calendar.MONTH) == currentMonth
        }

        // Filter last month's transactions
        val lastMonthTxs = txs.filter {
            val tCal = Calendar.getInstance().apply { timeInMillis = it.timestamp }
            val lastMonth = if (currentMonth == 0) 11 else currentMonth - 1
            val lastYear = if (currentMonth == 0) currentYear - 1 else currentYear
            tCal.get(Calendar.YEAR) == lastYear && tCal.get(Calendar.MONTH) == lastMonth
        }

        val formatter = NumberFormat.getCurrencyInstance(Locale("en", "IN")).apply {
            maximumFractionDigits = 0
        }

        // 1. UPI payment percentage
        val upiTxs = thisMonthTxs.filter { it.paymentMode.equals("UPI", ignoreCase = true) }
        val upiTotal = upiTxs.sumOf { if (it.amount < 0) -it.amount else 0.0 }
        val totalExpenseThisMonth = thisMonthTxs.filter { it.amount < 0 }.sumOf { -it.amount }
        if (totalExpenseThisMonth > 0) {
            val upiPct = ((upiTotal / totalExpenseThisMonth) * 100).toInt()
            if (upiPct > 0) {
                insights.add("UPI accounts for $upiPct% of your payments this month.")
            }
        }

        // 2. Food spending comparison
        val foodThisMonth = thisMonthTxs.filter { it.category.equals("Food", ignoreCase = true) && it.amount < 0 }.sumOf { -it.amount }
        val foodLastMonth = lastMonthTxs.filter { it.category.equals("Food", ignoreCase = true) && it.amount < 0 }.sumOf { -it.amount }
        if (foodThisMonth > foodLastMonth && foodLastMonth > 0) {
            val diff = foodThisMonth - foodLastMonth
            val diffStr = formatter.format(diff).replace("INR", "₹").replace("Rs.", "₹")
            insights.add("You spent $diffStr more on Food this month compared to last month.")
        } else if (foodThisMonth < foodLastMonth && foodThisMonth > 0) {
            val diff = foodLastMonth - foodThisMonth
            val diffStr = formatter.format(diff).replace("INR", "₹").replace("Rs.", "₹")
            insights.add("Awesome! You saved $diffStr on Food this month.")
        }

        // 3. Shopping spending comparison
        val shopThisMonth = thisMonthTxs.filter { it.category.equals("Shopping", ignoreCase = true) && it.amount < 0 }.sumOf { -it.amount }
        val shopLastMonth = lastMonthTxs.filter { it.category.equals("Shopping", ignoreCase = true) && it.amount < 0 }.sumOf { -it.amount }
        if (shopThisMonth > shopLastMonth && shopLastMonth > 0) {
            val pctInc = (((shopThisMonth - shopLastMonth) / shopLastMonth) * 100).toInt()
            insights.add("Shopping spending increased by $pctInc% this month.")
        } else if (shopThisMonth < shopLastMonth && shopThisMonth > 0) {
            val pctDec = (((shopLastMonth - shopThisMonth) / shopLastMonth) * 100).toInt()
            insights.add("Great! Shopping spending decreased by $pctDec% this month.")
        }

        // 4. Overall Spending compare
        val totalExpenseLastMonth = lastMonthTxs.filter { it.amount < 0 }.sumOf { -it.amount }
        if (totalExpenseThisMonth > 0 && totalExpenseLastMonth > 0) {
            if (totalExpenseThisMonth < totalExpenseLastMonth) {
                insights.add("You are spending less than last month. Keep it up!")
            } else {
                insights.add("Your overall monthly spending has exceeded last month's.")
            }
        }

        // 5. Weekday vs Weekend spending
        // Let's check average spending on Saturday/Sunday vs Monday-Friday
        val weekendExpenses = txs.filter {
            val tCal = Calendar.getInstance().apply { timeInMillis = it.timestamp }
            val dayOfWeek = tCal.get(Calendar.DAY_OF_WEEK)
            it.amount < 0 && (dayOfWeek == Calendar.SATURDAY || dayOfWeek == Calendar.SUNDAY)
        }
        val weekdayExpenses = txs.filter {
            val tCal = Calendar.getInstance().apply { timeInMillis = it.timestamp }
            val dayOfWeek = tCal.get(Calendar.DAY_OF_WEEK)
            it.amount < 0 && dayOfWeek != Calendar.SATURDAY && dayOfWeek != Calendar.SUNDAY
        }

        val totalWeekend = weekendExpenses.sumOf { -it.amount }
        val totalWeekday = weekdayExpenses.sumOf { -it.amount }

        if (totalWeekday > 0 && totalWeekend > 0) {
            val weekendDaysCount = weekendExpenses.map {
                val c = Calendar.getInstance().apply { timeInMillis = it.timestamp }
                c.get(Calendar.DAY_OF_YEAR)
            }.distinct().size.coerceAtLeast(1)
            
            val weekdayDaysCount = weekdayExpenses.map {
                val c = Calendar.getInstance().apply { timeInMillis = it.timestamp }
                c.get(Calendar.DAY_OF_YEAR)
            }.distinct().size.coerceAtLeast(1)

            val avgWeekend = totalWeekend / weekendDaysCount
            val avgWeekday = totalWeekday / weekdayDaysCount

            if (avgWeekend > avgWeekday) {
                val pctDiff = (((avgWeekend - avgWeekday) / avgWeekday) * 100).toInt()
                insights.add("Weekends cost you $pctDiff% more on average than weekdays.")
            } else {
                val pctDiff = (((avgWeekday - avgWeekend) / avgWeekend) * 100).toInt()
                insights.add("Weekdays cost you $pctDiff% more than weekends.")
            }
        }

        if (insights.isEmpty()) {
            insights.add("UPI accounts for 100% of your digital splits.")
            insights.add("You are doing well maintaining your monthly budget.")
            insights.add("Log transactions daily to generate detailed charts and insights.")
        }

        return insights
    }

    // BACKUP & RESTORE IMPLEMENTATION
    fun exportBackupJson(): String {
        try {
            val txList = allTransactions.value
            val goalsList = allSavingsGoals.value

            val backupObj = JSONObject()
            backupObj.put("version", 3)
            backupObj.put("backupDate", System.currentTimeMillis())

            val txArray = JSONArray()
            for (tx in txList) {
                val obj = JSONObject()
                obj.put("id", tx.id)
                obj.put("amount", tx.amount)
                obj.put("category", tx.category)
                obj.put("note", tx.note)
                obj.put("timestamp", tx.timestamp)
                obj.put("paymentMode", tx.paymentMode)
                obj.put("isSplit", tx.isSplit)
                obj.put("splitTotalAmount", tx.splitTotalAmount)
                obj.put("splitPeopleCount", tx.splitPeopleCount)
                obj.put("splitYourShare", tx.splitYourShare)
                obj.put("splitRemainingShare", tx.splitRemainingShare)
                obj.put("splitWith", tx.splitWith)
                obj.put("splitStatus", tx.splitStatus)
                txArray.put(obj)
            }
            backupObj.put("transactions", txArray)

            val goalsArray = JSONArray()
            for (g in goalsList) {
                val obj = JSONObject()
                obj.put("id", g.id)
                obj.put("name", g.name)
                obj.put("targetAmount", g.targetAmount)
                obj.put("currentSavedAmount", g.currentSavedAmount)
                obj.put("targetDate", g.targetDate ?: 0L)
                obj.put("notes", g.notes ?: "")
                obj.put("iconName", g.iconName)
                obj.put("colorHex", g.colorHex)
                goalsArray.put(obj)
            }
            backupObj.put("savingsGoals", goalsArray)

            val jsonStr = backupObj.toString(2)
            val sizeBytes = jsonStr.toByteArray().size
            val sizeKb = String.format(Locale.ENGLISH, "%.2f KB", sizeBytes / 1024.0)

            _lastBackupDate.value = System.currentTimeMillis()
            _backupSize.value = sizeKb

            prefs.edit()
                .putLong("last_backup_date", System.currentTimeMillis())
                .putString("backup_size", sizeKb)
                .apply()

            _backupStatus.value = "Backup exported successfully!"
            return jsonStr
        } catch (e: Exception) {
            _backupStatus.value = "Failed to export: ${e.message}"
            return ""
        }
    }

    fun exportBackupCsv(): String {
        val sb = java.lang.StringBuilder()
        sb.append("Type,Amount,Category,Note,Date,PaymentMode,IsSplit,SplitTotal,PeopleCount,YourShare,RemainingShare,SplitWith,Status\n")
        
        // Export Transactions
        for (tx in allTransactions.value) {
            sb.append("Transaction,")
            sb.append("${tx.amount},")
            sb.append("\"${tx.category.replace("\"", "\"\"")}\",")
            sb.append("\"${tx.note.replace("\"", "\"\"")}\",")
            sb.append("${SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.ENGLISH).format(tx.timestamp)},")
            sb.append("${tx.paymentMode},")
            sb.append("${tx.isSplit},")
            sb.append("${tx.splitTotalAmount},")
            sb.append("${tx.splitPeopleCount},")
            sb.append("${tx.splitYourShare},")
            sb.append("${tx.splitRemainingShare},")
            sb.append("\"${tx.splitWith.replace("\"", "\"\"")}\",")
            sb.append("${tx.splitStatus}\n")
        }

        // Export Savings Goals
        sb.append("\nType,GoalName,TargetAmount,CurrentSaved,TargetDate,Notes,Icon,Color\n")
        for (g in allSavingsGoals.value) {
            sb.append("SavingsGoal,")
            sb.append("\"${g.name.replace("\"", "\"\"")}\",")
            sb.append("${g.targetAmount},")
            sb.append("${g.currentSavedAmount},")
            sb.append("${g.targetDate ?: 0L},")
            sb.append("\"${(g.notes ?: "").replace("\"", "\"\"")}\",")
            sb.append("${g.iconName},")
            sb.append("${g.colorHex}\n")
        }

        return sb.toString()
    }

    fun importBackupJson(jsonStr: String): Boolean {
        var cleanStr = jsonStr.trim()
        if (cleanStr.startsWith("```")) {
            cleanStr = cleanStr.substringAfter("json").substringBeforeLast("```").trim()
        }
        if (cleanStr.isEmpty()) {
            _backupStatus.value = "Empty backup content!"
            return false
        }
        try {
            val backupObj = JSONObject(cleanStr)
            
            // Check essential keys to verify validity
            if (!backupObj.has("transactions")) {
                _backupStatus.value = "Invalid backup format: Missing transactions."
                return false
            }

            val txArray = backupObj.getJSONArray("transactions")
            val goalsArray = if (backupObj.has("savingsGoals")) backupObj.getJSONArray("savingsGoals") else null

            // Run database restoration synchronously on IO thread to prevent asynchronous race conditions and ensure a reliable return value
            kotlinx.coroutines.runBlocking(kotlinx.coroutines.Dispatchers.IO) {
                // Snapshot the current list to avoid any modification or lazy loading exceptions
                val txsToDelete = allTransactions.value.toList()
                val goalsToDelete = allSavingsGoals.value.toList()
                
                // Clear existing
                for (tx in txsToDelete) {
                    repository.deleteTransaction(tx)
                }
                for (g in goalsToDelete) {
                    repository.deleteSavingsGoal(g)
                }

                // Insert transactions
                for (i in 0 until txArray.length()) {
                    val obj = txArray.getJSONObject(i)
                    val tx = Transaction(
                        amount = obj.getDouble("amount"),
                        category = obj.getString("category"),
                        note = obj.getString("note"),
                        timestamp = obj.getLong("timestamp"),
                        paymentMode = obj.optString("paymentMode", "Cash"),
                        isSplit = obj.optBoolean("isSplit", false),
                        splitTotalAmount = obj.optDouble("splitTotalAmount", 0.0),
                        splitPeopleCount = obj.optInt("splitPeopleCount", 1),
                        splitYourShare = obj.optDouble("splitYourShare", 0.0),
                        splitRemainingShare = obj.optDouble("splitRemainingShare", 0.0),
                        splitWith = obj.optString("splitWith", ""),
                        splitStatus = obj.optString("splitStatus", "Pending")
                    )
                    repository.insertTransaction(tx)
                }

                // Insert savings goals
                if (goalsArray != null) {
                    for (i in 0 until goalsArray.length()) {
                        val obj = goalsArray.getJSONObject(i)
                        val targetD = obj.optLong("targetDate", 0L)
                        val goal = SavingsGoal(
                            name = obj.getString("name"),
                            targetAmount = obj.getDouble("targetAmount"),
                            currentSavedAmount = obj.getDouble("currentSavedAmount"),
                            targetDate = if (targetD > 0) targetD else null,
                            notes = obj.optString("notes", null),
                            iconName = obj.optString("iconName", "Star"),
                            colorHex = obj.optString("colorHex", "#FF4F7A5B")
                        )
                        repository.insertSavingsGoal(goal)
                    }
                }

                try {
                    SolioWidgetProvider.triggerUpdate(application)
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }

            _backupStatus.value = "Restore completed successfully!"
            return true
        } catch (e: Exception) {
            e.printStackTrace()
            _backupStatus.value = "Failed to restore: Invalid backup file!"
            return false
        }
    }

    private fun parseCsvLine(line: String): List<String> {
        val result = mutableListOf<String>()
        var inQuotes = false
        val current = java.lang.StringBuilder()
        var i = 0
        while (i < line.length) {
            val c = line[i]
            if (c == '"') {
                if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                    current.append('"')
                    i++
                } else {
                    inQuotes = !inQuotes
                }
            } else if (c == ',' && !inQuotes) {
                result.add(current.toString())
                current.setLength(0)
            } else {
                current.append(c)
            }
            i++
        }
        result.add(current.toString())
        return result
    }

    fun importBackupCsv(csvStr: String): Boolean {
        if (csvStr.trim().isEmpty()) {
            _backupStatus.value = "Empty CSV content!"
            return false
        }
        try {
            val lines = csvStr.lines()
            if (lines.isEmpty()) return false

            val parsedTransactions = mutableListOf<Transaction>()
            val parsedGoals = mutableListOf<SavingsGoal>()

            val firstLine = lines.firstOrNull() ?: ""
            val isCustomFormat = firstLine.contains("SplitTotal") || firstLine.contains("CurrentSaved") || lines.any { it.startsWith("Transaction,") || it.startsWith("SavingsGoal,") }

            if (isCustomFormat) {
                for (line in lines) {
                    if (line.trim().isEmpty() || line.startsWith("Type,")) continue
                    val row = parseCsvLine(line)
                    if (row.isEmpty()) continue
                    
                    if (row[0] == "Transaction") {
                        if (row.size >= 6) {
                            val amount = row[1].toDoubleOrNull() ?: 0.0
                            val category = row[2]
                            val note = row[3]
                            val dateStr = row[4]
                            val paymentMode = row[5]
                            
                            val timestamp = try {
                                SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.ENGLISH).parse(dateStr)?.time ?: System.currentTimeMillis()
                            } catch (e: Exception) {
                                System.currentTimeMillis()
                            }

                            val isSplit = row.getOrNull(6)?.toBoolean() ?: false
                            val splitTotalAmount = row.getOrNull(7)?.toDoubleOrNull() ?: 0.0
                            val splitPeopleCount = row.getOrNull(8)?.toIntOrNull() ?: 1
                            val splitYourShare = row.getOrNull(9)?.toDoubleOrNull() ?: 0.0
                            val splitRemainingShare = row.getOrNull(10)?.toDoubleOrNull() ?: 0.0
                            val splitWith = row.getOrNull(11) ?: ""
                            val splitStatus = row.getOrNull(12) ?: ""

                            val tx = Transaction(
                                id = ((System.currentTimeMillis() % 1000000000L) + (1..1000).random()).toInt(),
                                amount = amount,
                                category = category,
                                note = note,
                                timestamp = timestamp,
                                paymentMode = paymentMode,
                                isSplit = isSplit,
                                splitTotalAmount = splitTotalAmount,
                                splitPeopleCount = splitPeopleCount,
                                splitYourShare = splitYourShare,
                                splitRemainingShare = splitRemainingShare,
                                splitWith = splitWith,
                                splitStatus = splitStatus
                            )
                            parsedTransactions.add(tx)
                        }
                    } else if (row[0] == "SavingsGoal") {
                        if (row.size >= 6) {
                            val name = row[1]
                            val targetAmount = row[2].toDoubleOrNull() ?: 0.0
                            val currentSaved = row[3].toDoubleOrNull() ?: 0.0
                            val targetDate = row[4].toLongOrNull()
                            val notes = row[5]
                            val icon = row.getOrNull(6) ?: "Star"
                            val color = row.getOrNull(7) ?: "#FF4F7A5B"

                            val goal = SavingsGoal(
                                id = ((System.currentTimeMillis() % 1000000000L) + (1..1000).random()).toInt(),
                                name = name,
                                targetAmount = targetAmount,
                                currentSavedAmount = currentSaved,
                                targetDate = if (targetDate == 0L) null else targetDate,
                                notes = notes.ifBlank { null },
                                iconName = icon,
                                colorHex = color
                            )
                            parsedGoals.add(goal)
                        }
                    }
                }
            } else {
                val headers = parseCsvLine(firstLine).map { it.trim().lowercase() }
                var dateIdx = headers.indexOfFirst { it.contains("date") || it.contains("time") }
                var amountIdx = headers.indexOfFirst { it.contains("amount") || it.contains("value") || it.contains("sum") }
                var noteIdx = headers.indexOfFirst { it.contains("note") || it.contains("desc") || it.contains("memo") || it.contains("particular") }
                var categoryIdx = headers.indexOfFirst { it.contains("cat") || it.contains("tag") || it.contains("type") }

                if (dateIdx == -1) dateIdx = 0
                if (amountIdx == -1) amountIdx = if (headers.size > 1) 1 else 0
                if (noteIdx == -1) noteIdx = if (headers.size > 2) 2 else 0
                if (categoryIdx == -1) categoryIdx = if (headers.size > 3) 3 else -1

                for (idx in 1 until lines.size) {
                    val line = lines[idx]
                    if (line.trim().isEmpty()) continue
                    val row = parseCsvLine(line)
                    if (row.size <= amountIdx) continue

                    val amountStr = row[amountIdx].replace("₹", "").replace("$", "").replace(",", "").replace("+", "").trim()
                    val amount = amountStr.toDoubleOrNull() ?: 0.0
                    val note = if (noteIdx < row.size && noteIdx >= 0) row[noteIdx] else ""
                    val category = if (categoryIdx < row.size && categoryIdx >= 0) row[categoryIdx].ifBlank { "Imported" } else "Imported"
                    val dateStr = if (dateIdx < row.size && dateIdx >= 0) row[dateIdx] else ""

                    val formatsToTry = listOf(
                        SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.ENGLISH),
                        SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH),
                        SimpleDateFormat("dd-MM-yyyy", Locale.ENGLISH),
                        SimpleDateFormat("dd/MM/yyyy", Locale.ENGLISH),
                        SimpleDateFormat("MM/dd/yyyy", Locale.ENGLISH),
                        SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH)
                    )
                    var parsedTime = System.currentTimeMillis()
                    for (fmt in formatsToTry) {
                        try {
                            val parsedDate = fmt.parse(dateStr)
                            if (parsedDate != null) {
                                parsedTime = parsedDate.time
                                break
                            }
                        } catch (e: Exception) {}
                    }

                    val tx = Transaction(
                        id = ((System.currentTimeMillis() % 1000000000L) + (1..1000).random()).toInt(),
                        amount = amount,
                        category = category,
                        note = note,
                        timestamp = parsedTime,
                        paymentMode = "UPI"
                    )
                    parsedTransactions.add(tx)
                }
            }

            if (parsedTransactions.isEmpty() && parsedGoals.isEmpty()) {
                _backupStatus.value = "No valid transactions or goals found in CSV."
                return false
            }

            kotlinx.coroutines.runBlocking(kotlinx.coroutines.Dispatchers.IO) {
                if (isCustomFormat) {
                    val txsToDelete = allTransactions.value.toList()
                    val goalsToDelete = allSavingsGoals.value.toList()
                    for (tx in txsToDelete) repository.deleteTransaction(tx)
                    for (g in goalsToDelete) repository.deleteSavingsGoal(g)
                }

                for (tx in parsedTransactions) {
                    repository.insertTransaction(tx)
                    uploadTransactionToCloud(tx)
                }
                for (g in parsedGoals) {
                    repository.insertSavingsGoal(g)
                    uploadSavingsGoalToCloud(g)
                }
                try {
                    SolioWidgetProvider.triggerUpdate(application)
                } catch (e: Exception) { e.printStackTrace() }
            }
            _backupStatus.value = "CSV Imported successfully: ${parsedTransactions.size} transactions, ${parsedGoals.size} savings goals."
            return true
        } catch (e: Exception) {
            e.printStackTrace()
            _backupStatus.value = "CSV Import failed: ${e.localizedMessage}"
            return false
        }
    }

    fun quickAddTransaction(amount: Double, category: String, note: String, paymentMode: String, isIncome: Boolean) {
        val finalAmount = if (isIncome) amount else -amount
        val hasLoc = _locationEnabled.value
        val lat = if (hasLoc) 12.9716 + (Math.random() - 0.5) * 0.02 else null
        val lng = if (hasLoc) 77.5946 + (Math.random() - 0.5) * 0.02 else null

        viewModelScope.launch {
            repository.insertTransaction(
                Transaction(
                    amount = finalAmount,
                    category = category,
                    note = note.ifEmpty { category },
                    timestamp = System.currentTimeMillis(),
                    paymentMode = paymentMode,
                    isSplit = false,
                    splitTotalAmount = amount,
                    splitPeopleCount = 1,
                    splitYourShare = amount,
                    splitRemainingShare = 0.0,
                    splitWith = "",
                    splitStatus = "Paid",
                    latitude = lat,
                    longitude = lng
                )
            )
            SolioWidgetProvider.triggerUpdate(application)
        }
    }

    private val _geminiInsightState = MutableStateFlow<GeminiInsightState>(GeminiInsightState.Initial)
    val geminiInsightState: StateFlow<GeminiInsightState> = _geminiInsightState.asStateFlow()

    fun generateGeminiSpendingInsight() {
        _geminiInsightState.value = GeminiInsightState.Loading
        viewModelScope.launch {
            val transactions = allTransactions.value
            val list = mutableListOf<String>()
            val monthFormat = SimpleDateFormat("MMM", Locale.US)
            for (i in 5 downTo 0) {
                val cal = Calendar.getInstance().apply {
                    add(Calendar.MONTH, -i)
                }
                val year = cal.get(Calendar.YEAR)
                val month = cal.get(Calendar.MONTH)
                val monthLabel = monthFormat.format(cal.time)

                val monthlySum = transactions.filter { trans ->
                    val transCal = Calendar.getInstance().apply { timeInMillis = trans.timestamp }
                    transCal.get(Calendar.YEAR) == year && transCal.get(Calendar.MONTH) == month && trans.amount < 0
                }.sumOf { -it.amount }

                list.add("$monthLabel: ₹$monthlySum")
            }

            val dataStr = list.joinToString("\n")
            val prompt = """
                You are a helpful and expert personal finance advisor. 
                Below is the month-over-month spending trend data for the user's last 6 months:
                $dataStr
                
                Please analyze these spending trends.
                Identify if there is an upward or downward trend, suggest realistic saving opportunities based on this spend trajectory, and output exactly 3 bullet points of concise, encouraging, and highly actionable advice. Keep the response clean and short (under 120 words).
            """.trimIndent()

            val result = com.example.ai.GeminiService.getSpendingInsight(prompt)
            if (result.startsWith("Error:") || result.startsWith("API key not configured")) {
                _geminiInsightState.value = GeminiInsightState.Error(result)
            } else {
                _geminiInsightState.value = GeminiInsightState.Success(result)
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        try {
            authStateListener?.let { auth.removeAuthStateListener(it) }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        stopRealtimeSync()
    }
}

sealed class GeminiInsightState {
    object Initial : GeminiInsightState()
    object Loading : GeminiInsightState()
    data class Success(val insight: String) : GeminiInsightState()
    data class Error(val message: String) : GeminiInsightState()
}


class MainViewModelFactory(
    private val repository: TransactionRepository,
    private val application: Application
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(MainViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return MainViewModel(repository, application) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
