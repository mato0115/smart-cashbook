package com.mato0115.smartcashbook.parser

import com.mato0115.smartcashbook.data.TxType

/** 한국 카드사 결제 알림 문자를 읽어 결제 한 건으로 바꾼다. */
object SmsParser {
    private val PROMO_WORDS = Regex("""수신거부|무료수신거부|광고성|대출|한도조회|신용점수|발급\s*안내|이벤트\s*안내""")

    /**
     * @param body 문자 본문
     * @param timestamp 문자를 받은 시각 (본문에 연도가 없거나 시간이 없을 때 사용)
     * @param sender 발신 번호 (참고용)
     */
    fun parse(body: String, timestamp: Long = System.currentTimeMillis(), sender: String? = null): ParsedPayment? {
        val text = body.replace('\u00A0', ' ').trim()
        if (text.length < 10) return null
        if (PROMO_WORDS.containsMatchIn(text)) return null

        val hasCardWord = text.contains("카드", ignoreCase = true) ||
            listOf("신한", "KB", "국민", "현대", "삼성", "롯데", "하나", "우리", "BC", "농협", "NH", "씨티")
                .any { text.contains(it, ignoreCase = true) }
        val hasPayWord = Regex("""승인|결제|사용|매입|일시불|할부|취소""").containsMatchIn(text)
        if (!hasCardWord && !Regex("""일시불|할부""").containsMatchIn(text)) return null
        if (!hasPayWord) return null
        // 은행 입출금 안내는 카드 결제가 아니므로 제외한다.
        if (Regex("""입금|이체\s*완료|송금\s*완료""").containsMatchIn(text) && !hasCardWord) return null

        val amountResult = PaymentParsing.parseAmount(text) ?: return null
        val cancel = PaymentParsing.isCancellation(text)
        val occurredAt = PaymentParsing.parseDateTime(text, timestamp)
        val card = PaymentParsing.detectCard(text)
        val after = PaymentParsing.merchantAfterAmount(text, amountResult.tokenEnd)
        val before = PaymentParsing.merchantBeforeAmount(text, amountResult.numberRange.first)
        val merchant = after ?: before ?: PaymentParsing.UNKNOWN_MERCHANT
        val installment = PaymentParsing.detectInstallment(text)

        val category = if (merchant == PaymentParsing.UNKNOWN_MERCHANT) {
            CategoryClassifier.classify(text)
        } else {
            CategoryClassifier.classify(merchant)
        }

        val memoParts = mutableListOf<String>()
        if (installment != null) memoParts += installment
        if (cancel) memoParts += "결제 취소"
        if (amountResult.foreignNote != null) memoParts += amountResult.foreignNote
        val memo = memoParts.joinToString(" · ").ifBlank { null }

        return ParsedPayment(
            type = if (cancel) TxType.EXPENSE_CANCEL else TxType.EXPENSE,
            amount = amountResult.amount,
            merchant = merchant,
            card = card,
            category = category,
            occurredAt = occurredAt,
            memo = memo,
            needsReview = amountResult.needsReview
        )
    }

    /** 같은 문자를 두 번 기록하지 않도록 쓰는 지문. */
    fun fingerprint(sender: String?, body: String, timestamp: Long): String {
        val raw = "SMS|${sender.orEmpty()}|${body.trim()}|$timestamp"
        return PaymentParsing.sha256(raw)
    }
}
