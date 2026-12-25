package com.mato0115.smartcashbook.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

private val CHART_COLORS = listOf(
    Color(0xFF1B6B45),
    Color(0xFF2F7D9C),
    Color(0xFFB7791F),
    Color(0xFF8E4B8B),
    Color(0xFFC0503C),
    Color(0xFF51638C),
    Color(0xFF5B8C5A),
    Color(0xFF9C6B3F),
    Color(0xFF6C6C6C)
)

@Composable
fun StatsScreen(viewModel: MainViewModel) {
    val transactions by viewModel.monthTransactions.collectAsStateWithLifecycle()
    val yearMonth by viewModel.selectedMonth.collectAsStateWithLifecycle()
    val summary = remember(transactions) { summarizeMonth(transactions) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { ScreenHeader("통계", "한 달 동안 얼마를 어디에 썼는지 보여 드려요.") }

        item {
            MonthSelector(
                yearMonth = yearMonth,
                onPrevious = viewModel::previousMonth,
                onNext = viewModel::nextMonth,
                onCurrent = viewModel::goToCurrentMonth
            )
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = CardSurface)
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SummaryLine("수입", formatWon(summary.income), IncomeBlue)
                    SummaryLine("지출", formatWon(summary.expense), ExpenseRed)
                    SummaryLine("남은 돈", formatWon(summary.balance), if (summary.balance >= 0L) PrimaryGreen else ExpenseRed)
                }
            }
        }

        item { Text("카테고리별 지출", style = MaterialTheme.typography.titleLarge) }
        if (summary.categories.isEmpty()) {
            item { EmptyStatsCard("이 달에는 지출 내역이 없어요.") }
        } else {
            itemsIndexed(summary.categories) { index, item ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = CardSurface)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        BreakdownBar(
                            label = item.category,
                            amount = item.amount,
                            ratio = item.ratio,
                            color = CHART_COLORS[index % CHART_COLORS.size]
                        )
                    }
                }
            }
        }

        item { Text("카드별 사용액", style = MaterialTheme.typography.titleLarge) }
        if (summary.cards.isEmpty()) {
            item { EmptyStatsCard("이 달에는 카드 사용 내역이 없어요.") }
        } else {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = CardSurface)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        summary.cards.forEach { item ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = item.card,
                                    style = MaterialTheme.typography.titleSmall,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = formatWon(item.amount),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = ExpenseRed
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            InfoBanner("취소된 결제는 지출에서 빼고 계산했어요. 수입은 ‘직접 입력’으로 적을 수 있어요.")
        }
    }
}

@Composable
private fun SummaryLine(label: String, amountText: String, color: Color) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Text(amountText, style = MaterialTheme.typography.titleMedium, color = color)
    }
}

@Composable
private fun EmptyStatsCard(message: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = CardSurface)
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            color = MutedText,
            modifier = Modifier.padding(20.dp)
        )
    }
}
