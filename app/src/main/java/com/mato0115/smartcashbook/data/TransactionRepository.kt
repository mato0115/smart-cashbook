package com.mato0115.smartcashbook.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.room.withTransaction
import com.mato0115.smartcashbook.parser.Deduplicator
import com.mato0115.smartcashbook.parser.ParsedPayment
import kotlinx.coroutines.flow.Flow
import java.util.UUID

class TransactionRepository(context: Context) {
    private val appContext = context.applicationContext
    private val db = AppDatabase.get(appContext)
    private val dao = db.appDao()
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun observeBetween(start: Long, end: Long): Flow<List<TransactionEntity>> = dao.observeBetween(start, end)

    fun observeCount(): Flow<Int> = dao.observeCount()

    suspend fun getById(id: Long): TransactionEntity? = dao.getById(id)

    fun hasSmsPermission(): Boolean =
        ContextCompat.checkSelfPermission(appContext, Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED

    fun hasNotificationAccess(): Boolean =
        NotificationManagerCompat.getEnabledListenerPackages(appContext).contains(appContext.packageName)

    var lastSmsScanAt: Long
        get() = prefs.getLong(KEY_LAST_SMS_SCAN, 0L)
        set(value) = prefs.edit().putLong(KEY_LAST_SMS_SCAN, value).apply()

    var isAutoSmsEnabled: Boolean
        get() = prefs.getBoolean(KEY_AUTO_SMS, true)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_SMS, value).apply()

    var lastNotificationAt: Long
        get() = prefs.getLong(KEY_LAST_NOTIFICATION, 0L)
        set(value) = prefs.edit().putLong(KEY_LAST_NOTIFICATION, value).apply()

    /**
     * 문자/알림/영수증에서 뽑은 결제를 저장한다.
     * 같은 결제가 다른 경로로 이미 있으면 새 행을 만들지 않고 기존 기록에 조용히 합친다.
     */
    suspend fun importParsed(parsed: ParsedPayment, fingerprint: String, source: String): ImportOutcome {
        val now = System.currentTimeMillis()
        return db.withTransaction {
            if (dao.isProcessed(fingerprint)) return@withTransaction ImportOutcome.SKIPPED

            val incoming = TransactionEntity(
                type = parsed.type,
                amount = parsed.amount,
                merchant = parsed.merchant.trim().ifEmpty { "가맹점 미상" },
                category = Categories.normalize(parsed.type, parsed.category),
                card = parsed.card?.trim()?.ifEmpty { null },
                memo = parsed.memo?.trim()?.ifEmpty { null },
                occurredAt = parsed.occurredAt,
                source = source,
                sources = source,
                fingerprint = fingerprint,
                needsReview = parsed.needsReview,
                createdAt = now
            )

            val canMerge = parsed.amount > 0L &&
                (parsed.type == TxType.EXPENSE || parsed.type == TxType.EXPENSE_CANCEL)
            val candidates = if (canMerge) {
                dao.findMergeCandidates(
                    type = parsed.type,
                    amount = parsed.amount,
                    start = parsed.occurredAt - Deduplicator.WINDOW_MS,
                    end = parsed.occurredAt + Deduplicator.WINDOW_MS,
                    center = parsed.occurredAt
                )
            } else {
                emptyList()
            }

            val match = Deduplicator.findBestMatch(incoming, candidates)
            val outcome: ImportOutcome
            if (match != null) {
                val merged = Deduplicator.merge(match, incoming)
                dao.updateTransaction(merged)
                dao.insertProcessed(ProcessedEventEntity(fingerprint, merged.id, now))
                outcome = ImportOutcome(inserted = false, merged = true, txId = merged.id)
            } else {
                val id = dao.insertTransaction(incoming)
                if (id == -1L) {
                    dao.insertProcessed(ProcessedEventEntity(fingerprint, -1L, now))
                    outcome = ImportOutcome.SKIPPED
                } else {
                    dao.insertProcessed(ProcessedEventEntity(fingerprint, id, now))
                    outcome = ImportOutcome(inserted = true, merged = false, txId = id)
                }
            }
            outcome
        }
    }

    suspend fun saveManual(input: TransactionInput): ImportOutcome {
        val now = System.currentTimeMillis()
        val entity = TransactionEntity(
            type = input.type,
            amount = input.amount,
            merchant = input.merchant.trim().ifEmpty { "내용 없음" },
            category = Categories.normalize(input.type, input.category),
            card = input.card?.trim()?.ifEmpty { null },
            memo = input.memo?.trim()?.ifEmpty { null },
            occurredAt = input.occurredAt,
            source = TxSource.MANUAL,
            sources = TxSource.MANUAL,
            fingerprint = "manual-${UUID.randomUUID()}",
            needsReview = false,
            createdAt = now
        )
        val id = dao.insertTransaction(entity)
        return ImportOutcome(inserted = id != -1L, merged = false, txId = id)
    }

    suspend fun saveOcr(parsed: ParsedPayment): ImportOutcome {
        val fingerprint = "ocr-${UUID.randomUUID()}"
        return importParsed(parsed, fingerprint, TxSource.OCR)
    }

    suspend fun updateTransaction(existing: TransactionEntity, input: TransactionInput): ImportOutcome {
        val updated = existing.copy(
            type = input.type,
            amount = input.amount,
            merchant = input.merchant.trim().ifEmpty { "내용 없음" },
            category = Categories.normalize(input.type, input.category),
            card = input.card?.trim()?.ifEmpty { null },
            memo = input.memo?.trim()?.ifEmpty { null },
            occurredAt = input.occurredAt,
            needsReview = false
        )
        dao.updateTransaction(updated)
        return ImportOutcome(inserted = false, merged = false, txId = updated.id)
    }

    suspend fun deleteTransaction(id: Long) = dao.deleteById(id)

    companion object {
        private const val PREFS_NAME = "smart_cashbook_prefs"
        private const val KEY_LAST_SMS_SCAN = "last_sms_scan_at"
        private const val KEY_AUTO_SMS = "auto_sms_enabled"
        private const val KEY_LAST_NOTIFICATION = "last_notification_at"
    }
}
