package com.mato0115.smartcashbook.data

object Categories {
    const val OTHER = "기타"
    const val DEFAULT = OTHER

    val EXPENSE: List<String> = listOf(
        "식비",
        "카페·간식",
        "장보기",
        "교통",
        "공과금·관리비",
        "통신",
        "의료·건강",
        "쇼핑",
        "여가·문화",
        "교육",
        "경조사·선물",
        OTHER
    )

    val INCOME: List<String> = listOf(
        "급여",
        "이자·배당",
        "부수입",
        "환급",
        OTHER
    )

    fun forType(type: String): List<String> = if (type == TxType.INCOME) INCOME else EXPENSE

    fun isGeneric(category: String?): Boolean {
        val c = category?.trim().orEmpty()
        return c.isEmpty() || c == OTHER || c == "미분류"
    }

    /** 입력된 카테고리가 해당 유형 목록에 없으면 기타로 보정한다. */
    fun normalize(type: String, category: String?): String {
        val list = forType(type)
        val c = category?.trim().orEmpty()
        return if (c in list) c else if (type == TxType.INCOME) OTHER else if (c.isNotEmpty() && c != "미분류") c else OTHER
    }
}
