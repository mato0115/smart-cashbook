package com.mato0115.smartcashbook.parser

import java.time.DateTimeException
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

/** 영수증 사진에서 읽은 글자(OCR)에서 합계 금액·날짜·가맹점을 추정한다. */
object ReceiptParser {
    data class ParsedReceipt(
        val merchant: String,
        val amount: Long?,
        val occurredAt: Long,
        val card: String?,
        val category: String,
        val rawText: String
    ) {
        val needsReview: Boolean get() = amount == null || merchant == PaymentParsing.UNKNOWN_MERCHANT
    }

    private val BAD_MERCHANT_LINE = Regex(
        """영수증|receipt|사업자|등록번호|대표|전화|tel|주소|매출전표|신용|체크카드|승인|거래\s*일|일시|번호|결제|금액|합계|감사|고객|포인트|할부|가맹점|매장명|판매|현금|계산서|주문|바코드|쿠폰""",
        RegexOption.IGNORE_CASE
    )

    private val DATE_FULL = Regex("""(20\d{2})\s*[.\-/년]\s*(\d{1,2})\s*[.\-/월]\s*(\d{1,2})\s*일?""")
    private val DATE_COMPACT = Regex("""(?<!\d)(20\d{2})(\d{2})(\d{2})(?!\d)""")
    private val DATE_MONTH_DAY = Regex("""(?<!\d)(\d{1,2})[./-](\d{1,2})(?!\d)""")
    private val TIME = Regex("""(?<!\d)(\d{1,2}):(\d{2})(?!\d)""")

    fun parse(text: String, now: Long = System.currentTimeMillis()): ParsedReceipt {
        val lines = text.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val amount = findTotalAmount(lines, text)
        val merchant = findMerchant(lines)
        val occurredAt = findDateTime(text, now)
        val card = PaymentParsing.detectCard(text)
        val category = if (merchant == PaymentParsing.UNKNOWN_MERCHANT) {
            CategoryClassifier.classify(text)
        } else {
            CategoryClassifier.classify(merchant)
        }
        return ParsedReceipt(
            merchant = merchant,
            amount = amount,
            occurredAt = occurredAt,
            card = card,
            category = category,
            rawText = text
        )
    }

    private fun findTotalAmount(lines: List<String>, text: String): Long? {
        val labels = listOf("결제금액", "승인금액", "받을금액", "총금액", "총액", "합계", "최종금액", "청구금액", "금액")
        for (label in labels) {
            val regex = Regex("""$label\s*[:：]?\s*(?:₩|KRW)?\s*([0-9][0-9,]{2,})""")
            val values = regex.findAll(text).mapNotNull { m ->
                m.groupValues[1].replace(",", "").toLongOrNull()
            }.filter { it > 0L }.toList()
            if (values.isNotEmpty()) return values.maxOrNull()
        }
        // 합계 표시를 못 읽으면 너무 큰 숫자(카드번호·전화번호 등)를 뺀 나머지에서 가장 큰 금액을 고른다.
        val number = Regex("""(?:₩|KRW)?\s*([0-9]{1,3}(?:,[0-9]{3})+|[0-9]{3,7})(?:\s*원)?""")
        val candidates = mutableListOf<Long>()
        for (line in lines) {
            if (DATE_FULL.containsMatchIn(line) || DATE_COMPACT.containsMatchIn(line)) continue
            number.findAll(line).forEach { m ->
                val v = m.groupValues[1].replace(",", "").toLongOrNull()
                if (v != null && v in 500L..99_999_999L) candidates += v
            }
        }
        return candidates.maxOrNull()
    }

    private fun findMerchant(lines: List<String>): String {
        for (line in lines.take(12)) {
            var cleaned = line.trim().trim(' ', '-', '*', '#', '·', '[', ']', '(', ')', ':', '|')
            // 매장명 뒤에 사업자번호가 붙어 있으면 잘라낸다.
            cleaned = cleaned.replace(Regex("""\s+\d{3}-\d{2}-\d{5}.*$"""), "").trim()
            if (cleaned.length !in 2..40) continue
            val letters = cleaned.count { it.isLetter() }
            if (letters < 2) continue
            if (BAD_MERCHANT_LINE.containsMatchIn(cleaned)) continue
            if (cleaned.contains("http", ignoreCase = true)) continue
            return cleaned
        }
        return PaymentParsing.UNKNOWN_MERCHANT
    }

    private fun findDateTime(text: String, now: Long): Long {
        val zone = ZoneId.systemDefault()
        val nowZdt = Instant.ofEpochMilli(now).atZone(zone)
        val full = DATE_FULL.find(text)
        val compact = if (full == null) DATE_COMPACT.find(text) else null
        val monthDay = if (full == null && compact == null) DATE_MONTH_DAY.find(text) else null

        var year: Int = nowZdt.year
        var month: Int = 1
        var day: Int = 1
        when {
            full != null -> {
                year = full.groupValues[1].toIntOrNull() ?: return now
                month = full.groupValues[2].toIntOrNull() ?: return now
                day = full.groupValues[3].toIntOrNull() ?: return now
            }
            compact != null -> {
                year = compact.groupValues[1].toIntOrNull() ?: return now
                month = compact.groupValues[2].toIntOrNull() ?: return now
                day = compact.groupValues[3].toIntOrNull() ?: return now
            }
            monthDay != null -> {
                year = nowZdt.year
                month = monthDay.groupValues[1].toIntOrNull() ?: return now
                day = monthDay.groupValues[2].toIntOrNull() ?: return now
                if (month !in 1..12 || day !in 1..31) return now
            }
            else -> return now
        }
        val time = TIME.find(text)
        val hour = time?.groupValues?.get(1)?.toIntOrNull()?.takeIf { it in 0..23 } ?: 12
        val minute = time?.groupValues?.get(2)?.toIntOrNull()?.takeIf { it in 0..59 } ?: 0
        return try {
            var zdt = ZonedDateTime.of(year, month, day, hour, minute, 0, 0, zone)
            if (monthDay != null && zdt.toInstant().toEpochMilli() > now + 24L * 60L * 60L * 1000L) {
                year -= 1
                zdt = ZonedDateTime.of(year, month, day, hour, minute, 0, 0, zone)
            }
            zdt.toInstant().toEpochMilli()
        } catch (e: DateTimeException) {
            now
        }
    }
}
