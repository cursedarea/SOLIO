package com.example.data

import kotlinx.coroutines.flow.Flow

class TransactionRepository(private val transactionDao: TransactionDao) {
    val allTransactions: Flow<List<Transaction>> = transactionDao.getAllTransactions()
    val budgetSetting: Flow<BudgetSetting?> = transactionDao.getBudgetSetting()
    val allSavingsGoals: Flow<List<SavingsGoal>> = transactionDao.getAllSavingsGoals()
    val allRecurringTransactions: Flow<List<RecurringTransaction>> = transactionDao.getAllRecurringTransactions()

    suspend fun insertTransaction(transaction: Transaction) {
        transactionDao.insertTransaction(transaction)
    }

    suspend fun insertRecurringTransaction(recurring: RecurringTransaction) {
        transactionDao.insertRecurringTransaction(recurring)
    }

    suspend fun deleteRecurringTransaction(recurring: RecurringTransaction) {
        transactionDao.deleteRecurringTransaction(recurring)
    }

    suspend fun deleteRecurringTransactionById(id: Int) {
        transactionDao.deleteRecurringTransactionById(id)
    }

    suspend fun deleteTransaction(transaction: Transaction) {
        transactionDao.deleteTransaction(transaction)
    }

    suspend fun deleteTransactionById(id: Int) {
        transactionDao.deleteTransactionById(id)
    }

    suspend fun saveBudgetSetting(limit: Double) {
        transactionDao.insertBudgetSetting(BudgetSetting(monthlyLimit = limit))
    }

    suspend fun insertSavingsGoal(goal: SavingsGoal) {
        transactionDao.insertSavingsGoal(goal)
    }

    suspend fun deleteSavingsGoal(goal: SavingsGoal) {
        transactionDao.deleteSavingsGoal(goal)
    }

    suspend fun deleteSavingsGoalById(id: Int) {
        transactionDao.deleteSavingsGoalById(id)
    }
}
