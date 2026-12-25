package com.mato0115.smartcashbook.parser

import com.mato0115.smartcashbook.data.TransactionEntity
import com.mato0115.smartcashbook.data.TxSource
import com.mato0115.smartcashbook.data.TxType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class DeduplicatorTest {
    private val baseTime = TestTime.millis(2026, 12, 25, 14, 30)

    @Before
    fun setUp() {
        TestTime.useSeoul()
    }

    private fun tx(
        type: String = TxType.EXPENSE,
        amount: Long = 12_000L,
        merchant: String = "스타벅스",
        card: String? = "신한카드",
        occurredAt: Long = baseTime,
        source: String = TxSource.SMS,
        id: Long = 0L,
        category: String = "카페·간식"
    ): TransactionEntity = TransactionEntity(
        id = id,
        type = type,
        amount = amount,
        merchant = merchant,
        category = category,
        card = card,
        occurredAt = occurredAt,
        source = source,
        sources = source,
        fingerprint = "fp-$id-$source"
    )

    @Test
    fun `같은 금액 다른 앱 알림은 몇 분 안에 들어오면 합친다`() {
        val sms = tx(id = 1L, source = TxSource.SMS, merchant = "스타벅스", card = "신한카드")
        val notification = tx(
            source = TxSource.NOTIFICATION,
            merchant = "스타벅스 강남점",
            card = "토스",
            occurredAt = baseTime + 90_000L
        )
        assertTrue(Deduplicator.shouldMerge(notification, sms))
        assertEquals(sms, Deduplicator.findBestMatch(notification, listOf(sms)))
    }

    @Test
    fun `합칠 때 카드사는 더 구체적인 쪽을 남기고 출처를 합친다`() {
        val sms = tx(id = 1L, source = TxSource.SMS, merchant = "스타벅스", card = "신한카드")
        val notification = tx(
            source = TxSource.NOTIFICATION,
            merchant = "스타벅스 강남점",
            card = "토스",
            occurredAt = baseTime + 60_000L
        )
        val merged = Deduplicator.merge(sms, notification)
        assertEquals("스타벅스 강남점", merged.merchant)
        assertEquals("신한카드", merged.card)
        assertEquals("SMS,NOTIFICATION", merged.sources)
        assertEquals("카페·간식", merged.category)
    }

    @Test
    fun `승인과 취소는 같은 금액과 시각이어도 합치지 않는다`() {
        val approval = tx(type = TxType.EXPENSE)
        val cancel = tx(type = TxType.EXPENSE_CANCEL)
        assertFalse(Deduplicator.shouldMerge(cancel, approval))
    }

    @Test
    fun `10분 넘게 차이나면 다른 결제로 본다`() {
        val a = tx(id = 1L)
        val b = tx(occurredAt = baseTime + 11L * 60L * 1000L)
        assertFalse(Deduplicator.shouldMerge(b, a))
    }

    @Test
    fun `금액이 다르면 합치지 않는다`() {
        val a = tx(id = 1L)
        val b = tx(amount = 12_500L)
        assertFalse(Deduplicator.shouldMerge(b, a))
    }

    @Test
    fun `같은 시각 같은 금액이라도 다른 가게면 합치지 않는다`() {
        val a = tx(id = 1L, merchant = "스타벅스")
        val b = tx(merchant = "이마트", occurredAt = baseTime + 60_000L)
        assertFalse(Deduplicator.shouldMerge(b, a))
    }

    @Test
    fun `가게 이름을 못 읽은 알림도 같은 금액이 가까우면 합친다`() {
        val sms = tx(id = 1L, merchant = "스타벅스", card = "신한카드")
        val notification = tx(
            source = TxSource.NOTIFICATION,
            merchant = PaymentParsing.UNKNOWN_MERCHANT,
            card = "토스",
            occurredAt = baseTime + 2L * 60L * 1000L
        )
        assertTrue(Deduplicator.shouldMerge(notification, sms))
    }

    @Test
    fun `하나은행과 하나카드는 같은 카드사 이름으로 비교한다`() {
        assertEquals(1.0, Deduplicator.cardSimilarity("하나은행", "하나카드"), 0.0001)
        assertTrue(Deduplicator.merchantSimilarity("스타벅스", "스타벅스 코리아") >= 0.62)
        assertTrue(Deduplicator.merchantSimilarity("스타벅스", "스타벅스 강남점") >= 0.62)
    }

    @Test
    fun `직접 입력한 내역과 수입은 자동으로 합치지 않는다`() {
        val manual = tx(source = TxSource.MANUAL)
        val sms = tx(source = TxSource.SMS)
        assertFalse(Deduplicator.shouldMerge(sms, manual))

        val incomeA = tx(type = TxType.INCOME, source = TxSource.MANUAL)
        val incomeB = tx(type = TxType.INCOME, source = TxSource.NOTIFICATION, occurredAt = baseTime + 30_000L)
        assertFalse(Deduplicator.shouldMerge(incomeB, incomeA))
    }

    @Test
    fun `취소 알림 두 개는 서로 합칠 수 있다`() {
        val cancelA = tx(type = TxType.EXPENSE_CANCEL, id = 1L, source = TxSource.SMS, merchant = "스타벅스")
        val cancelB = tx(
            type = TxType.EXPENSE_CANCEL,
            source = TxSource.NOTIFICATION,
            merchant = "스타벅스",
            card = "토스",
            occurredAt = baseTime + 40_000L
        )
        assertTrue(Deduplicator.shouldMerge(cancelB, cancelA))
    }
}
