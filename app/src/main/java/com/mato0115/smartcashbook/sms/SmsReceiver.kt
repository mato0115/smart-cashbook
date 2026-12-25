package com.mato0115.smartcashbook.sms

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import com.mato0115.smartcashbook.SmartCashbookApp
import com.mato0115.smartcashbook.data.TxSource
import com.mato0115.smartcashbook.parser.SmsParser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** 새 결제 문자가 오면 바로 파싱해 장부에 넣는다. */
class SmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        val app = context.applicationContext as? SmartCashbookApp ?: return
        if (!app.repository.hasSmsPermission()) return

        val pendingResult = goAsync()
        val repository = app.repository
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val parts = Telephony.Sms.Intents.getMessagesFromIntent(intent) ?: return@launch
                if (parts.isEmpty()) return@launch
                val sender = parts.firstOrNull()?.originatingAddress
                val body = parts.joinToString("") { it.displayMessageBody ?: it.messageBody ?: "" }
                if (body.isBlank()) return@launch
                val timestamp = parts.maxOfOrNull { it.timestampMillis } ?: System.currentTimeMillis()
                val parsed = SmsParser.parse(body, timestamp, sender) ?: return@launch
                val fingerprint = SmsParser.fingerprint(sender, body, timestamp)
                repository.importParsed(parsed, fingerprint, TxSource.SMS)
            } catch (_: Exception) {
                // 문자 하나가 실패해도 다른 문자 처리에 영향이 없게 조용히 넘긴다.
            } finally {
                pendingResult.finish()
            }
        }
    }
}
