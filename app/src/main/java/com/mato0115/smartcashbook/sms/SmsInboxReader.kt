package com.mato0115.smartcashbook.sms

import android.content.Context
import android.provider.Telephony
import com.mato0115.smartcashbook.data.ImportSummary
import com.mato0115.smartcashbook.data.TransactionRepository
import com.mato0115.smartcashbook.data.TxSource
import com.mato0115.smartcashbook.parser.PaymentParsing
import com.mato0115.smartcashbook.parser.SmsParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** 기기에 저장된 결제 문자를 읽어 장부에 넣는다. 읽은 내용은 휴대폰 밖으로 나가지 않는다. */
object SmsInboxReader {
    private const val MAX_MESSAGES = 3000
    private const val RECHECK_OVERLAP_MS = 24L * 60L * 60L * 1000L

    suspend fun sync(
        context: Context,
        repository: TransactionRepository,
        fullScan: Boolean = false
    ): ImportSummary = withContext(Dispatchers.IO) {
        if (!repository.hasSmsPermission()) {
            return@withContext ImportSummary(error = "문자 읽기 권한이 없습니다. 설정에서 ‘문자 허용’을 눌러 주세요.")
        }
        try {
            val lastScan = repository.lastSmsScanAt
            val since = if (fullScan || lastScan == 0L) 0L else (lastScan - RECHECK_OVERLAP_MS).coerceAtLeast(0L)
            val uri = Telephony.Sms.Inbox.CONTENT_URI
            val projection = arrayOf(
                Telephony.Sms._ID,
                Telephony.Sms.ADDRESS,
                Telephony.Sms.BODY,
                Telephony.Sms.DATE
            )
            val selection = if (since > 0L) "${Telephony.Sms.DATE} > ?" else null
            val selectionArgs = if (since > 0L) arrayOf(since.toString()) else null
            val sort = "${Telephony.Sms.DATE} DESC"

            var scanned = 0
            var parsed = 0
            var inserted = 0
            var merged = 0
            var skipped = 0
            var newestDate = lastScan

            context.contentResolver.query(uri, projection, selection, selectionArgs, sort)?.use { cursor ->
                val addressIndex = cursor.getColumnIndex(Telephony.Sms.ADDRESS)
                val bodyIndex = cursor.getColumnIndex(Telephony.Sms.BODY)
                val dateIndex = cursor.getColumnIndex(Telephony.Sms.DATE)
                if (bodyIndex < 0 || dateIndex < 0) {
                    return@withContext ImportSummary(error = "이 휴대폰에서는 문자함을 읽을 수 없어요.")
                }
                while (cursor.moveToNext() && scanned < MAX_MESSAGES) {
                    scanned++
                    val address = if (addressIndex >= 0) cursor.getString(addressIndex) else null
                    val body = cursor.getString(bodyIndex) ?: continue
                    val date = cursor.getLong(dateIndex)
                    if (date > newestDate) newestDate = date

                    val payment = SmsParser.parse(body, date, address) ?: continue
                    parsed++
                    val fingerprint = SmsParser.fingerprint(address, body, date)
                    val outcome = repository.importParsed(payment, fingerprint, TxSource.SMS)
                    when {
                        outcome.inserted -> inserted++
                        outcome.merged -> merged++
                        else -> skipped++
                    }
                }
            }

            repository.lastSmsScanAt = maxOf(newestDate, System.currentTimeMillis())
            ImportSummary(
                scanned = scanned,
                parsed = parsed,
                inserted = inserted,
                merged = merged,
                skipped = skipped
            )
        } catch (e: SecurityException) {
            ImportSummary(error = "문자 읽기 권한이 없습니다. 설정에서 ‘문자 허용’을 눌러 주세요.")
        } catch (e: Exception) {
            ImportSummary(error = "문자를 읽는 중 문제가 생겼어요: ${PaymentParsing.cleanupMerchant(e.message ?: e.javaClass.simpleName)}")
        }
    }
}
