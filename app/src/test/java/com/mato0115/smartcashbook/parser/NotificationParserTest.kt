package com.mato0115.smartcashbook.parser

import com.mato0115.smartcashbook.data.TxType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class NotificationParserTest {
    @Before
    fun setUp() {
        TestTime.useSeoul()
    }

    @Test
    fun `토스 결제 알림을 읽는다`() {
        val timestamp = TestTime.millis(2026, 12, 25, 14, 30)
        val parsed = NotificationParser.parse(
            appLabel = "토스",
            title = "결제 완료",
            text = "스타벅스에서 12,000원을 결제했어요.",
            timestamp = timestamp
        )
        assertNotNull(parsed)
        parsed!!
        assertEquals(TxType.EXPENSE, parsed.type)
        assertEquals(12_000L, parsed.amount)
        assertEquals("스타벅스", parsed.merchant)
        assertEquals("토스", parsed.card)
        assertEquals("카페·간식", parsed.category)
        assertEquals(timestamp, parsed.occurredAt)
    }

    @Test
    fun `하나은행 앱의 카드 승인 알림을 읽는다`() {
        val parsed = NotificationParser.parse(
            appLabel = "하나은행",
            title = "하나카드 승인",
            text = "12,000원 스타벅스 일시불",
            timestamp = TestTime.millis(2026, 12, 25, 14, 32)
        )
        assertNotNull(parsed)
        parsed!!
        assertEquals(12_000L, parsed.amount)
        assertEquals("스타벅스", parsed.merchant)
        assertEquals("하나카드", parsed.card)
        assertEquals("카페·간식", parsed.category)
    }

    @Test
    fun `카드 앱 알림 제목이 가게 이름인 경우`() {
        val parsed = NotificationParser.parse(
            appLabel = "삼성카드",
            title = "이마트",
            text = "45,000원 결제 완료",
            timestamp = TestTime.millis(2026, 12, 25, 10, 0)
        )
        assertNotNull(parsed)
        parsed!!
        assertEquals(45_000L, parsed.amount)
        assertEquals("이마트", parsed.merchant)
        assertEquals("삼성카드", parsed.card)
        assertEquals("장보기", parsed.category)
    }

    @Test
    fun `결제 취소 알림은 취소 타입으로 읽는다`() {
        val parsed = NotificationParser.parse(
            appLabel = "토스",
            title = "결제 취소 안내",
            text = "스타벅스 12,000원 결제가 취소되었어요.",
            timestamp = TestTime.millis(2026, 12, 25, 15, 0)
        )
        assertNotNull(parsed)
        parsed!!
        assertEquals(TxType.EXPENSE_CANCEL, parsed.type)
        assertEquals(12_000L, parsed.amount)
        assertEquals("스타벅스", parsed.merchant)
        assertTrue(parsed.memo.orEmpty().contains("취소"))
    }

    @Test
    fun `송금 알림은 결제로 읽지 않는다`() {
        val parsed = NotificationParser.parse(
            appLabel = "토스",
            title = "송금 완료",
            text = "김철수님에게 50,000원을 보냈어요.",
            timestamp = TestTime.millis(2026, 12, 25, 15, 0)
        )
        assertNull(parsed)
    }

    @Test
    fun `광고성 알림은 제외한다`() {
        val parsed = NotificationParser.parse(
            appLabel = "신한카드",
            title = "혜택 안내",
            text = "이번 달 카드 결제 시 10,000원 캐시백 이벤트",
            timestamp = TestTime.millis(2026, 12, 25, 15, 0)
        )
        assertNull(parsed)
    }

    @Test
    fun `같은 기기에서 온 같은 알림은 같은 지문을 만든다`() {
        val raw = "NOTIFICATION|viva.republica.toss|key|123|제목|본문"
        assertEquals(PaymentParsing.sha256(raw), PaymentParsing.sha256(raw))
        assertFalse(PaymentParsing.sha256(raw).isEmpty())
    }
}
