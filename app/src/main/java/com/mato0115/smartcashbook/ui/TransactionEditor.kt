package com.mato0115.smartcashbook.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.mato0115.smartcashbook.data.Categories
import com.mato0115.smartcashbook.data.TransactionEntity
import com.mato0115.smartcashbook.data.TransactionInput
import com.mato0115.smartcashbook.data.TxSource
import com.mato0115.smartcashbook.data.TxType

@Composable
fun TransactionEditorScreen(
    initial: TransactionEntity?,
    onSave: (TransactionInput) -> Unit,
    onCancel: () -> Unit,
    onDelete: (() -> Unit)? = null
) {
    var type by rememberSaveable { mutableStateOf(initial?.type ?: TxType.EXPENSE) }
    var amountText by rememberSaveable {
        mutableStateOf(initial?.amount?.takeIf { it > 0L }?.toString() ?: "")
    }
    var merchant by rememberSaveable { mutableStateOf(initial?.merchant ?: "") }
    var dateText by rememberSaveable {
        mutableStateOf(formatDateTimeInput(initial?.occurredAt ?: System.currentTimeMillis()))
    }
    var card by rememberSaveable { mutableStateOf(initial?.card ?: "") }
    var category by rememberSaveable {
        val initialCategory = initial?.let { tx ->
            tx.category.takeIf { it in Categories.forType(tx.type) }
        }
        mutableStateOf(initialCategory ?: Categories.forType(initial?.type ?: TxType.EXPENSE).first())
    }
    var memo by rememberSaveable { mutableStateOf(initial?.memo ?: "") }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var showDeleteDialog by rememberSaveable { mutableStateOf(false) }

    BackHandler { onCancel() }

    val typeOptions = buildList {
        add(TxType.EXPENSE)
        add(TxType.INCOME)
        if (initial?.type == TxType.EXPENSE_CANCEL) add(TxType.EXPENSE_CANCEL)
    }

    Surface(
        modifier = Modifier.fillMaxSize().safeDrawingPadding(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onCancel, modifier = Modifier.size(56.dp)) {
                    Icon(Icons.Filled.ChevronLeft, contentDescription = "뒤로", modifier = Modifier.size(38.dp))
                }
                Spacer(Modifier.width(4.dp))
                Text(
                    text = if (initial == null) "내역 추가" else "내역 수정",
                    style = MaterialTheme.typography.headlineSmall
                )
            }

            if (initial != null) {
                Text(
                    "들어온 곳: ${TxSource.labelList(initial.sources)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedText
                )
            }

            Text("종류", style = MaterialTheme.typography.titleSmall)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                typeOptions.forEach { option ->
                    SelectChip(
                        label = typeLabel(option),
                        selected = type == option,
                        onClick = {
                            if (type != option) {
                                type = option
                                if (category !in Categories.forType(option)) {
                                    category = Categories.forType(option).first()
                                }
                            }
                        }
                    )
                }
            }

            OutlinedTextField(
                value = amountText,
                onValueChange = { value -> amountText = value.filter { it.isDigit() || it == ',' }.take(14) },
                label = { Text("금액 (원)") },
                leadingIcon = { Text("₩", style = MaterialTheme.typography.titleLarge) },
                textStyle = MaterialTheme.typography.titleLarge,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = merchant,
                onValueChange = { merchant = it.take(40) },
                label = { Text(if (type == TxType.INCOME) "받은 곳 / 내용" else "가게 이름 / 내용") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = dateText,
                onValueChange = { dateText = it.take(20) },
                label = { Text("날짜와 시간") },
                supportingText = { Text("예: 2026-12-25 14:30") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { dateText = formatDateTimeInput(System.currentTimeMillis()) },
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("지금")
                }
                OutlinedButton(
                    onClick = { dateText = formatDateTimeInput(System.currentTimeMillis() - 24L * 60L * 60L * 1000L) },
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("어제")
                }
            }

            OutlinedTextField(
                value = card,
                onValueChange = { card = it.take(30) },
                label = { Text("카드 / 방법 (선택)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Text("분류", style = MaterialTheme.typography.titleSmall)
            CategorySelector(
                categories = Categories.forType(type),
                selected = category,
                onSelect = { category = it }
            )

            OutlinedTextField(
                value = memo,
                onValueChange = { memo = it.take(150) },
                label = { Text("메모 (선택)") },
                modifier = Modifier.fillMaxWidth()
            )

            if (error != null) {
                ErrorBanner(error.orEmpty())
            }

            Button(
                onClick = {
                    val amount = parseAmountInput(amountText)
                    val occurredAt = parseDateTimeInput(dateText)
                    when {
                        amount == null -> error = "금액을 숫자로 적어 주세요."
                        merchant.isBlank() -> error = "가게 이름이나 내용을 적어 주세요."
                        occurredAt == null -> error = "날짜와 시간을 ‘2026-12-25 14:30’처럼 적어 주세요."
                        else -> {
                            error = null
                            onSave(
                                TransactionInput(
                                    type = type,
                                    amount = amount,
                                    merchant = merchant.trim(),
                                    category = category,
                                    card = card.trim().ifEmpty { null },
                                    memo = memo.trim().ifEmpty { null },
                                    occurredAt = occurredAt
                                )
                            )
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth().height(64.dp),
                shape = RoundedCornerShape(18.dp)
            ) {
                Text("저장하기")
            }

            if (initial != null && onDelete != null) {
                OutlinedButton(
                    onClick = { showDeleteDialog = true },
                    modifier = Modifier.fillMaxWidth().height(58.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = ExpenseRed)
                ) {
                    Text("이 내역 삭제하기")
                }
            }
        }
    }

    if (showDeleteDialog && onDelete != null) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("이 내역을 삭제할까요?") },
            text = { Text("삭제한 내역은 되돌릴 수 없어요.") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteDialog = false
                        onDelete()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ExpenseRed)
                ) {
                    Text("삭제")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text("취소")
                }
            }
        )
    }
}
