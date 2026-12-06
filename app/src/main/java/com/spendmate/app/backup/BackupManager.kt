package com.spendmate.app.backup

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import com.spendmate.app.data.AppDatabase
import com.spendmate.app.data.Settings
import com.spendmate.app.data.SettingsRepository
import com.spendmate.app.domain.Finance
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Backup / restore / export. All financial data stays local by default; export
 * only happens when the user explicitly chooses a file. Backup format is JSON
 * (versioned) so a future app version can migrate it.
 */
class BackupManager(private val context: Context) {

    suspend fun exportJson(uri: Uri): Boolean = runCatching {
        val db = AppDatabase.get(context)
        val settings = SettingsRepository(context).settings.first()
        val root = JSONObject()
        root.put("format", "spendmate-backup")
        root.put("version", 1)
        root.put("exportedAt", System.currentTimeMillis())

        val txs = JSONArray()
        db.transactionDao().all().first().forEach { tx ->
            txs.put(JSONObject().apply {
                put("amountMinor", tx.amountMinor)
                put("currency", tx.currency)
                put("description", tx.description)
                put("categoryId", tx.categoryId)
                put("type", tx.type.name)
                put("goalId", tx.goalId ?: JSONObject.NULL)
                put("timestampMillis", tx.timestampMillis)
                put("note", tx.note)
            })
        }
        root.put("transactions", txs)

        val cats = JSONArray()
        db.categoryDao().allSync().forEach { c ->
            cats.put(JSONObject().apply {
                put("id", c.id)
                put("name", c.name); put("icon", c.icon); put("colorHex", c.colorHex)
                put("budgetMinor", c.budgetMinor ?: JSONObject.NULL)
                put("isDefault", c.isDefault); put("sortOrder", c.sortOrder)
            })
        }
        root.put("categories", cats)

        val goals = JSONArray()
        db.savingsGoalDao().active().first().forEach { g ->
            goals.put(JSONObject().apply {
                put("id", g.id)
                put("name", g.name); put("targetMinor", g.targetMinor)
                put("targetDateMillis", g.targetDateMillis ?: JSONObject.NULL)
                put("createdMillis", g.createdMillis)
            })
        }
        root.put("savingsGoals", goals)

        root.put("settings", JSONObject().apply {
            put("currency", settings.currency)
            put("monthlyIncomeMinor", settings.monthlyIncomeMinor)
            put("rentMinor", settings.rentMinor)
            put("billsMinor", settings.billsMinor)
            put("transportBudgetMinor", settings.transportBudgetMinor)
            put("foodBudgetMinor", settings.foodBudgetMinor)
            put("savingsTargetMinor", settings.savingsTargetMinor)
            put("dailyLimitMinor", settings.dailyLimitMinor)
            put("carryForwardUnused", settings.carryForwardUnused)
            put("resetDayOfMonth", settings.resetDayOfMonth)
        })

        context.contentResolver.openOutputStream(uri)?.use { out ->
            OutputStreamWriter(out).use { it.write(root.toString(2)) }
        }
        true
    }.getOrDefault(false)

    /** Restores a backup produced by [exportJson]. Returns the number of transactions restored. */
    suspend fun importJson(uri: Uri): Int = runCatching {
        val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.readText()
            ?: return@runCatching 0
        val root = JSONObject(text)
        require(root.optString("format") == "spendmate-backup") { "Not a SpendMate backup" }
        val db = AppDatabase.get(context)
        var count = 0
        // Restore categories and goals first so transaction references stay valid.
        if (root.has("categories")) {
            val cats = root.getJSONArray("categories")
            for (i in 0 until cats.length()) {
                val o = cats.getJSONObject(i)
                db.categoryDao().insertReplace(
                    com.spendmate.app.data.CategoryEntity(
                        id = o.optLong("id", 0),
                        name = o.getString("name"),
                        icon = o.optString("icon", "label"),
                        colorHex = o.optString("colorHex", "#5B8C5A"),
                        budgetMinor = if (o.isNull("budgetMinor")) null else o.getLong("budgetMinor"),
                        isDefault = o.optBoolean("isDefault", false),
                        sortOrder = o.optInt("sortOrder", 0)
                    )
                )
            }
        }
        if (root.has("savingsGoals")) {
            val goals = root.getJSONArray("savingsGoals")
            for (i in 0 until goals.length()) {
                val o = goals.getJSONObject(i)
                db.savingsGoalDao().insertReplace(
                    com.spendmate.app.data.SavingsGoalEntity(
                        id = o.optLong("id", 0),
                        name = o.getString("name"),
                        targetMinor = o.getLong("targetMinor"),
                        targetDateMillis = if (o.isNull("targetDateMillis")) null else o.getLong("targetDateMillis"),
                        createdMillis = o.optLong("createdMillis", System.currentTimeMillis())
                    )
                )
            }
        }
        val txs = root.getJSONArray("transactions")
        for (i in 0 until txs.length()) {
            val o = txs.getJSONObject(i)
            db.transactionDao().insert(
                com.spendmate.app.data.TransactionEntity(
                    amountMinor = o.getLong("amountMinor"),
                    currency = o.optString("currency", "AED"),
                    description = o.optString("description", ""),
                    categoryId = o.optLong("categoryId", 0),
                    type = com.spendmate.app.data.TransactionType.valueOf(o.getString("type")),
                    goalId = if (o.isNull("goalId")) null else o.getLong("goalId"),
                    timestampMillis = o.getLong("timestampMillis"),
                    note = o.optString("note", "")
                )
            )
            count++
        }
        val s = root.optJSONObject("settings")
        if (s != null) {
            val repo = SettingsRepository(context)
            val cur = repo.settings.first()
            repo.update(
                {
                    it.copy(
                        currency = s.optString("currency", cur.currency),
                        monthlyIncomeMinor = s.optLong("monthlyIncomeMinor", cur.monthlyIncomeMinor),
                        rentMinor = s.optLong("rentMinor", cur.rentMinor),
                        billsMinor = s.optLong("billsMinor", cur.billsMinor),
                        transportBudgetMinor = s.optLong("transportBudgetMinor", cur.transportBudgetMinor),
                        foodBudgetMinor = s.optLong("foodBudgetMinor", cur.foodBudgetMinor),
                        savingsTargetMinor = s.optLong("savingsTargetMinor", cur.savingsTargetMinor),
                        dailyLimitMinor = s.optLong("dailyLimitMinor", cur.dailyLimitMinor),
                        carryForwardUnused = s.optBoolean("carryForwardUnused", cur.carryForwardUnused),
                        resetDayOfMonth = s.optInt("resetDayOfMonth", cur.resetDayOfMonth)
                    )
                }, cur
            )
        }
        count
    }.getOrDefault(0)

    /** CSV export of the full transaction history. */
    suspend fun exportCsv(uri: Uri, currency: String): Boolean = runCatching {
        val db = AppDatabase.get(context)
        val cats = db.categoryDao().allSync().associateBy { it.id }
        val dateFmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
        val sb = StringBuilder("date,amount,currency,description,category,type\n")
        db.transactionDao().all().first().forEach { tx ->
            val desc = tx.description.replace(",", " ").replace("\"", "'")
            sb.append("${dateFmt.format(Date(tx.timestampMillis))},${tx.amountMinor},${tx.currency},$desc,${cats[tx.categoryId]?.name ?: ""},${tx.type}\n")
        }
        context.contentResolver.openOutputStream(uri)?.use { out ->
            OutputStreamWriter(out).use { it.write(sb.toString()) }
        }
        true
    }.getOrDefault(false)

    /** One-page PDF summary report of the current month. */
    suspend fun exportPdf(uri: Uri, currency: String, spentMinor: Long, incomeMinor: Long): Boolean =
        runCatching {
            val doc = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
            val page = doc.startPage(pageInfo)
            val canvas: Canvas = page.canvas
            val title = Paint().apply { textSize = 22f; isFakeBoldText = true }
            val body = Paint().apply { textSize = 14f }
            canvas.drawText("SpendMate — Monthly Report", 40f, 60f, title)
            canvas.drawText("Spent: ${Finance.formatMinor(spentMinor, currency)}", 40f, 110f, body)
            canvas.drawText("Income: ${Finance.formatMinor(incomeMinor, currency)}", 40f, 140f, body)
            canvas.drawText(
                "Balance: ${Finance.formatMinor(incomeMinor - spentMinor, currency)}", 40f, 170f, body
            )
            canvas.drawText("Generated on-device. No data leaves your phone.", 40f, 220f, body)
            doc.finishPage(page)
            context.contentResolver.openOutputStream(uri)?.use { doc.writeTo(it) }
            doc.close()
            true
        }.getOrDefault(false)
}
