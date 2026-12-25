package com.mato0115.smartcashbook.parser

import com.mato0115.smartcashbook.data.TxType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class SmsParserTest {
    @Before
    fun setUp() {
        TestTime.useSeoul()
    }

    @Test
    fun `신한카드 기본 결제 문자를 읽는다`() {
        val timestamp = TestTime.millis(2026, 12, 25, 14, 31)
        val parsed = SmsParser.parse(
            "[신한카드] 12/25 14:30 12,000원 스타벅스 일시불",
            timestamp
        )
        assertNotNull(parsed)
        parsed!!
        assertEquals(TxType.EXPENSE, parsed.type)
        assertEquals(12_000L, parsed.amount)
        assertEquals("스타벅스", parsed.merchant)
        assertEquals("신한카드", parsed.card)
        assertEquals("카페·간식", parsed.category)
        assertFalse(parsed.needsReview)
        assertEquals(TestTime.millis(2026, 12, 25, 14, 30), parsed.occurredAt)
    }

    @Test
    fun `웹발신 KB국민카드 연도 포함 문자`() {
        val timestamp = TestTime.millis(2026, 12, 24, 9, 6)
        val parsed = SmsParser.parse(
            "[Web발신] KB국민카드(1234) 2026-12-24 09:05 45,000원 이마트 일시불 승인",
            timestamp
        )
        assertNotNull(parsed)
        parsed!!
        assertEquals(45_000L, parsed.amount)
        assertEquals("이마트", parsed.merchant)
        assertEquals("KB국민카드", parsed.card)
        assertEquals("장보기", parsed.category)
        assertEquals(TestTime.millis(2026, 12, 24, 9, 5), parsed.occurredAt)
    }

    @Test
    fun `삼성카드 편의점 결제`() {
        val timestamp = TestTime.millis(2026, 12, 25, 8, 11)
        val parsed = SmsParser.parse(
            "삼성카드 12/25 08:10 3,500원 GS25 일시불 승인",
            timestamp
        )
        assertNotNull(parsed)
        parsed!!
        assertEquals(3_500L, parsed.amount)
        assertEquals("GS25", parsed.merchant)
        assertEquals("삼성카드", parsed.card)
        assertEquals("장보기", parsed.category)
    }

    @Test
    fun `취소 문자는 승인과 다른 타입으로 읽는다`() {
        val timestamp = TestTime.millis(2026, 12, 25, 11, 1)
        val parsed = SmsParser.parse(
            "현대카드 12/25 11:00 12,000원 스타벅스 일시불 취소",
            timestamp
        )
        assertNotNull(parsed)
        parsed!!
        assertEquals(TxType.EXPENSE_CANCEL, parsed.type)
        assertEquals(12_000L, parsed.amount)
        assertEquals("스타벅스", parsed.merchant)
        assertEquals("현대카드", parsed.card)
        assertTrue(parsed.memo.orEmpty().contains("취소"))
    }

    @Test
    fun `할부 개월 수를 메모에 남긴다`() {
        val timestamp = TestTime.millis(2026, 12, 20, 13, 1)
        val parsed = SmsParser.parse(
            "[롯데카드] 12/20 13:00 1,200,000원 하이마트 12개월 할부",
            timestamp
        )
        assertNotNull(parsed)
        parsed!!
        assertEquals(1_200_000L, parsed.amount)
        assertEquals("하이마트", parsed.merchant)
        assertEquals("롯데카드", parsed.card)
        assertEquals("쇼핑", parsed.category)
        assertTrue(parsed.memo.orEmpty().contains("12개월 할부"))
    }

    @Test
    fun `원화 금액이 없는 해외 승인은 금액 확인 필요로 남긴다`() {
        val timestamp = TestTime.millis(2026, 12, 25, 14, 31)
        val parsed = SmsParser.parse(
            "[신한카드] 12/25 14:30 해외승인 USD 12.34 AMAZON",
            timestamp
        )
        assertNotNull(parsed)
        parsed!!
        assertEquals(0L, parsed.amount)
        assertTrue(parsed.needsReview)
        assertEquals("AMAZON", parsed.merchant)
        assertTrue(parsed.memo.orEmpty().contains("USD 12.34"))
    }

    @Test
    fun `해외 승인에 원화 환산 금액이 있으면 그 금액을 쓴다`() {
        val timestamp = TestTime.millis(2026, 12, 25, 14, 31)
        val parsed = SmsParser.parse(
            "[하나카드] 12/25 14:30 해외승인 USD 25.00 AMAZON (약 33,000원)",
            timestamp
        )
        assertNotNull(parsed)
        parsed!!
        assertEquals(33_000L, parsed.amount)
        assertFalse(parsed.needsReview)
        assertEquals("AMAZON", parsed.merchant)
        assertEquals("하나카드", parsed.card)
        assertTrue(parsed.memo.orEmpty().contains("USD 25.00"))
    }

    @Test
    fun `은행 입금 문자는 카드 결제로 읽지 않는다`() {
        val timestamp = TestTime.millis(2026, 12, 25, 14, 31)
        assertNull(
            SmsParser.parse("[국민은행] 12/25 14:30 1,000,000원 입금", timestamp)
        )
    }

    @Test
    fun `홍보 문자는 제외한다`() {
        val timestamp = TestTime.millis(2026, 12, 25, 14, 31)
        assertNull(
            SmsParser.parse("[신한카드] 12/25 14:30 50,000원 캐시백 이벤트 수신거부", timestamp)
        )
    }

    @Test
    fun `연말에 받은 12월 31일 문자는 전년도 결제로 본다`() {
        val timestamp = TestTime.millis(2026, 1, 1, 0, 10)
        val parsed = SmsParser.parse(
            "[신한카드] 12/31 23:50 12,000원 스타벅스 일시불",
            timestamp
        )
        assertNotNull(parsed)
        assertEquals(TestTime.millis(2025, 12, 31, 23, 50), parsed!!.occurredAt)
    }

    @Test
    fun `같은 문자는 같은 지문을 만든다`() {
        val a = SmsParser.fingerprint("1588-1234", "본문", 1234L)
        val b = SmsParser.fingerprint("1588-1234", "본문", 1234L)
        val c = SmsParser.fingerprint("1588-1234", "다른 본문", 1234L)
        assertEquals(a, b)
        assertTrue(a != c)
        assertEquals(64, a.length)
    }
}
