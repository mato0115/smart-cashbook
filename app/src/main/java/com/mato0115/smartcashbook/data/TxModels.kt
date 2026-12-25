package com.mato0115.smartcashbook.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

object TxType {
    const val EXPENSE = "EXPENSE"
    const val INCOME = "INCOME"
    const val EXPENSE_CANCEL = "EXPENSE_CANCEL"
}

object TxSource {
    const val SMS = "SMS"
    const val NOTIFICATION = "NOTIFICATION"
    const val OCR = "OCR"
    const val MANUAL = "MANUAL"

    fun label(source: String): String = when (source) {
        SMS -> "결제 문자"
        NOTIFICATION -> "결제 알림"
        OCR -> "영수증 사진"
        MANUAL -> "직접 입력"
        else -> source
    }

    fun labelList(sources: String): String = sources
        .split(",")
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinct()
        .joinToString(", ") { label(it) }
}

@Entity(
    tableName = "transactions",
    indices = [Index(value = ["fingerprint"], unique = true)]
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** TxType.EXPENSE, TxType.INCOME, TxType.EXPENSE_CANCEL */
    val type: String,
    /** 원화 금액. 항상 0 이상. 취소도 양수로 저장하고 type으로 구분한다. */
    val amount: Long,
    val merchant: String,
    val category: String,
    val card: String? = null,
    val memo: String? = null,
    /** 결제가 실제로 일어난 시각 (epoch millis) */
    val occurredAt: Long,
    val source: String,
    /** 이 거래로 합쳐진 출처들 (예: "SMS,NOTIFICATION") */
    val sources: String = source,
    val fingerprint: String,
    /** 금액을 확정하지 못한 경우 (예: 원화 금액 없는 해외 승인) */
    val needsReview: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

/** 이미 처리한 문자/알림의 지문. 같은 소스가 다시 들어와도 중복 처리하지 않게 한다. */
@Entity(tableName = "processed_events")
data class ProcessedEventEntity(
    @PrimaryKey val fingerprint: String,
    val txId: Long,
    val processedAt: Long
)

data class TransactionInput(
    val type: String,
    val amount: Long,
    val merchant: String,
    val category: String,
    val card: String?,
    val memo: String?,
    val occurredAt: Long
)

data class ImportOutcome(val inserted: Boolean, val merged: Boolean, val txId: Long) {
    companion object {
        val SKIPPED = ImportOutcome(false, false, -1L)
    }
}

data class ImportSummary(
    val scanned: Int = 0,
    val parsed: Int = 0,
    val inserted: Int = 0,
    val merged: Int = 0,
    val skipped: Int = 0,
    val error: String? = null
) {
    val importedTotal: Int get() = inserted + merged
}
