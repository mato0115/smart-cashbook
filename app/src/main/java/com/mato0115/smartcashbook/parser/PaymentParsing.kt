package com.mato0115.smartcashbook.parser

import java.security.MessageDigest
import java.time.DateTimeException
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale

/** 문자와 앱 알림 파서가 함께 쓰는 금액·날짜·카드사·가맹점 추출 도구. */
object PaymentParsing {
    const val UNKNOWN_MERCHANT = "가맹점 미상"

    data class AmountResult(
        val amount: Long,
        val needsReview: Boolean,
        val foreignNote: String?,
        /** 금액 숫자가 있던 위치. 가맹점 앞부분을 자를 때 사용한다. */
        val numberRange: IntRange,
        /** ‘원’이나 통화 표시까지 포함한 금액 토큰의 끝 위치(다음 글자 인덱스). 뒤쪽 가맹점을 자를 때 사용한다. */
        val tokenEnd: Int
    )

    private val WON_LABELED = Regex("""(?:승인금액|결제금액|요청금액|사용금액|합계|총액|금액)\s*[:：]?\s*([0-9][0-9,]{2,})\s*원""")
    private val WON_WITH_UNIT = Regex("""([0-9][0-9,]{2,})\s*원""")
    private val WON_SYMBOL = Regex("""(?:₩|KRW)\s*([0-9][0-9,]{2,})""", RegexOption.IGNORE_CASE)

    private val FOREIGN_PREFIX = Regex(
        """(?i)\b(USD|JPY|EUR|CNY|GBP|AUD|CAD|HKD|TWD|SGD|THB|VND|PHP|IDR|MYR)\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)"""
    )
    private val FOREIGN_SUFFIX = Regex(
        """(?i)([0-9][0-9,]*(?:\.[0-9]{1,2})?)\s*(USD|JPY|EUR|CNY|GBP|AUD|CAD|HKD|TWD|SGD|THB|VND|PHP|IDR|MYR)\b"""
    )

    private val DATE_TIME = Regex(
        """(?:(\d{4})[./-])?(\d{1,2})[./-](\d{1,2})[\sT]+(\d{1,2}):(\d{2})(?::(\d{2}))?"""
    )

    private val CARD_BRANDS = listOf(
        "신한카드",
        "KB국민카드",
        "국민카드",
        "현대카드",
        "삼성카드",
        "롯데카드",
        "하나카드",
        "우리카드",
        "BC카드",
        "NH농협카드",
        "농협카드",
        "씨티카드",
        "카카오뱅크",
        "토스뱅크",
        "케이뱅크"
    )

    private val SHORT_BRANDS = mapOf(
        "신한" to "신한카드",
        "국민" to "KB국민카드",
        "KB" to "KB국민카드",
        "현대" to "현대카드",
        "삼성" to "삼성카드",
        "롯데" to "롯데카드",
        "하나" to "하나카드",
        "우리" to "우리카드",
        "BC" to "BC카드",
        "농협" to "NH농협카드",
        "NH" to "NH농협카드",
        "씨티" to "씨티카드"
    )

    fun parseAmount(text: String): AmountResult? {
        val labeled = WON_LABELED.find(text)
        val symbol = WON_SYMBOL.find(text)
        val unit = WON_WITH_UNIT.find(text)
        val wonMatch = labeled ?: symbol ?: unit
        val foreign = findForeign(text)
        if (wonMatch != null) {
            val group = wonMatch.groups[1] ?: return null
            val value = group.value.replace(",", "").toLongOrNull() ?: return null
            if (value <= 0L) return null
            return AmountResult(
                amount = value,
                needsReview = false,
                foreignNote = foreign?.let { "해외승인 ${it.note}" },
                numberRange = group.range,
                tokenEnd = wonMatch.range.last
            )
        }
        if (foreign != null) {
            // 원화 금액이 없는 해외 승인은 0원으로 저장하고 사용자가 금액을 고치게 표시한다.
            return AmountResult(
                amount = 0L,
                needsReview = true,
                foreignNote = "해외승인 ${foreign.note} — 원화 금액 확인 필요",
                numberRange = foreign.range,
                tokenEnd = foreign.range.last
            )
        }
        return null
    }

    private data class ForeignMatch(val note: String, val range: IntRange)

    private fun findForeign(text: String): ForeignMatch? {
        val prefix = FOREIGN_PREFIX.find(text)
        if (prefix != null) {
            val note = "${prefix.groupValues[1].uppercase(Locale.US)} ${prefix.groupValues[2]}"
            return ForeignMatch(note, prefix.range)
        }
        val suffix = FOREIGN_SUFFIX.find(text)
        if (suffix != null) {
            val note = "${suffix.groupValues[2].uppercase(Locale.US)} ${suffix.groupValues[1]}"
            return ForeignMatch(note, suffix.range)
        }
        return null
    }

    fun parseDateTime(text: String, fallback: Long): Long {
        val match = DATE_TIME.find(text) ?: return fallback
        val zone = ZoneId.systemDefault()
        val year4 = match.groupValues[1].toIntOrNull()
        val month = match.groupValues[2].toIntOrNull() ?: return fallback
        val day = match.groupValues[3].toIntOrNull() ?: return fallback
        val hour = match.groupValues[4].toIntOrNull() ?: 0
        val minute = match.groupValues[5].toIntOrNull() ?: 0
        val second = match.groupValues[6].toIntOrNull() ?: 0
        val fallbackYear = Instant.ofEpochMilli(fallback).atZone(zone).year
        var year = year4 ?: fallbackYear
        return try {
            var zdt = ZonedDateTime.of(year, month, day, hour, minute, second, 0, zone)
            // 연도가 없는 문자(12/31 23:50)를 1월 1일에 받으면 전년도 결제로 본다.
            if (year4 == null && zdt.toInstant().toEpochMilli() > fallback + 24L * 60L * 60L * 1000L) {
                year -= 1
                zdt = ZonedDateTime.of(year, month, day, hour, minute, second, 0, zone)
            }
            zdt.toInstant().toEpochMilli()
        } catch (e: DateTimeException) {
            fallback
        }
    }

    fun detectCard(text: String): String? {
        val brand = CARD_BRANDS.firstOrNull { text.contains(it, ignoreCase = true) }
        if (brand != null) return normalizeCardName(brand)
        val bracket = Regex("""\[(신한|국민|KB|현대|삼성|롯데|하나|우리|BC|농협|NH|씨티)]""", RegexOption.IGNORE_CASE)
            .find(text)?.groupValues?.get(1)
        if (bracket != null) return SHORT_BRANDS[bracket.uppercase(Locale.US)] ?: SHORT_BRANDS[bracket]
        val generic = Regex("""([가-힣A-Za-z]{2,8}카드)""").find(text)?.groupValues?.get(1)
        if (generic == null || generic in setOf("신용카드", "체크카드", "결제카드", "제휴카드", "법인카드", "카드")) return null
        return normalizeCardName(generic)
    }

    private fun normalizeCardName(raw: String): String = when (raw.uppercase(Locale.US)) {
        "국민카드", "KB국민카드" -> "KB국민카드"
        "농협카드", "NH농협카드" -> "NH농협카드"
        "BC카드" -> "BC카드"
        else -> raw
    }

    fun detectInstallment(text: String): String? {
        if (!text.contains("할부")) return null
        val months = Regex("""(\d{1,2})\s*개월""").find(text)?.groupValues?.get(1)
        return if (months != null) "${months}개월 할부" else "할부"
    }

    fun isCancellation(text: String): Boolean {
        if (Regex("""취소\s*불가|취소\s*가능""").containsMatchIn(text)) return false
        return Regex("""취소|환불""").containsMatchIn(text)
    }

    fun cleanupMerchant(raw: String): String {
        var s = raw.trim()
        s = s.replace(Regex("""^[\s:：\-–—,./()\[\]{}<>|]+|[\s:：\-–—,./()\[\]{}<>|]+$"""), "")
        s = s.replace(Regex("""\s*(?:에서|부터)$"""), "")
        s = s.replace(Regex("""\s+"""), " ").trim()
        return s.take(50)
    }

    fun isMeaninglessMerchant(raw: String): Boolean {
        val m = cleanupMerchant(raw)
        if (m.length < 2) return true
        if (m.matches(Regex("""[0-9,.\-:*()\[\]\s]+"""))) return true
        val compact = m.replace(" ", "").lowercase(Locale.KOREA)
        if (compact in setOf(
                "일시불", "할부", "승인", "취소", "결제", "결제완료", "승인완료", "가맹점", "가맹점미상",
                "미상", "카드", "은행", "토스", "페이", "알림", "안내", "완료", "사용", "출금", "구매",
                "카드승인", "결제안내", "결제알림", "사용내역", "결제내역"
            )
        ) return true
        if (Regex("""^(?:일시불|할부|승인|취소|결제|사용|출금|구매|알림|안내|완료)+$""").matches(compact)) return true
        return false
    }

    /** 금액 뒤에 붙은 "스타벅스 일시불" 같은 부분에서 가맹점만 꺼낸다. */
    fun merchantAfterAmount(text: String, amountEnd: Int): String? {
        if (amountEnd + 1 >= text.length) return null
        var after = text.substring(amountEnd + 1).trimStart(' ', ':', '：', '-', ',', '.', ')', ']', '}')
        for (particle in listOf("을 ", "를 ", "이 ", "가 ", "은 ", "는 ")) {
            if (after.startsWith(particle)) {
                after = after.removePrefix(particle).trimStart()
                break
            }
        }
        val stop = Regex(
            """\s*(?:\d{1,2}\s*개월|일시불|할부|승인|취소|결제|매입|부분취소|해외|체크|신용|포인트|알림|안내|완료|했습니다|했어요|되었|돼요|입니다|\(|\[|부터|에서)"""
        )
        val cut = after.split(stop, limit = 2).firstOrNull().orEmpty()
        val merchant = cleanupMerchant(cut)
        return if (isMeaninglessMerchant(merchant)) null else merchant
    }

    /** 금액 앞쪽 문장에서 카드사·날짜·금액 표시를 걷어내고 가맹점을 찾는다. */
    fun merchantBeforeAmount(text: String, amountStart: Int, removeTitleLines: Boolean = false): String? {
        if (amountStart <= 0) return null
        var s = text.substring(0, amountStart)
        if (removeTitleLines) {
            // 알림 본문 첫 줄에 "결제 완료" 같은 제목이 섞이지 않게 한다.
            val lines = s.lines().filter { it.isNotBlank() }
            s = if (lines.size > 1) lines.drop(1).joinToString(" ") else s
        }
        s = s.replace(Regex("""\[[^\]]*]"""), " ")
        s = s.replace(Regex("""\([^)]*\)?"""), " ")
        s = s.replace(DATE_TIME, " ")
        s = s.replace(FOREIGN_PREFIX, " ")
        s = s.replace(FOREIGN_SUFFIX, " ")
        s = s.replace(Regex("""[가-힣A-Za-z]{2,8}카드"""), " ")
        s = s.replace(Regex("""(?:해외승인|해외|승인|결제|일시불|할부|금액|약|알림|안내|완료|사용|출금|구매)\s*"""), " ")
        s = s.replace(Regex("""(?:Web발신|web발신|MMS|SMS)\s*""", RegexOption.IGNORE_CASE), " ")
        s = s.replace(Regex("""[0-9*:#$%^&+\-=_/\\|~,.;:]+"""), " ")
        s = s.replace(Regex("""\s+"""), " ").trim()
        val merchant = cleanupMerchant(s)
        return if (isMeaninglessMerchant(merchant)) null else merchant
    }

    fun sha256(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { String.format(Locale.US, "%02x", it) }
    }
}
