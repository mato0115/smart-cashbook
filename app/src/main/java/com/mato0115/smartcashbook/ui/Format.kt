package com.mato0115.smartcashbook.ui

import com.mato0115.smartcashbook.data.TransactionEntity
import com.mato0115.smartcashbook.data.TxType
import java.text.NumberFormat
import java.time.DateTimeException
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val WON_FORMAT: NumberFormat = NumberFormat.getNumberInstance(Locale.KOREA)

fun formatWon(amount: Long): String = "${WON_FORMAT.format(amount)}원"

fun formatSignedWon(tx: TransactionEntity): String = when (tx.type) {
    TxType.INCOME -> "+${formatWon(tx.amount)}"
    TxType.EXPENSE_CANCEL -> "-${formatWon(tx.amount)} 취소"
    else -> "-${formatWon(tx.amount)}"
}

fun typeLabel(type: String): String = when (type) {
    TxType.INCOME -> "수입"
    TxType.EXPENSE_CANCEL -> "지출 취소"
    else -> "지출"
}

fun monthBounds(yearMonth: YearMonth): Pair<Long, Long> {
    val zone = ZoneId.systemDefault()
    val start = yearMonth.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
    val end = yearMonth.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
    return start to end
}

fun formatMonthTitle(yearMonth: YearMonth): String = "${yearMonth.year}년 ${yearMonth.monthValue}월"

fun formatDateTimeShort(epoch: Long): String {
    val formatter = DateTimeFormatter.ofPattern("M월 d일 (E) HH:mm", Locale.KOREA).withZone(ZoneId.systemDefault())
    return formatter.format(Instant.ofEpochMilli(epoch))
}

fun formatDateTimeInput(epoch: Long): String {
    val formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.KOREA).withZone(ZoneId.systemDefault())
    return formatter.format(Instant.ofEpochMilli(epoch))
}

fun formatDateShort(epoch: Long): String {
    val formatter = DateTimeFormatter.ofPattern("M월 d일 HH:mm", Locale.KOREA).withZone(ZoneId.systemDefault())
    return formatter.format(Instant.ofEpochMilli(epoch))
}

fun parseAmountInput(text: String): Long? {
    val digits = text.filter { it.isDigit() }.take(12)
    if (digits.isEmpty()) return null
    val value = digits.toLongOrNull() ?: return null
    return if (value > 0L) value else null
}

/** "2026-12-25 14:30" 같은 입력을 시각으로 바꾼다. 연도를 빠뜨리면 올해로 본다. */
fun parseDateTimeInput(text: String, now: Long = System.currentTimeMillis()): Long? {
    val regex = Regex("""^\s*(?:(\d{4})\s*[.\-/년]\s*)?(\d{1,2})\s*[.\-/월]\s*(\d{1,2})\s*일?\s*(?:(\d{1,2})\s*:\s*(\d{2}))?\s*$""")
    val match = regex.find(text) ?: return null
    val zone = ZoneId.systemDefault()
    val year = match.groupValues[1].toIntOrNull() ?: Instant.ofEpochMilli(now).atZone(zone).year
    val month = match.groupValues[2].toIntOrNull() ?: return null
    val day = match.groupValues[3].toIntOrNull() ?: return null
    val hour = match.groupValues[4].toIntOrNull() ?: 12
    val minute = match.groupValues[5].toIntOrNull() ?: 0
    if (hour !in 0..23 || minute !in 0..59) return null
    return try {
        ZonedDateTime.of(year, month, day, hour, minute, 0, 0, zone).toInstant().toEpochMilli()
    } catch (_: DateTimeException) {
        null
    }
}

data class CategoryTotal(val category: String, val amount: Long, val ratio: Float)

data class CardTotal(val card: String, val amount: Long)

data class MonthSummary(
    val income: Long,
    val expense: Long,
    val balance: Long,
    val categories: List<CategoryTotal>,
    val cards: List<CardTotal>
)

fun summarizeMonth(transactions: List<TransactionEntity>): MonthSummary {
    var income = 0L
    var expenseNet = 0L
    val categoryMap = mutableMapOf<String, Long>()
    val cardMap = mutableMapOf<String, Long>()

    for (tx in transactions) {
        when (tx.type) {
            TxType.INCOME -> income += tx.amount
            TxType.EXPENSE -> {
                expenseNet += tx.amount
                categoryMap[tx.category] = (categoryMap[tx.category] ?: 0L) + tx.amount
                val card = tx.card?.trim()?.ifEmpty { null } ?: "카드 정보 없음"
                cardMap[card] = (cardMap[card] ?: 0L) + tx.amount
            }
            TxType.EXPENSE_CANCEL -> {
                expenseNet -= tx.amount
                categoryMap[tx.category] = (categoryMap[tx.category] ?: 0L) - tx.amount
                val card = tx.card?.trim()?.ifEmpty { null } ?: "카드 정보 없음"
                cardMap[card] = (cardMap[card] ?: 0L) - tx.amount
            }
        }
    }

    val expense = maxOf(0L, expenseNet)
    val categories = categoryMap.filterValues { it > 0L }
        .toList()
        .sortedByDescending { it.second }
        .map { (category, amount) ->
            CategoryTotal(category, amount, if (expense > 0L) amount.toFloat() / expense.toFloat() else 0f)
        }
    val cards = cardMap.filterValues { it > 0L }
        .toList()
        .sortedByDescending { it.second }
        .map { (card, amount) -> CardTotal(card, amount) }
    return MonthSummary(
        income = income,
        expense = expense,
        balance = income - expenseNet,
        categories = categories,
        cards = cards
    )
}
