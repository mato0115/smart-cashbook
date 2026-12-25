package com.mato0115.smartcashbook.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ReceiptParserTest {
    @Before
    fun setUp() {
        TestTime.useSeoul()
    }

    @Test
    fun `합계 줄이 있는 영수증에서 금액과 가게와 날짜를 읽는다`() {
        val text = """
            스타벅스 강남점
            서울 강남구 테헤란로 123
            2026-12-25 14:30
            아메리카노 4,500
            카페라떼 5,500
            합계 10,000원
            신용카드 10,000
        """.trimIndent()
        val parsed = ReceiptParser.parse(text, TestTime.millis(2026, 12, 26, 9, 0))
        assertEquals("스타벅스 강남점", parsed.merchant)
        assertEquals(10_000L, parsed.amount)
        assertEquals("카페·간식", parsed.category)
        assertFalse(parsed.needsReview)
        assertEquals(TestTime.millis(2026, 12, 25, 14, 30), parsed.occurredAt)
        assertNull(parsed.card)
    }

    @Test
    fun `합계 표시가 없으면 가장 큰 금액을 고른다`() {
        val text = """
            동네김밥
            2026.12.24
            김밥 3,000
            라면 3,500
            12,000
        """.trimIndent()
        val parsed = ReceiptParser.parse(text, TestTime.millis(2026, 12, 25, 9, 0))
        assertEquals("동네김밥", parsed.merchant)
        assertEquals(12_000L, parsed.amount)
        assertEquals("식비", parsed.category)
        assertEquals(TestTime.millis(2026, 12, 24, 12, 0), parsed.occurredAt)
    }

    @Test
    fun `금액을 못 읽으면 금액 없음으로 표시한다`() {
        val text = "스타벅스\n아메리카노"
        val parsed = ReceiptParser.parse(text, TestTime.millis(2026, 12, 25, 15, 0))
        assertEquals("스타벅스", parsed.merchant)
        assertNull(parsed.amount)
        assertTrue(parsed.needsReview)
        assertEquals("카페·간식", parsed.category)
    }

    @Test
    fun `결제금액 줄을 합계보다 우선한다`() {
        val text = """
            이마트
            2026-12-20
            과세 합계 10,909
            부가세 1,091
            결제금액 12,000원
        """.trimIndent()
        val parsed = ReceiptParser.parse(text, TestTime.millis(2026, 12, 21, 9, 0))
        assertNotNull(parsed.amount)
        assertEquals(12_000L, parsed.amount)
        assertEquals("장보기", parsed.category)
    }
}
