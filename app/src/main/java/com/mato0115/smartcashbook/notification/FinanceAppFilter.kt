package com.mato0115.smartcashbook.notification

import java.util.Locale

/** 결제 알림을 읽을 금융 앱인지 판별한다. 모든 앱의 알림을 다 뒤지지 않기 위한 1차 거름망이다. */
object FinanceAppFilter {
    private val KNOWN_PACKAGES = setOf(
        "viva.republica.toss",
        "com.kbstar.kbb",
        "com.shinhan.sbanking",
        "com.shinhan.smartcaremgr",
        "com.hanabank.ebk.channel.android.hananbank",
        "com.wooribank.smart.npib",
        "com.kakaobank.channel",
        "com.kbcard.kbkookmincard",
        "com.shinhancard.smartshinhan",
        "com.samsungcard.members",
        "com.hyundaicard.appcard",
        "com.lottecard.lca",
        "com.kakaopay.app",
        "com.naverfin.payapp"
    )

    private val PACKAGE_HINTS = listOf("toss", "card", "bank", "pay", "kbstar", "shinhan", "hyundai", "samsungcard", "lottecard")
    private val LABEL_HINTS = listOf(
        "토스", "카드", "은행", "뱅크", "페이", "pay", "bank", "card",
        "신한", "삼성", "현대", "국민", "하나", "롯데", "우리", "농협", "bc"
    )

    fun isFinanceApp(packageName: String, appLabel: String): Boolean {
        val pkg = packageName.lowercase(Locale.US)
        if (pkg in KNOWN_PACKAGES) return true
        if (PACKAGE_HINTS.any { pkg.contains(it) }) return true
        val label = appLabel.lowercase(Locale.KOREA)
        return LABEL_HINTS.any { label.contains(it) }
    }
}
