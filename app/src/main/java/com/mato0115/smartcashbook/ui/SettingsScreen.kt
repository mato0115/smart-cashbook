package com.mato0115.smartcashbook.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun SettingsScreen(
    viewModel: MainViewModel,
    onRequestSms: () -> Unit,
    onOpenNotificationSettings: () -> Unit
) {
    val context = LocalContext.current
    val totalCount by viewModel.totalCount.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        ScreenHeader("설정", "자동 기록과 권한을 여기서 켜고 끌 수 있어요.")

        viewModel.statusMessage?.let { message ->
            StatusBanner(message, onDismiss = viewModel::clearStatusMessage)
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = CardSurface)
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("결제 문자", style = MaterialTheme.typography.titleLarge)
                PermissionStatusRow(
                    title = "문자 읽기 권한",
                    granted = viewModel.smsGranted,
                    actionLabel = if (viewModel.smsGranted) null else "문자 허용",
                    onAction = onRequestSms
                )
                if (!viewModel.smsGranted) {
                    Text(
                        "문자 결제 알림을 읽으려면 문자가 필요해요. ‘문자 허용’을 눌러 나오는 창에서 ‘허용’을 골라 주세요.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedText
                    )
                    TextButton(
                        onClick = {
                            try {
                                val intent = Intent(
                                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    Uri.parse("package:${context.packageName}")
                                )
                                context.startActivity(intent)
                            } catch (_: Exception) {
                                Toast.makeText(context, "휴대폰 설정에서 ‘애플리케이션 → 스마트 가계부 → 권한’을 찾아 주세요.", Toast.LENGTH_LONG).show()
                            }
                        }
                    ) {
                        Text("이미 거절했다면 휴대폰 설정에서 허용하기")
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("앱을 열 때 새 문자 확인", style = MaterialTheme.typography.titleSmall)
                            Text("켜 두면 앱을 열 때마다 새 결제 문자를 살펴봐요.", style = MaterialTheme.typography.bodySmall, color = MutedText)
                        }
                        Switch(
                            checked = viewModel.autoSmsEnabled,
                            onCheckedChange = viewModel::changeAutoSmsEnabled
                        )
                    }
                    Button(
                        onClick = { viewModel.syncSms(fullScan = false) },
                        enabled = !viewModel.isSyncingSms,
                        modifier = Modifier.fillMaxWidth().height(58.dp),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        if (viewModel.isSyncingSms) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                strokeWidth = 2.5.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        } else {
                            Icon(Icons.Filled.Refresh, contentDescription = null)
                        }
                        Spacer(Modifier.width(8.dp))
                        Text("새 결제 문자 확인")
                    }
                    TextButton(
                        onClick = { viewModel.syncSms(fullScan = true) },
                        enabled = !viewModel.isSyncingSms,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("지난 결제 문자 모두 다시 불러오기 (중복은 합쳐요)")
                    }
                    if (viewModel.lastSmsScanAt > 0L) {
                        Text(
                            "마지막 확인: ${formatDateShort(viewModel.lastSmsScanAt)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedText
                        )
                    }
                }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = CardSurface)
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("결제 알림 (토스·은행·카드 앱)", style = MaterialTheme.typography.titleLarge)
                PermissionStatusRow(
                    title = "알림 접근 권한",
                    granted = viewModel.notificationGranted,
                    actionLabel = if (viewModel.notificationGranted) null else "알림 접근 켜기",
                    onAction = onOpenNotificationSettings
                )
                Text(
                    "‘알림 접근 켜기’를 누른 뒤 목록에서 ‘스마트 가계부’를 찾아 스위치를 켜 주세요. 토스·은행·카드 앱의 결제 알림을 읽어 장부에 기록해요.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedText
                )
                if (!viewModel.notificationGranted) {
                    OutlinedButton(
                        onClick = onOpenNotificationSettings,
                        modifier = Modifier.fillMaxWidth().height(54.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text("휴대폰의 알림 접근 설정 열기")
                    }
                }
                if (viewModel.notificationGranted && viewModel.lastNotificationAt > 0L) {
                    Text(
                        "마지막 알림 기록: ${formatDateShort(viewModel.lastNotificationAt)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedText
                    )
                }
                HorizontalDivider(color = SoftGray)
                Text(
                    "같은 결제가 문자·토스·은행 앱·카드 앱에 모두 떠도 금액·시각·가게 이름을 비교해 한 건으로 조용히 합쳐요. 승인과 취소는 다른 내역으로 남겨요.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = CardSurface)
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("저장과 개인정보", style = MaterialTheme.typography.titleLarge)
                Text("지금까지 저장된 내역: ${totalCount}건", style = MaterialTheme.typography.titleSmall)
                Text(
                    "모든 가계부 내용은 이 휴대폰 안에만 저장돼요. 앱은 인터넷으로 내역을 보내지 않고, 앱에 인터넷 권한도 넣지 않았어요.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedText
                )
                Text(
                    "영수증 글자 인식(ML Kit 한국어)도 휴대폰 안에서 처리돼요. 사진은 밖으로 보내지 않아요.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedText
                )
                Text(
                    "문자와 알림은 결제 알림처럼 보이는 것만 골라 읽고, 장부에 필요한 내용만 저장해요.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedText
                )
            }
        }

        InfoBanner("앱을 지우면 저장된 가계부 내용도 함께 지워져요. 중요한 내역은 따로 적어 두시는 것이 좋아요.")
    }
}

@Composable
private fun PermissionStatusRow(
    title: String,
    granted: Boolean,
    actionLabel: String?,
    onAction: () -> Unit
) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = Icons.Filled.CheckCircle,
            contentDescription = null,
            tint = if (granted) PrimaryGreen else ExpenseRed,
            modifier = Modifier.size(28.dp)
        )
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(
                text = if (granted) "허용됨" else "허용되지 않음",
                style = MaterialTheme.typography.bodyMedium,
                color = if (granted) PrimaryGreen else ExpenseRed
            )
        }
        if (!granted && actionLabel != null) {
            Button(
                onClick = onAction,
                modifier = Modifier.height(52.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(actionLabel)
            }
        }
    }
}
