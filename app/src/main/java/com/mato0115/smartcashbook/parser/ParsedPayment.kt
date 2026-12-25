package com.mato0115.smartcashbook.parser

/** 문자/알림/영수증에서 뽑아낸 결제 한 건. */
data class ParsedPayment(
    val type: String,
    val amount: Long,
    val merchant: String,
    val card: String?,
    val category: String,
    val occurredAt: Long,
    val memo: String? = null,
    val needsReview: Boolean = false
)
