package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.graphics.*
import android.graphics.pdf.PdfDocument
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

object PdfExporter {

    // Helper to calculate total width of custom letter-spaced text
    private fun getSpacedTextWidth(text: String, paint: Paint, spacing: Float): Float {
        if (text.isEmpty()) return 0f
        var totalWidth = 0f
        for (i in text.indices) {
            totalWidth += paint.measureText(text[i].toString())
        }
        totalWidth += spacing * (text.length - 1)
        return totalWidth
    }

    // Helper to draw custom letter-spaced text
    private fun drawSpacedText(canvas: Canvas, text: String, x: Float, y: Float, paint: Paint, spacing: Float) {
        var currentX = x
        for (i in text.indices) {
            val charStr = text[i].toString()
            canvas.drawText(charStr, currentX, y, paint)
            currentX += paint.measureText(charStr) + spacing
        }
    }

    // Helper to draw centered letter-spaced text
    private fun drawCenteredSpacedText(canvas: Canvas, text: String, centerX: Float, y: Float, paint: Paint, spacing: Float) {
        val width = getSpacedTextWidth(text, paint, spacing)
        drawSpacedText(canvas, text, centerX - width / 2f, y, paint, spacing)
    }

    // Draws the elegant Solio brand 4-point sparkle star
    private fun drawSparkleStar(canvas: Canvas, centerX: Float, centerY: Float, radius: Float, colorHex: String = "#FFC2A878") {
        val path = Path().apply {
            moveTo(centerX, centerY - radius)
            quadTo(centerX, centerY, centerX + radius, centerY)
            quadTo(centerX, centerY, centerX, centerY + radius)
            quadTo(centerX, centerY, centerX - radius, centerY)
            quadTo(centerX, centerY, centerX, centerY - radius)
            close()
        }
        val paint = Paint().apply {
            color = Color.parseColor(colorHex)
            style = Paint.Style.FILL
            isAntiAlias = true
        }
        canvas.drawPath(path, paint)
    }

    // Draws the brand logo block mimicking the uploaded image
    private fun drawBrandLogoHeader(canvas: Canvas, width: Float, yStart: Float): Float {
        val headerHeight = 115f
        
        // Warm light cream paper-like background banner
        val bgPaint = Paint().apply {
            color = Color.parseColor("#FFF5F1EA") // Sandstone Warm Cream
            style = Paint.Style.FILL
        }
        val borderPaint = Paint().apply {
            color = Color.parseColor("#FFE3DDD5") // Sandstone light border
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
        canvas.drawRect(0f, yStart, width, yStart + headerHeight, bgPaint)
        canvas.drawLine(0f, yStart + headerHeight, width, yStart + headerHeight, borderPaint)

        // Draw "SOLIO" centered with exquisite letter-spacing
        val titlePaint = Paint().apply {
            color = Color.parseColor("#FF1A231C") // Elegant deep charcoal black
            textSize = 24f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            isAntiAlias = true
        }
        drawCenteredSpacedText(canvas, "SOLIO", width / 2f, yStart + 42f, titlePaint, 10f)

        // Draw "/noun/" phonetic definition centered
        val nounPaint = Paint().apply {
            color = Color.parseColor("#FF6E6A66") // Sandstone soft gold-charcoal
            textSize = 9.5f
            typeface = Typeface.create(Typeface.SERIF, Typeface.ITALIC)
            isAntiAlias = true
        }
        canvas.drawText("/noun/", width / 2f - nounPaint.measureText("/noun/") / 2f, yStart + 62f, nounPaint)

        // Draw definition text centered
        val defPaint = Paint().apply {
            color = Color.parseColor("#FF6E6A66")
            textSize = 8.5f
            typeface = Typeface.create(Typeface.SERIF, Typeface.ITALIC)
            isAntiAlias = true
        }
        val defText = "complete independence and single-minded focus."
        canvas.drawText(defText, width / 2f - defPaint.measureText(defText) / 2f, yStart + 78f, defPaint)

        // Draw a tiny gold sparkle in the bottom-right of the logo block
        drawSparkleStar(canvas, width - 40f, yStart + headerHeight - 25f, 6f, "#FFC2A878")

        return yStart + headerHeight
    }

    fun generateAndSharePdf(
        context: Context, 
        transactions: List<Transaction>, 
        budgetLimit: Double,
        savingsGoals: List<SavingsGoal>
    ) {
        if (transactions.isEmpty()) {
            Toast.makeText(context, "No transactions to export!", Toast.LENGTH_SHORT).show()
            return
        }

        try {
            val pdfDocument = PdfDocument()
            val pageWidth = 595
            val pageHeight = 842
            val sdf = SimpleDateFormat("dd MMMM yyyy, hh:mm a", Locale.ENGLISH)
            val dateStr = sdf.format(Date())

            // ==================== PAGE 1: EXECUTIVE SUMMARY ====================
            val pageInfo1 = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
            val page1 = pdfDocument.startPage(pageInfo1)
            val canvas1 = page1.canvas

            val textPaint = Paint().apply {
                isAntiAlias = true
                color = Color.BLACK
            }

            // Draw Brand Logo Header (mimicking uploaded image)
            val headerBottomY = drawBrandLogoHeader(canvas1, pageWidth.toFloat(), 0f)

            // Document Title tag and date info just below header
            var currentY = headerBottomY + 22f
            textPaint.apply {
                color = Color.parseColor("#FFC2A878") // Brand Accent Gold
                textSize = 9f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            canvas1.drawText("FINANCIAL STATEMENT & EXECUTIVE SCORECARD", 24f, currentY, textPaint)

            textPaint.apply {
                color = Color.parseColor("#FF6E6A66")
                textSize = 8.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            }
            val dateLabel = "Report Generated: $dateStr"
            canvas1.drawText(dateLabel, pageWidth - 24f - textPaint.measureText(dateLabel), currentY, textPaint)

            // Summary Grid (Total Income, Total Expense, Net Savings)
            val totalIncome = transactions.filter { it.amount > 0 }.sumOf { it.amount }
            val totalExpense = transactions.filter { it.amount < 0 }.sumOf { -it.amount }
            val netSavings = totalIncome - totalExpense

            val boxWidth = (pageWidth - 48 - 16) / 3f // left margin 24, right 24, gap 8
            val boxHeight = 65f
            val boxY = currentY + 16f

            val boxPaint = Paint().apply {
                color = Color.parseColor("#FFF9F8F6") // very soft luxury warm surface
                style = Paint.Style.FILL
            }
            val borderPaint = Paint().apply {
                color = Color.parseColor("#FFEBE7DF")
                style = Paint.Style.STROKE
                strokeWidth = 1f
            }

            // Box 1: INCOME
            var rect = RectF(24f, boxY, 24f + boxWidth, boxY + boxHeight)
            canvas1.drawRoundRect(rect, 10f, 10f, boxPaint)
            canvas1.drawRoundRect(rect, 10f, 10f, borderPaint)
            
            // Box 2: EXPENSES
            rect = RectF(24f + boxWidth + 8f, boxY, 24f + 2 * boxWidth + 8f, boxY + boxHeight)
            canvas1.drawRoundRect(rect, 10f, 10f, boxPaint)
            canvas1.drawRoundRect(rect, 10f, 10f, borderPaint)

            // Box 3: NET SAVINGS
            rect = RectF(24f + 2 * boxWidth + 16f, boxY, 24f + 3 * boxWidth + 16f, boxY + boxHeight)
            canvas1.drawRoundRect(rect, 10f, 10f, boxPaint)
            canvas1.drawRoundRect(rect, 10f, 10f, borderPaint)

            // Label text settings
            textPaint.apply {
                textSize = 8f
                color = Color.parseColor("#FF6E6A66")
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            canvas1.drawText("TOTAL INCOME", 34f, boxY + 22f, textPaint)
            canvas1.drawText("TOTAL EXPENSES", 24f + boxWidth + 18f, boxY + 22f, textPaint)
            canvas1.drawText("NET SAVINGS", 24f + 2 * boxWidth + 26f, boxY + 22f, textPaint)

            // Values
            textPaint.apply {
                textSize = 12f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            textPaint.color = Color.parseColor("#FF4F7A5B") // Sandstone green
            canvas1.drawText("₹${String.format(Locale("en", "IN"), "%,.1f", totalIncome)}", 34f, boxY + 45f, textPaint)
            textPaint.color = Color.parseColor("#FFC76A5A") // Sandstone red
            canvas1.drawText("₹${String.format(Locale("en", "IN"), "%,.1f", totalExpense)}", 24f + boxWidth + 18f, boxY + 45f, textPaint)
            textPaint.color = if (netSavings >= 0) Color.parseColor("#FF4F7A5B") else Color.parseColor("#FFC76A5A")
            canvas1.drawText("₹${String.format(Locale("en", "IN"), "%,.1f", netSavings)}", 24f + 2 * boxWidth + 26f, boxY + 45f, textPaint)

            // Category Expense Distribution (Bar Chart Section)
            currentY = boxY + boxHeight + 32f
            textPaint.apply {
                textSize = 10.5f
                color = Color.parseColor("#FF1A231C")
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            canvas1.drawText("EXPENSE DISTRIBUTION BY CATEGORY", 24f, currentY, textPaint)
            
            val divPaint = Paint().apply {
                color = Color.parseColor("#FFE3DDD5")
                strokeWidth = 1f
            }
            canvas1.drawLine(24f, currentY + 6f, pageWidth - 24f, currentY + 6f, divPaint)

            currentY += 18f
            val expensesByCategory = transactions.filter { it.amount < 0 }
                .groupBy { it.category }
                .mapValues { entry -> entry.value.sumOf { -it.amount } }
                .toList()
                .sortedByDescending { it.second }

            if (expensesByCategory.isEmpty()) {
                textPaint.apply {
                    textSize = 9.5f
                    color = Color.GRAY
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.ITALIC)
                }
                canvas1.drawText("No expenses recorded to map distribution.", 24f, currentY + 15f, textPaint)
                currentY += 35f
            } else {
                val maxExpense = expensesByCategory.maxOf { it.second }.toFloat()
                expensesByCategory.take(5).forEach { (category, amt) ->
                    currentY += 8f
                    textPaint.apply {
                        textSize = 8.5f
                        color = Color.parseColor("#FF1A231C")
                        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    }
                    canvas1.drawText(category.uppercase(Locale.ENGLISH), 24f, currentY + 11f, textPaint)

                    // Draw Bar background
                    val bgBarRect = RectF(120f, currentY, pageWidth - 100f, currentY + 12f)
                    val bgPaint = Paint().apply { color = Color.parseColor("#FFF5F1EA") }
                    canvas1.drawRoundRect(bgBarRect, 6f, 6f, bgPaint)

                    // Draw Bar
                    val barPercent = if (maxExpense > 0f) amt.toFloat() / maxExpense else 0f
                    val actualBarWidth = (pageWidth - 220f) * barPercent
                    val barRect = RectF(120f, currentY, 120f + actualBarWidth, currentY + 12f)
                    val barPaint = Paint().apply { color = Color.parseColor("#FFC2A878") }
                    canvas1.drawRoundRect(barRect, 6f, 6f, barPaint)

                    // Draw Amount
                    textPaint.apply {
                        textSize = 8.5f
                        color = Color.parseColor("#FF1A231C")
                        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    }
                    val amtStr = "₹${String.format(Locale("en", "IN"), "%,.0f", amt)}"
                    canvas1.drawText(amtStr, pageWidth - 24f - textPaint.measureText(amtStr), currentY + 10f, textPaint)
                    currentY += 18f
                }
            }

            // SAVINGS GOALS STATUS & ACHIEVEMENTS SECTION
            currentY += 24f
            textPaint.apply {
                textSize = 10.5f
                color = Color.parseColor("#FF1A231C")
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            canvas1.drawText("SAVINGS GOALS STATUS & ACHIEVEMENTS", 24f, currentY, textPaint)

            canvas1.drawLine(24f, currentY + 6f, pageWidth - 24f, currentY + 6f, divPaint)

            currentY += 18f

            if (savingsGoals.isEmpty()) {
                val emptyPaint = Paint().apply {
                    color = Color.parseColor("#FFF5F1EA")
                    style = Paint.Style.FILL
                }
                val emptyRect = RectF(24f, currentY, pageWidth - 24f, currentY + 65f)
                canvas1.drawRoundRect(emptyRect, 12f, 12f, emptyPaint)
                canvas1.drawRoundRect(emptyRect, 12f, 12f, borderPaint)

                textPaint.apply {
                    textSize = 9.5f
                    color = Color.parseColor("#FF6E6A66")
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
                }
                canvas1.drawText("No active savings goals configured.", 40f, currentY + 28f, textPaint)
                canvas1.drawText("Create your goals in the Solio App to track progress and milestones here dynamically.", 40f, currentY + 44f, textPaint)
            } else {
                val targetDateFormat = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH)
                
                savingsGoals.take(6).forEach { goal ->
                    // Row Layout:
                    // Left (X=24f to 160f): Name
                    // Middle-Left (X=170f to 230f): Status badge (FINISHED, ON WAY, PENDING)
                    // Middle (X=240f to 330f): Target Completion Date
                    // Middle-Right (X=345f to 485f): Progress bar
                    // Right (X=495f to pageWidth-24): Progress % text

                    val rowY = currentY

                    // Draw Name
                    textPaint.apply {
                        textSize = 9f
                        color = Color.parseColor("#FF1A231C")
                        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    }
                    val nameVal = if (goal.name.length > 22) goal.name.substring(0, 20) + "..." else goal.name
                    canvas1.drawText(nameVal, 24f, rowY + 11f, textPaint)

                    // Determine Status Badge values
                    val statusText: String
                    val badgeBgColor: Int
                    val badgeTextColor: Int
                    when {
                        goal.currentSavedAmount >= goal.targetAmount -> {
                            statusText = "FINISHED"
                            badgeBgColor = Color.parseColor("#FFEAF6EB") // soft green background
                            badgeTextColor = Color.parseColor("#FF4F7A5B") // Sandstone success green
                        }
                        goal.currentSavedAmount > 0.0 -> {
                            statusText = "ON WAY"
                            badgeBgColor = Color.parseColor("#FFFDF5E6") // soft gold background
                            badgeTextColor = Color.parseColor("#FFC2A878") // Sandstone accent gold
                        }
                        else -> {
                            statusText = "PENDING"
                            badgeBgColor = Color.parseColor("#FFF5F1EA") // warm light gray/cream
                            badgeTextColor = Color.parseColor("#FF6E6A66") // Sandstone secondary
                        }
                    }

                    // Draw Status Badge Rounded Box
                    val badgeRect = RectF(160f, rowY, 215f, rowY + 14f)
                    val badgePaint = Paint().apply {
                        color = badgeBgColor
                        style = Paint.Style.FILL
                    }
                    canvas1.drawRoundRect(badgeRect, 4f, 4f, badgePaint)

                    textPaint.apply {
                        textSize = 7.5f
                        color = badgeTextColor
                        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                        textAlign = Paint.Align.CENTER
                    }
                    canvas1.drawText(statusText, 187.5f, rowY + 10.5f, textPaint)
                    textPaint.textAlign = Paint.Align.LEFT // Restore left align

                    // Draw Target Date
                    textPaint.apply {
                        textSize = 8.5f
                        color = Color.parseColor("#FF6E6A66")
                        typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
                    }
                    val targetDateStr = if (goal.targetDate != null) {
                        targetDateFormat.format(Date(goal.targetDate))
                    } else {
                        "No Target Date"
                    }
                    canvas1.drawText(targetDateStr, 230f, rowY + 11f, textPaint)

                    // Draw Progress Bar
                    val bgBarRect = RectF(345f, rowY + 4f, 485f, rowY + 10f)
                    val bgBarPaint = Paint().apply { color = Color.parseColor("#FFF5F1EA") }
                    canvas1.drawRoundRect(bgBarRect, 3f, 3f, bgBarPaint)

                    val goalProgress = if (goal.targetAmount > 0.0) {
                        (goal.currentSavedAmount / goal.targetAmount).coerceIn(0.0, 1.0)
                    } else {
                        0.0
                    }
                    val progressBarWidth = 140f * goalProgress.toFloat()
                    if (progressBarWidth > 0) {
                        val prgBarRect = RectF(345f, rowY + 4f, 345f + progressBarWidth, rowY + 10f)
                        val prgBarPaint = Paint().apply {
                            color = Color.parseColor(goal.colorHex) // Custom goal theme color
                        }
                        canvas1.drawRoundRect(prgBarRect, 3f, 3f, prgBarPaint)
                    }

                    // Draw Amount & % Text
                    val goalPercent = (goalProgress * 100).toInt()
                    textPaint.apply {
                        textSize = 8.5f
                        color = Color.parseColor("#FF1A231C")
                        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    }
                    val progressStr = "₹${String.format(Locale("en", "IN"), "%,.0f", goal.currentSavedAmount)} (${goalPercent}%)"
                    canvas1.drawText(progressStr, 495f, rowY + 11f, textPaint)

                    // Row Divider Line
                    val rowDivPaint = Paint().apply {
                        color = Color.parseColor("#FFF5F1EA")
                        strokeWidth = 0.5f
                    }
                    canvas1.drawLine(24f, rowY + 22f, pageWidth - 24f, rowY + 22f, rowDivPaint)

                    currentY += 26f
                }
            }

            // Page 1 Footer
            val footerPaint = Paint().apply {
                color = Color.parseColor("#FF6E6A66")
                textSize = 8f
                isAntiAlias = true
            }
            val footerText1 = "Page 1 of 2  •  Solio Executive Summary  •  Built on Complete Independence"
            canvas1.drawText(footerText1, pageWidth/2f - footerPaint.measureText(footerText1)/2f, pageHeight - 20f, footerPaint)

            pdfDocument.finishPage(page1)


            // ==================== PAGE 2: TRANSACTION JOURNAL LEDGER ====================
            val pageInfo2 = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 2).create()
            val page2 = pdfDocument.startPage(pageInfo2)
            val canvas2 = page2.canvas

            // Page 2 Header (Matching light cream Sandstone theme)
            val bgPaint2 = Paint().apply {
                color = Color.parseColor("#FFF5F1EA")
                style = Paint.Style.FILL
            }
            canvas2.drawRect(0f, 0f, pageWidth.toFloat(), 48f, bgPaint2)
            canvas2.drawLine(0f, 48f, pageWidth.toFloat(), 48f, divPaint)

            // Draw Solio Logo & Sparkle in Page 2 Header (Smaller version)
            drawSparkleStar(canvas2, centerX = 35f, centerY = 24f, radius = 6f, "#FFC2A878")
            
            textPaint.apply {
                color = Color.parseColor("#FF1A231C")
                textSize = 14f
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
                isAntiAlias = true
            }
            canvas2.drawText("SOLIO", 48f, 30f, textPaint)

            // Ledger Title right-aligned in header
            textPaint.apply {
                color = Color.parseColor("#FF6E6A66")
                textSize = 9f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val ledgerTitle = "TRANSACTION JOURNAL LEDGER"
            canvas2.drawText(ledgerTitle, pageWidth - 24f - textPaint.measureText(ledgerTitle), 29f, textPaint)

            // Table setup starting at currentY = 70f
            currentY = 70f

            // Column Coordinate Alignment
            val colDateX = 24f
            val colCatX = 110f
            val colNoteX = 220f
            val colModeX = 400f
            val colAmtX = pageWidth - 24f

            // Table Header Row Background
            val tableHeaderPaint = Paint().apply {
                color = Color.parseColor("#FFF0ECE3") // darker warm cream accent
            }
            canvas2.drawRect(24f, currentY, pageWidth - 24f, currentY + 22f, tableHeaderPaint)

            textPaint.apply {
                textSize = 8.5f
                color = Color.parseColor("#FF1A231C")
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            canvas2.drawText("DATE", colDateX + 6f, currentY + 14f, textPaint)
            canvas2.drawText("CATEGORY", colCatX, currentY + 14f, textPaint)
            canvas2.drawText("NOTE/DESCRIPTION", colNoteX, currentY + 14f, textPaint)
            canvas2.drawText("MODE", colModeX, currentY + 14f, textPaint)
            val headerAmtStr = "AMOUNT"
            canvas2.drawText(headerAmtStr, colAmtX - textPaint.measureText(headerAmtStr), currentY + 14f, textPaint)

            currentY += 22f

            // Render Transaction Ledger Rows
            val rowDateFormat = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH)
            val sortedTxs = transactions.sortedByDescending { it.timestamp }

            var rowsDrawn = 0
            val maxRowsOnPage2 = 32
            
            for (tx in sortedTxs) {
                if (rowsDrawn >= maxRowsOnPage2) break

                // Draw Row Alternating colors
                if (rowsDrawn % 2 == 1) {
                    val altPaint = Paint().apply { color = Color.parseColor("#FFFDFDFB") }
                    canvas2.drawRect(24f, currentY, pageWidth - 24f, currentY + 20f, altPaint)
                }
                
                val linePaint = Paint().apply {
                    color = Color.parseColor("#FFF5F1EA")
                    strokeWidth = 0.5f
                }
                canvas2.drawLine(24f, currentY + 20f, pageWidth - 24f, currentY + 20f, linePaint)

                // Date
                textPaint.apply {
                    textSize = 8f
                    color = Color.parseColor("#FF6E6A66")
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
                }
                val dateStrRow = rowDateFormat.format(Date(tx.timestamp))
                canvas2.drawText(dateStrRow, colDateX + 6f, currentY + 13f, textPaint)

                // Category
                textPaint.apply {
                    color = Color.parseColor("#FF1A231C")
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
                canvas2.drawText(tx.category, colCatX, currentY + 13f, textPaint)

                // Note
                textPaint.apply {
                    color = Color.parseColor("#FF6E6A66")
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
                }
                val noteVal = if (tx.note.isBlank()) "—" else if (tx.note.length > 35) tx.note.substring(0, 32) + "..." else tx.note
                canvas2.drawText(noteVal, colNoteX, currentY + 13f, textPaint)

                // Payment Mode
                canvas2.drawText(tx.paymentMode, colModeX, currentY + 13f, textPaint)

                // Amount Row
                val isInc = tx.amount > 0
                textPaint.apply {
                    color = if (isInc) Color.parseColor("#FF4F7A5B") else Color.parseColor("#FFC76A5A")
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
                val prefix = if (isInc) "+" else "-"
                val amtStr = "$prefix₹${String.format(Locale("en", "IN"), "%,.1f", Math.abs(tx.amount))}"
                canvas2.drawText(amtStr, colAmtX - textPaint.measureText(amtStr), currentY + 13f, textPaint)

                currentY += 20f
                rowsDrawn++
            }

            // Page 2 Footer
            val footerText2 = "Page 2 of 2  •  Solio Financial Ledger  •  End of Statement"
            canvas2.drawText(footerText2, pageWidth/2f - footerPaint.measureText(footerText2)/2f, pageHeight - 20f, footerPaint)

            pdfDocument.finishPage(page2)

            // ==================== WRITE & SHARE FILE ====================
            val pdfDir = File(context.cacheDir, "reports")
            if (!pdfDir.exists()) pdfDir.mkdirs()
            val pdfFile = File(pdfDir, "Solio_Financial_Report.pdf")
            val outputStream = FileOutputStream(pdfFile)
            pdfDocument.writeTo(outputStream)
            
            // Generate full data backup JSON of the exact transactions and savings goals printed in this PDF
            try {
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
                
                // Embed payload markers at the end of the PDF stream
                val payloadMarkerStart = "\n//SOLIO_PDF_BACKUP_START//\n".toByteArray(Charsets.UTF_8)
                val payloadMarkerEnd = "\n//SOLIO_PDF_BACKUP_END//\n".toByteArray(Charsets.UTF_8)
                
                outputStream.write(payloadMarkerStart)
                outputStream.write(base64Encoded.toByteArray(Charsets.UTF_8))
                outputStream.write(payloadMarkerEnd)
            } catch (ex: Exception) {
                ex.printStackTrace()
            }

            outputStream.flush()
            outputStream.close()
            pdfDocument.close()

            // Share Intent configuration
            val pdfUri = FileProvider.getUriForFile(context, "com.example.fileprovider", pdfFile)
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, pdfUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                putExtra(Intent.EXTRA_SUBJECT, "Solio Financial Statement")
                putExtra(Intent.EXTRA_TEXT, "Hello, please find attached my Solio Financial Statement PDF Report.")
            }
            context.startActivity(Intent.createChooser(shareIntent, "Share Financial Statement PDF"))

        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(context, "Error generating PDF: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    /**
     * Extracts and decodes the embedded JSON backup data from a Solio Financial Report PDF file.
     */
    /**
     * Extracts and decodes the embedded JSON backup data from a Solio Financial Report PDF file.
     * Falls back to a robust text stream parser to rebuild backup data if marker is missing or damaged.
     */
    fun extractJsonFromPdf(context: Context, uri: android.net.Uri): String? {
        try {
            val inputStream = context.contentResolver.openInputStream(uri) ?: return null
            val bytes = inputStream.readBytes()
            inputStream.close()
            
            // Convert to an ISO-8859-1 string which maps raw bytes 1-to-1 to characters 0..255
            val contentString = String(bytes, Charsets.ISO_8859_1)
            
            val startMarker = "//SOLIO_PDF_BACKUP_START//"
            val endMarker = "//SOLIO_PDF_BACKUP_END//"
            
            val startIndex = contentString.indexOf(startMarker)
            val endIndex = contentString.indexOf(endMarker, if (startIndex != -1) startIndex + startMarker.length else 0)
            
            if (startIndex != -1 && endIndex != -1 && endIndex > startIndex) {
                val base64StartIndex = startIndex + startMarker.length
                val base64Data = contentString.substring(base64StartIndex, endIndex)
                
                // Clean the Base64 data by retaining only valid Base64 characters
                val cleanedBase64 = base64Data.filter { 
                    it in 'A'..'Z' || it in 'a'..'z' || it in '0'..'9' || it == '+' || it == '/' || it == '=' 
                }
                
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
            
            // Fallback: Reconstruct backup from visual PDF text stream
            return reconstructBackupJsonFromPdfText(bytes)
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return null
    }

    private fun reconstructBackupJsonFromPdfText(bytes: ByteArray): String? {
        try {
            val streams = extractStreams(bytes)
            val allStrings = mutableListOf<String>()
            for (stream in streams) {
                val decompressed = decompressStream(stream) ?: stream // Try decompressing, or fallback to raw
                val streamText = String(decompressed, Charsets.ISO_8859_1)
                allStrings.addAll(extractStringsFromPdfStream(streamText))
            }
            
            val parsedTxs = parseTransactionsFromPdfText(allStrings)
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
                backupObj.put("savingsGoals", JSONArray()) // empty list for default fallback
                return backupObj.toString()
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return null
    }

    private fun decompressStream(compressed: ByteArray): ByteArray? {
        val inflater = java.util.zip.Inflater()
        inflater.setInput(compressed)
        val bos = java.io.ByteArrayOutputStream()
        val buf = ByteArray(4096)
        try {
            while (!inflater.finished()) {
                val count = inflater.inflate(buf)
                if (count == 0 && inflater.needsInput()) {
                    break
                }
                bos.write(buf, 0, count)
            }
            return bos.toByteArray()
        } catch (e: Exception) {
            return null
        } finally {
            inflater.end()
        }
    }

    private fun extractStreams(bytes: ByteArray): List<ByteArray> {
        val streams = mutableListOf<ByteArray>()
        var index = 0
        val streamMarker = "stream".toByteArray(Charsets.ISO_8859_1)
        val endStreamMarker = "endstream".toByteArray(Charsets.ISO_8859_1)

        while (index < bytes.size) {
            val streamPos = findByteArray(bytes, streamMarker, index)
            if (streamPos == -1) break
            
            var dataStart = streamPos + streamMarker.size
            while (dataStart < bytes.size && (bytes[dataStart] == '\r'.toByte() || bytes[dataStart] == '\n'.toByte())) {
                dataStart++
            }
            
            val streamEndPos = findByteArray(bytes, endStreamMarker, dataStart)
            if (streamEndPos == -1) break
            
            var dataEnd = streamEndPos
            while (dataEnd > dataStart && (bytes[dataEnd - 1] == '\r'.toByte() || bytes[dataEnd - 1] == '\n'.toByte())) {
                dataEnd--
            }
            
            if (dataEnd > dataStart) {
                val streamData = ByteArray(dataEnd - dataStart)
                System.arraycopy(bytes, dataStart, streamData, 0, streamData.size)
                streams.add(streamData)
            }
            
            index = streamEndPos + endStreamMarker.size
        }
        return streams
    }

    private fun extractStringsFromPdfStream(streamText: String): List<String> {
        val strings = mutableListOf<String>()
        var i = 0
        while (i < streamText.length) {
            if (streamText[i] == '(') {
                i++
                val sb = StringBuilder()
                var escaped = false
                while (i < streamText.length) {
                    val c = streamText[i]
                    if (escaped) {
                        sb.append(c)
                        escaped = false
                    } else if (c == '\\') {
                        escaped = true
                    } else if (c == ')') {
                        break
                    } else {
                        sb.append(c)
                    }
                    i++
                }
                strings.add(sb.toString())
            }
            i++
        }
        return strings
    }

    private fun parseTransactionsFromPdfText(allStrings: List<String>): List<Transaction> {
        val txs = mutableListOf<Transaction>()
        var i = 0
        val dateRegex = """^\d{1,2}\s+(?:Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec)\s+\d{4}$""".toRegex(RegexOption.IGNORE_CASE)
        val validPaymentModes = listOf("UPI", "Cash", "Card", "NetBanking")
        
        while (i <= allStrings.size - 5) {
            val s1 = allStrings[i].trim()
            if (dateRegex.matches(s1)) {
                val dateStr = s1
                val category = allStrings[i + 1].trim()
                val note = allStrings[i + 2].trim()
                val paymentMode = allStrings[i + 3].trim()
                val amountStrRaw = allStrings[i + 4].trim()
                
                // Validate if it's a real amount and payment mode
                val cleanAmtStr = amountStrRaw.replace("₹", "").replace("$", "").replace(",", "").replace("+", "").replace("-", "").trim()
                val isAmount = cleanAmtStr.toDoubleOrNull() != null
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
                    
                    txs.add(
                        Transaction(
                            id = id,
                            amount = amountVal,
                            category = category,
                            note = if (note == "—") "" else note,
                            timestamp = timestamp,
                            paymentMode = paymentMode
                        )
                    )
                    i += 5
                    continue
                }
            }
            i++
        }
        return txs
    }

    private fun findByteArray(src: ByteArray, pattern: ByteArray, startIndex: Int = 0): Int {
        if (pattern.isEmpty() || src.size < pattern.size) return -1
        val limit = src.size - pattern.size
        for (i in startIndex..limit) {
            var found = true
            for (j in pattern.indices) {
                if (src[i + j] != pattern[j]) {
                    found = false
                    break
                }
            }
            if (found) return i
        }
        return -1
    }
}
