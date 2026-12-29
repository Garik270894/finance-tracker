package am.finance.tracker

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** A deliberately small local-only transaction model for the first test build. */
data class FinanceTransaction(
    val id: String,
    val amount: Double?,
    val currency: String,
    val dateTime: String,
    val direction: String,
    val merchant: String,
    val card: String,
    val balance: String,
    val rawSummary: String
)

object TransactionStore {
    private const val PREFS = "finance_transactions"
    private const val KEY = "items"

    fun all(context: Context): List<FinanceTransaction> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "[]") ?: "[]"
        return runCatching {
            val array = JSONArray(raw)
            (0 until array.length()).map { i ->
                val o = array.getJSONObject(i)
                FinanceTransaction(
                    o.optString("id"), if (o.isNull("amount")) null else o.optDouble("amount"),
                    o.optString("currency", "AMD"), o.optString("dateTime"), o.optString("direction"),
                    o.optString("merchant"), o.optString("card"), o.optString("balance"), o.optString("rawSummary")
                )
            }
        }.getOrDefault(emptyList())
    }

    fun add(context: Context, transaction: FinanceTransaction) {
        val existing = all(context).toMutableList()
        if (existing.any { it.id == transaction.id }) return
        existing.add(0, transaction)
        val array = JSONArray()
        existing.take(1000).forEach { t ->
            array.put(JSONObject().apply {
                put("id", t.id); if (t.amount == null) put("amount", JSONObject.NULL) else put("amount", t.amount)
                put("currency", t.currency); put("dateTime", t.dateTime); put("direction", t.direction)
                put("merchant", t.merchant); put("card", t.card); put("balance", t.balance); put("rawSummary", t.rawSummary)
            })
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, array.toString()).apply()
    }
}

object AmioParser {
    private fun first(patterns: List<Regex>, text: String): String = patterns.firstNotNullOfOrNull { it.find(text)?.groupValues?.getOrNull(1)?.trim() }.orEmpty()

    // 12,500 / 12 500 / 12,500.00 / 12500,50
    private fun number(raw: String): Double? {
        val s = raw.filterNot { it.isWhitespace() }.trimEnd('.', ',')
        if (s.matches(Regex("\\d{1,3}([.,]\\d{3})+"))) return s.replace(",", "").replace(".", "").toDoubleOrNull()
        val i = maxOf(s.lastIndexOf('.'), s.lastIndexOf(','))
        if (i < 0) return s.toDoubleOrNull()
        return (s.substring(0, i).replace(",", "").replace(".", "") + "." + s.substring(i + 1)).toDoubleOrNull()
    }

    fun parse(text: String, postTime: Long): FinanceTransaction? {
        if (text.isBlank()) return null
        val transactionId = first(listOf(
            Regex("(?i)(?:TRN\\s*NU|transaction\\s*(?:id|no\\.?))\\s*[:#-]?\\s*([A-Z0-9-]{5,})")
        ), text)
        val balanceLine = Regex("(?i)(?:Mnacord|balance|մնացորդ)[^\\n]*")
        val amountText = first(listOf(
            Regex("(?i)(?:Gnum|amount|գումար)\\s*[:=-]?\\s*([0-9][0-9,. ]*)\\s*(?:AMD|֏)?"),
            Regex("(?i)([0-9][0-9,. ]*)\\s*(?:AMD|֏)")
        ), text.replace(balanceLine, ""))
        val amount = number(amountText)
        val date = first(listOf(Regex("\\b(\\d{2}\\.\\d{2}\\.\\d{4}(?:\\s+\\d{2}:\\d{2})?)\\b")), text)
        val card = first(listOf(Regex("\\b(\\d{4}\\*{2,}\\d{4})\\b")), text)
        val balance = first(listOf(Regex("(?i)(?:Mnacord|balance|մնացորդ)\\s*[:=-]?\\s*([0-9][0-9,. ]*)")), text)
        val merchant = first(listOf(
            Regex("(?i)(?:merchant|մատակարար|վաճառքի կետ)\\s*[:=-]?\\s*([^\\n\\r]+)"),
            Regex("(?m)^\\s*([A-Z][A-Z0-9 .&'-]{3,})\\s*$")
        ), text).take(80)
        val lower = text.lowercase(Locale.ROOT)
        val incoming = listOf("credit", "received", "incoming", "մուտք", "ստացվել է", "փոխանցում ստացվել").any { lower.contains(it) }
        val outgoing = listOf("debit", "purchase", "payment", "գնում", "ելքագրում", "վճարում").any { lower.contains(it) } || Regex("(?i)\\bGnum\\b").containsMatchIn(text)
        val direction = when { incoming -> "Մուտք"; outgoing -> "Ելք"; else -> "Չճանաչված" }
        if (amount == null) return null
        val id = transactionId.ifBlank { "${postTime}_${amountText}_${card}" }
        return FinanceTransaction(id, amount, "AMD", date.ifBlank { SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).format(Date(postTime)) }, direction, merchant, card, balance, "")
    }
}
