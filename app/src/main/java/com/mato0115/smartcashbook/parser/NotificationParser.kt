package com.mato0115.smartcashbook.parser

import com.mato0115.smartcashbook.data.TxType
import java.util.Locale

/** 토스·은행·카드 앱의 결제 알림 문구를 읽어 결제 한 건으로 바꾼다. */
object NotificationParser {
    private val PAY_WORDS = Regex("""결제|승인|사용|출금|구매|정기결제|자동결제|간편결제|페이|카드""")
    private val TRANSFER_ONLY = Regex("""송금|이체|입금|받았어요|받기|보냈어요|보내기|충전""")
    private val STRONG_PAY_WORDS = Regex("""결제|승인|카드|사용|구매|출금""")
    private val PROMO_WORDS = Regex("""수신거부|광고|이벤트|대출|한도조회|포인트\s*적립\s*안내|혜택\s*안내""")

    fun parse(appLabel: String, title: String, text: String, timestamp: Long): ParsedPayment? {
        val full = listOf(title, text).filter { it.isNotBlank() }.joinToString("\n")
        if (full.length < 6) return null
        if (PROMO_WORDS.containsMatchIn(full)) return null
        if (!PAY_WORDS.containsMatchIn(full)) return null
        if (TRANSFER_ONLY.containsMatchIn(full) && !STRONG_PAY_WORDS.containsMatchIn(full)) return null

        // 금액 위치를 본문 기준으로 먼저 잡아야 가맹점 앞뒤를 잘라낼 때 위치가 어긋나지 않는다.
        val amountOnBody = PaymentParsing.parseAmount(text)
        val amountResult = amountOnBody ?: PaymentParsing.parseAmount(full) ?: return null
        val cancel = PaymentParsing.isCancellation(full)
        val occurredAt = PaymentParsing.parseDateTime(full, timestamp)

        // 가맹점: 본문에서 먼저 찾고, 없으면 알림 제목에서 찾는다.
        val merchantFromBody = if (amountOnBody != null) {
            PaymentParsing.merchantBeforeAmount(text, amountResult.numberRange.first)
                ?: PaymentParsing.merchantAfterAmount(text, amountResult.tokenEnd)
        } else {
            null
        }
        val merchantFromFull = if (amountOnBody == null) {
            PaymentParsing.merchantBeforeAmount(full, amountResult.numberRange.first, removeTitleLines = true)
                ?: PaymentParsing.merchantAfterAmount(full, amountResult.tokenEnd)
        } else {
            null
        }
        val merchant = merchantFromBody
            ?: merchantFromFull
            ?: titleCandidate(title, appLabel)
            ?: PaymentParsing.UNKNOWN_MERCHANT

        val card = PaymentParsing.detectCard(full)
            ?: if (looksLikeFinanceApp(appLabel)) cleanAppLabel(appLabel) else null

        val category = if (merchant == PaymentParsing.UNKNOWN_MERCHANT) {
            CategoryClassifier.classify(full)
        } else {
            CategoryClassifier.classify(merchant)
        }
        val installment = PaymentParsing.detectInstallment(full)
        val memoParts = mutableListOf<String>()
        if (installment != null) memoParts += installment
        if (cancel) memoParts += "결제 취소"
        if (amountResult.foreignNote != null) memoParts += amountResult.foreignNote

        return ParsedPayment(
            type = if (cancel) TxType.EXPENSE_CANCEL else TxType.EXPENSE,
            amount = amountResult.amount,
            merchant = merchant,
            card = card,
            category = category,
            occurredAt = occurredAt,
            memo = memoParts.joinToString(" · ").ifBlank { null },
            needsReview = amountResult.needsReview
        )
    }

    private val GENERIC_TITLE = Regex(
        """결제|승인|알림|카드|은행|토스|페이|완료|취소|사용|출금|안내|내역|금액|정기결제|자동결제|결제\s*알림"""
    )

    private fun titleCandidate(title: String, appLabel: String): String? {
        val t = PaymentParsing.cleanupMerchant(title)
        if (t.equals(appLabel, ignoreCase = true)) return null
        if (GENERIC_TITLE.containsMatchIn(t)) return null
        if (PaymentParsing.isMeaninglessMerchant(t)) return null
        return t
    }

    private fun looksLikeFinanceApp(label: String): Boolean {
        val l = label.lowercase(Locale.KOREA)
        return listOf("토스", "카드", "은행", "뱅크", "페이", "pay", "bank", "card", "신한", "삼성", "현대", "국민", "하나", "롯데", "우리", "농협")
            .any { l.contains(it) }
    }

    /** "하나은행(앱)" → "하나은행" */
    private fun cleanAppLabel(label: String): String =
        label.replace(Regex("""\s*\(.*\)\s*$"""), "").trim().ifBlank { label }
}
