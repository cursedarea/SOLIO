package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.data.SavingsGoal
import com.example.data.Transaction
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.*

object TextExporter {

    fun generateAndShareTxt(
        context: Context,
        transactions: List<Transaction>,
        savingsGoals: List<SavingsGoal>
    ) {
        try {
            val sb = StringBuilder()
            val dateFormat = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.ENGLISH)
            val currentDateStr = dateFormat.format(Date())

            sb.append("==================================================\n")
            sb.append("SOLIO FINANCIAL STATEMENT & BACKUP DOCUMENT\n")
            sb.append("==================================================\n")
            sb.append("Generated on: $currentDateStr\n")
            sb.append("Total Transactions: ${transactions.size}\n")
            sb.append("Total Savings Goals: ${savingsGoals.size}\n\n")

            // Summary metrics
            val totalBalance = transactions.sumOf { it.amount }
            val totalIncome = transactions.filter { it.amount > 0 }.sumOf { it.amount }
            val totalExpense = transactions.filter { it.amount < 0 }.sumOf { -it.amount }
            
            sb.append("--------------------------------------------------\n")
            sb.append("FINANCIAL SUMMARY:\n")
            sb.append("--------------------------------------------------\n")
            sb.append("Total Balance : ₹${String.format(Locale.ENGLISH, "%.2f", totalBalance)}\n")
            sb.append("Total Income  : ₹${String.format(Locale.ENGLISH, "%.2f", totalIncome)}\n")
            sb.append("Total Expense : ₹${String.format(Locale.ENGLISH, "%.2f", totalExpense)}\n\n")

            sb.append("--------------------------------------------------\n")
            sb.append("TRANSACTIONS LIST:\n")
            sb.append("--------------------------------------------------\n")
            sb.append("Format: [Date] | Category | Note | PaymentMode | Amount\n")
            sb.append("--------------------------------------------------\n")
            
            val rowDateFormat = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH)
            for (tx in transactions) {
                val dateStr = rowDateFormat.format(Date(tx.timestamp))
                val cat = tx.category.padEnd(12)
                val note = (if (tx.note.isBlank()) "—" else tx.note).padEnd(25)
                val mode = tx.paymentMode.padEnd(10)
                val prefix = if (tx.amount > 0) "+" else ""
                val amt = "$prefix₹${String.format(Locale.ENGLISH, "%.2f", tx.amount)}"
                sb.append("[$dateStr] | $cat | $note | $mode | $amt\n")
            }
            sb.append("\n")

            if (savingsGoals.isNotEmpty()) {
                sb.append("--------------------------------------------------\n")
                sb.append("SAVINGS GOALS:\n")
                sb.append("--------------------------------------------------\n")
                sb.append("Format: Goal Name | Target | Saved | Target Date | Notes\n")
                sb.append("--------------------------------------------------\n")
                for (g in savingsGoals) {
                    val targetDateStr = if (g.targetDate != null && g.targetDate!! > 0) {
                        rowDateFormat.format(Date(g.targetDate!!))
                    } else {
                        "No Limit"
                    }
                    val name = g.name.padEnd(20)
                    val targetAmt = "₹${String.format(Locale.ENGLISH, "%.2f", g.targetAmount)}".padEnd(12)
                    val savedAmt = "₹${String.format(Locale.ENGLISH, "%.2f", g.currentSavedAmount)}".padEnd(12)
                    val notes = if (g.notes.isNullOrBlank()) "—" else g.notes
                    sb.append("$name | $targetAmt | $savedAmt | $targetDateStr | $notes\n")
                }
                sb.append("\n")
            }

            // Create JSON Backup payload
            val backupObj = JSONObject()
            backupObj.put("version", 3)
            backupObj.put("backupDate", System.currentTimeMillis())

            val txArray = JSONArray()
            for (tx in transactions) {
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
            for (g in savingsGoals) {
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

            val jsonStr = backupObj.toString()
            val base64Encoded = android.util.Base64.encodeToString(jsonStr.toByteArray(Charsets.UTF_8), android.util.Base64.NO_WRAP)

            sb.append("\n//SOLIO_TXT_BACKUP_START//\n")
            sb.append(base64Encoded)
            sb.append("\n//SOLIO_TXT_BACKUP_END//\n")

            // Write to file
            val reportsDir = File(context.cacheDir, "reports")
            if (!reportsDir.exists()) reportsDir.mkdirs()
            val txtFile = File(reportsDir, "Solio_Financial_Report.txt")
            val outputStream = FileOutputStream(txtFile)
            outputStream.write(sb.toString().toByteArray(Charsets.UTF_8))
            outputStream.flush()
            outputStream.close()

            // Share text document via FileProvider
            val txtUri = FileProvider.getUriForFile(context, "com.example.fileprovider", txtFile)
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_STREAM, txtUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                putExtra(Intent.EXTRA_SUBJECT, "Solio Financial Statement & Backup")
                putExtra(Intent.EXTRA_TEXT, "Hello, please find attached my Solio Financial Statement and Backup Document.")
            }
            context.startActivity(Intent.createChooser(shareIntent, "Share Financial Statement TXT"))

        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(context, "Error exporting text report: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    fun extractJsonFromTxt(context: Context, uri: android.net.Uri): String? {
        try {
            val inputStream = context.contentResolver.openInputStream(uri) ?: return null
            val bytes = inputStream.readBytes()
            inputStream.close()

            val contentString = String(bytes, Charsets.UTF_8)
            val startMarker = "//SOLIO_TXT_BACKUP_START//"
            val endMarker = "//SOLIO_TXT_BACKUP_END//"

            val startIndex = contentString.indexOf(startMarker)
            val endIndex = contentString.indexOf(endMarker, if (startIndex != -1) startIndex + startMarker.length else 0)

            if (startIndex != -1 && endIndex != -1 && endIndex > startIndex) {
                val base64StartIndex = startIndex + startMarker.length
                val base64Data = contentString.substring(base64StartIndex, endIndex)

                val cleanedBase64 = base64Data.filter {
                    it in 'A'..'Z' || it in 'a'..'z' || it in '0'..'9' || it == '+' || it == '/' || it == '=' || it == '\n' || it == '\r'
                }.replace("\n", "").replace("\r", "")

                try {
                    val decodedBytes = android.util.Base64.decode(cleanedBase64, android.util.Base64.DEFAULT)
                    val decodedStr = String(decodedBytes, Charsets.UTF_8)
                    if (decodedStr.trim().startsWith("{") && decodedStr.contains("transactions")) {
                        return decodedStr
                    }
                } catch (ex: Exception) {
                    ex.printStackTrace()
                }
            }

            // Pattern parsing fallback: Reconstruct backup from text line formatting
            return reconstructBackupFromPlainText(contentString)
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return null
    }

    private fun reconstructBackupFromPlainText(content: String): String? {
        try {
            val lines = content.lines()
            val parsedTxs = mutableListOf<Transaction>()
            // Find [Date] | Category | Note | PaymentMode | Amount pattern
            // Regex to match e.g. [02 Jul 2026] | Food         | Lunch with team           | UPI        | -₹250.00
            val dateRegex = """\[(\d{1,2}\s+(?:Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec)\s+\d{4})\]""".toRegex(RegexOption.IGNORE_CASE)
            
            for (line in lines) {
                if (line.contains("|")) {
                    val parts = line.split("|")
                    if (parts.size >= 5) {
                        val datePart = parts[0].trim()
                        val match = dateRegex.find(datePart)
                        if (match != null) {
                            val dateStr = match.groupValues[1]
                            val category = parts[1].trim()
                            val note = parts[2].trim()
                            val paymentMode = parts[3].trim()
                            val amountStrRaw = parts[4].trim()

                            val cleanAmtStr = amountStrRaw.replace("₹", "").replace("$", "").replace(",", "").replace("+", "").replace("-", "").trim()
                            val isAmount = cleanAmtStr.toDoubleOrNull() != null
                            val validPaymentModes = listOf("UPI", "Cash", "Card", "NetBanking")
                            val isPayment = paymentMode in validPaymentModes

                            if (isAmount && isPayment) {
                                val isNegative = amountStrRaw.contains("-")
                                val rawNum = cleanAmtStr.toDoubleOrNull() ?: 0.0
                                val amountVal = if (isNegative) -rawNum else rawNum

                                val rowDateFormat = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH)
                                val timestamp = try {
                                    rowDateFormat.parse(dateStr)?.time ?: System.currentTimeMillis()
                                } catch (e: Exception) {
                                    System.currentTimeMillis()
                                }

                                val id = (UUID.randomUUID().mostSignificantBits and Long.MAX_VALUE).toInt()

                                parsedTxs.add(
                                    Transaction(
                                        id = id,
                                        amount = amountVal,
                                        category = category,
                                        note = if (note == "—" || note == "-") "" else note,
                                        timestamp = timestamp,
                                        paymentMode = paymentMode
                                    )
                                )
                            }
                        }
                    }
                }
            }

            if (parsedTxs.isNotEmpty()) {
                val backupObj = JSONObject()
                backupObj.put("version", 3)
                backupObj.put("backupDate", System.currentTimeMillis())

                val txArray = JSONArray()
                for (tx in parsedTxs) {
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
                backupObj.put("savingsGoals", JSONArray())
                return backupObj.toString()
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return null
    }
}
