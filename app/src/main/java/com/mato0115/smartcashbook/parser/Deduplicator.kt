package com.mato0115.smartcashbook.parser

import com.mato0115.smartcashbook.data.Categories
import com.mato0115.smartcashbook.data.TransactionEntity
import com.mato0115.smartcashbook.data.TxSource
import com.mato0115.smartcashbook.data.TxType
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * 문자·앱 알림·영수증처럼 서로 다른 경로로 들어온 같은 결제를 한 건으로 합친다.
 * 승인(EXPENSE)과 취소(EXPENSE_CANCEL)는 타입이 달라 절대 합쳐지지 않는다.
 */
object Deduplicator {
    /** 결제 시각 차이가 이보다 크면 다른 결제로 본다. */
    const val WINDOW_MS: Long = 10L * 60L * 1000L
    private const val CLOSE_WINDOW_MS: Long = 3L * 60L * 1000L
    private const val VERY_CLOSE_WINDOW_MS: Long = 2L * 60L * 1000L

    fun findBestMatch(incoming: TransactionEntity, candidates: List<TransactionEntity>): TransactionEntity? {
        return candidates
            .filter { shouldMerge(incoming, it) }
            .maxByOrNull { score(incoming, it) }
    }

    fun shouldMerge(incoming: TransactionEntity, existing: TransactionEntity): Boolean {
        if (incoming.id != 0L && existing.id != 0L && incoming.id == existing.id) return false
        // 직접 입력한 내역은 사용자가 일부러 남긴 것이므로 자동으로 합치지 않는다.
        if (incoming.source == TxSource.MANUAL || existing.source == TxSource.MANUAL) return false
        // 승인과 취소는 다른 거래다.
        if (incoming.type != existing.type) return false
        if (incoming.type != TxType.EXPENSE && incoming.type != TxType.EXPENSE_CANCEL) return false
        if (incoming.amount <= 0L || existing.amount != incoming.amount) return false

        val delta = abs(incoming.occurredAt - existing.occurredAt)
        if (delta > WINDOW_MS) return false

        val merchantSim = merchantSimilarity(incoming.merchant, existing.merchant)
        val cardSim = cardSimilarity(incoming.card, existing.card)
        val genericIncoming = isGenericMerchant(incoming.merchant)
        val genericExisting = isGenericMerchant(existing.merchant)

        if (genericIncoming || genericExisting) {
            // 한쪽에서 가맹점을 못 읽었어도 같은 금액이 아주 가까운 시각에 들어왔으면 같은 결제로 본다.
            if (delta <= CLOSE_WINDOW_MS) return true
            return cardSim >= 0.8 && delta <= 6L * 60L * 1000L
        }
        if (merchantSim >= 0.62) return true
        if (cardSim >= 0.8 && merchantSim >= 0.45) return true
        if (delta <= VERY_CLOSE_WINDOW_MS && merchantSim >= 0.5) return true
        return false
    }

    private fun score(incoming: TransactionEntity, existing: TransactionEntity): Double {
        val timeScore = 1.0 - abs(incoming.occurredAt - existing.occurredAt).toDouble() / WINDOW_MS.toDouble()
        return merchantSimilarity(incoming.merchant, existing.merchant) * 0.6 +
            cardSimilarity(incoming.card, existing.card) * 0.25 +
            timeScore.coerceIn(0.0, 1.0) * 0.15
    }

    fun merchantSimilarity(a: String, b: String): Double {
        val na = normalizeMerchant(a)
        val nb = normalizeMerchant(b)
        if (na.isEmpty() || nb.isEmpty()) return 0.0
        if (na == nb) return 1.0
        val shorter = min(na.length, nb.length)
        val longer = max(na.length, nb.length)
        if (na.contains(nb) || nb.contains(na)) {
            return 0.85 + 0.15 * (shorter.toDouble() / longer.toDouble())
        }
        return (1.0 - levenshtein(na, nb).toDouble() / longer.toDouble()).coerceIn(0.0, 1.0)
    }

    fun cardSimilarity(a: String?, b: String?): Double {
        val na = normalizeCard(a)
        val nb = normalizeCard(b)
        if (na.isEmpty() || nb.isEmpty()) return 0.0
        if (na == nb) return 1.0
        if (na.contains(nb) || nb.contains(na)) return 0.8
        val longer = max(na.length, nb.length)
        return (1.0 - levenshtein(na, nb).toDouble() / longer.toDouble()).coerceIn(0.0, 1.0)
    }

    fun isGenericMerchant(raw: String): Boolean {
        val n = normalizeMerchant(raw)
        if (n.length < 2) return true
        if (n.contains("미상") || n.contains("알수없음")) return true
        return n in setOf("가맹점", "결제", "승인", "사용", "출금", "구매", "카드", "은행", "토스", "페이", "알림")
    }

    fun normalizeMerchant(raw: String): String {
        return raw.lowercase(Locale.KOREA)
            .replace(Regex("""\s+"""), "")
            .replace(Regex("""\(주\)|㈜|주식회사|유한회사|유한책임회사"""), "")
            .replace(Regex("""[()\[\]{}.,·\-_/\\&'"`~!@#%^*+=|:;<>?]"""), "")
            .replace(Regex("""(지점|본점|매장|직영점)$"""), "")
    }

    fun normalizeCard(raw: String?): String {
        val s = raw?.lowercase(Locale.KOREA)?.trim() ?: return ""
        return s.replace(Regex("""\s+"""), "")
            .replace("주식회사", "")
            .replace("카드", "")
            .replace("은행", "")
            .replace("뱅크", "")
            .replace("페이", "")
    }

    private fun levenshtein(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        var previous = IntArray(b.length + 1) { it }
        var current = IntArray(b.length + 1)
        for (i in 1..a.length) {
            current[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                current[j] = minOf(
                    current[j - 1] + 1,
                    previous[j] + 1,
                    previous[j - 1] + cost
                )
            }
            val tmp = previous
            previous = current
            current = tmp
        }
        return previous[b.length]
    }

    /** 기존 기록에 새 소스의 정보를 조용히 합친다. */
    fun merge(existing: TransactionEntity, incoming: TransactionEntity): TransactionEntity {
        val merchant = chooseMerchant(existing.merchant, incoming.merchant)
        val card = chooseCard(existing.card, incoming.card)
        val category = when {
            Categories.isGeneric(existing.category) && !Categories.isGeneric(incoming.category) -> incoming.category
            merchant != existing.merchant && Categories.isGeneric(existing.category) -> CategoryClassifier.classify(merchant)
            else -> existing.category
        }
        val sources = (existing.sources.split(",") + incoming.sources.split(","))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .joinToString(",")
        val memo = listOfNotNull(existing.memo, incoming.memo)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .joinToString(" / ")
            .ifBlank { null }

        return existing.copy(
            merchant = merchant,
            card = card,
            category = category,
            memo = memo,
            occurredAt = minOf(existing.occurredAt, incoming.occurredAt),
            sources = sources,
            needsReview = existing.needsReview && incoming.needsReview
        )
    }

    private fun chooseMerchant(existing: String, incoming: String): String {
        val e = PaymentParsing.cleanupMerchant(existing)
        val i = PaymentParsing.cleanupMerchant(incoming)
        if (isGenericMerchant(e)) return i.ifBlank { e }
        if (isGenericMerchant(i)) return e
        val ne = normalizeMerchant(e)
        val ni = normalizeMerchant(i)
        return when {
            ne == ni -> if (e.length >= i.length) e else i
            ne.contains(ni) -> e
            ni.contains(ne) -> i
            i.length > e.length + 2 -> i
            else -> e
        }
    }

    private fun chooseCard(existing: String?, incoming: String?): String? {
        val e = existing?.trim().orEmpty()
        val i = incoming?.trim().orEmpty()
        if (e.isEmpty()) return i.ifEmpty { null }
        if (i.isEmpty()) return e
        val eIsCard = e.contains("카드")
        val iIsCard = i.contains("카드")
        return when {
            eIsCard && !iIsCard -> e
            iIsCard && !eIsCard -> i
            else -> e
        }
    }
}
