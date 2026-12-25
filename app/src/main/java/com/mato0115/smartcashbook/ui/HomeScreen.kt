package com.mato0115.smartcashbook.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mato0115.smartcashbook.data.TransactionEntity

@Composable
fun HomeScreen(
    viewModel: MainViewModel,
    onAddManual: () -> Unit,
    onOpenReceipt: () -> Unit,
    onEdit: (TransactionEntity) -> Unit,
    onRequestSms: () -> Unit,
    onOpenNotificationSettings: () -> Unit
) {
    val transactions by viewModel.monthTransactions.collectAsStateWithLifecycle()
    val yearMonth by viewModel.selectedMonth.collectAsStateWithLifecycle()
    val summary = remember(transactions) { summarizeMonth(transactions) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { ScreenHeader("스마트 가계부", "결제 문자와 영수증을 한곳에 모아 둡니다.") }

        if (!viewModel.smsGranted || !viewModel.notificationGranted) {
            item {
                SetupCard(
                    smsGranted = viewModel.smsGranted,
                    notificationGranted = viewModel.notificationGranted,
                    onRequestSms = onRequestSms,
                    onOpenNotificationSettings = onOpenNotificationSettings
                )
            }
        }

        viewModel.statusMessage?.let { message ->
            item { StatusBanner(message, onDismiss = viewModel::clearStatusMessage) }
        }

        item {
            MonthSelector(
                yearMonth = yearMonth,
                onPrevious = viewModel::previousMonth,
                onNext = viewModel::nextMonth,
                onCurrent = viewModel::goToCurrentMonth
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SummaryTile("수입", summary.income, IncomeBlue, Modifier.weight(1f))
                SummaryTile("지출", summary.expense, ExpenseRed, Modifier.weight(1f))
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = PrimaryGreenLight)
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("이번 달 남은 돈", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    Text(
                        text = formatWon(summary.balance),
                        style = MaterialTheme.typography.headlineMedium,
                        color = if (summary.balance >= 0L) PrimaryGreen else ExpenseRed
                    )
                    Text("수입에서 지출을 뺀 금액이에요.", style = MaterialTheme.typography.bodySmall, color = MutedText)
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onAddManual,
                    modifier = Modifier.weight(1f).height(62.dp),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("직접 입력")
                }
                OutlinedButton(
                    onClick = onOpenReceipt,
                    modifier = Modifier.weight(1f).height(62.dp),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Icon(Icons.Filled.CameraAlt, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("영수증 찍기")
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("${yearMonth.monthValue}월 내역 ${transactions.size}건", style = MaterialTheme.typography.titleLarge)
                Text("내역을 누르면 고치거나 지울 수 있어요.", style = MaterialTheme.typography.bodySmall, color = MutedText)
            }
        }

        if (transactions.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = CardSurface)
                ) {
                    Column(modifier = Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("아직 기록된 내역이 없어요.", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "위에서 ‘문자 허용’을 누르면 카드 결제 문자가 자동으로 들어와요.\n영수증 사진을 찍거나 ‘직접 입력’으로 적을 수도 있어요.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MutedText
                        )
                    }
                }
            }
        } else {
            items(items = transactions, key = { it.id }) { transaction ->
                TransactionRow(transaction = transaction, onClick = { onEdit(transaction) })
            }
        }
    }
}

@Composable
private fun SetupCard(
    smsGranted: Boolean,
    notificationGranted: Boolean,
    onRequestSms: () -> Unit,
    onOpenNotificationSettings: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF4D9))
    ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("자동 기록을 켜 볼까요?", style = MaterialTheme.typography.titleLarge)
            if (!smsGranted) {
                SetupRow(
                    icon = Icons.Filled.Sms,
                    title = "결제 문자",
                    description = "카드 결제 문자를 읽어 장부에 자동으로 적어요.",
                    buttonLabel = "문자 허용",
                    onClick = onRequestSms
                )
            }
            if (!smsGranted && !notificationGranted) {
                Spacer(Modifier.height(2.dp))
            }
            if (!notificationGranted) {
                SetupRow(
                    icon = Icons.Filled.Notifications,
                    title = "결제 알림 (토스·은행·카드 앱)",
                    description = "알림 접근을 켜면 앱의 결제 알림도 읽어요. 같은 결제는 한 건으로 합쳐요.",
                    buttonLabel = "알림 접근 켜기",
                    onClick = onOpenNotificationSettings
                )
            }
        }
    }
}

@Composable
private fun SetupRow(
    icon: ImageVector,
    title: String,
    description: String,
    buttonLabel: String,
    onClick: () -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = PrimaryGreen, modifier = Modifier.size(32.dp))
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(description, style = MaterialTheme.typography.bodySmall, color = MutedText)
            Spacer(Modifier.height(4.dp))
            Button(
                onClick = onClick,
                modifier = Modifier.height(50.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text(buttonLabel)
            }
        }
    }
}
