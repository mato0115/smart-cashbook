package com.mato0115.smartcashbook.notification

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.mato0115.smartcashbook.SmartCashbookApp
import com.mato0115.smartcashbook.data.TxSource
import com.mato0115.smartcashbook.parser.NotificationParser
import com.mato0115.smartcashbook.parser.PaymentParsing
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * 토스·은행·카드 앱의 결제 알림을 읽어 장부에 넣는다.
 * 사용자가 [설정 → 알림 접근]에서 이 앱을 켜야만 동작한다.
 */
class PaymentNotificationListener : NotificationListenerService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        try {
            handleNotification(sbn)
        } catch (_: Exception) {
            // 알림 하나가 이상해도 서비스는 계속 동작해야 한다.
        }
    }

    private fun handleNotification(sbn: StatusBarNotification) {
        val app = applicationContext as? SmartCashbookApp ?: return
        if (sbn.packageName == packageName) return
        val notification = sbn.notification ?: return
        if ((notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return
        // 음악·내비게이션 같은 계속 떠 있는 알림은 건너뛴다.
        if (!sbn.isClearable) return

        val label = appLabel(sbn.packageName) ?: return
        if (!FinanceAppFilter.isFinanceApp(sbn.packageName, label)) return

        val extras = notification.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val textParts = mutableListOf<String>()
        extras.getCharSequence(Notification.EXTRA_TEXT)?.let { textParts += it.toString() }
        extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.let { textParts += it.toString() }
        extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.let { textParts += it.toString() }
        extras.getCharSequence(Notification.EXTRA_SUMMARY_TEXT)?.let { textParts += it.toString() }
        extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)?.forEach { line ->
            if (line != null) textParts += line.toString()
        }
        val text = textParts.map { it.trim() }.filter { it.isNotEmpty() }.distinct().joinToString("\n")
        if (title.isBlank() && text.isBlank()) return

        val timestamp = if (sbn.postTime > 0L) sbn.postTime else System.currentTimeMillis()
        val parsed = NotificationParser.parse(label, title, text, timestamp) ?: return
        val rawKey = "NOTIFICATION|${sbn.packageName}|${sbn.key.orEmpty()}|$timestamp|$title|$text"
        val fingerprint = PaymentParsing.sha256(rawKey)

        scope.launch {
            try {
                app.repository.importParsed(parsed, fingerprint, TxSource.NOTIFICATION)
                app.repository.lastNotificationAt = System.currentTimeMillis()
            } catch (_: Exception) {
            }
        }
    }

    private fun appLabel(packageName: String): String? {
        return try {
            val info = packageManager.getApplicationInfo(packageName, 0)
            packageManager.getApplicationLabel(info).toString()
        } catch (_: Exception) {
            null
        }
    }
}
