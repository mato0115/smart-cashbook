package com.mato0115.smartcashbook.ui

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mato0115.smartcashbook.SmartCashbookApp
import com.mato0115.smartcashbook.data.ImportOutcome
import com.mato0115.smartcashbook.data.ImportSummary
import com.mato0115.smartcashbook.data.TransactionEntity
import com.mato0115.smartcashbook.data.TransactionInput
import com.mato0115.smartcashbook.data.TxSource
import com.mato0115.smartcashbook.ocr.ReceiptImages
import com.mato0115.smartcashbook.ocr.ReceiptOcr
import com.mato0115.smartcashbook.parser.ParsedPayment
import com.mato0115.smartcashbook.parser.ReceiptParser
import com.mato0115.smartcashbook.sms.SmsInboxReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.YearMonth

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application
    private val repository = (application as SmartCashbookApp).repository

    val selectedMonth = MutableStateFlow(YearMonth.now())

    @OptIn(ExperimentalCoroutinesApi::class)
    val monthTransactions: StateFlow<List<TransactionEntity>> = selectedMonth
        .flatMapLatest { yearMonth ->
            val (start, end) = monthBounds(yearMonth)
            repository.observeBetween(start, end)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val totalCount: StateFlow<Int> = repository.observeCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    var smsGranted by mutableStateOf(repository.hasSmsPermission())
        private set
    var notificationGranted by mutableStateOf(repository.hasNotificationAccess())
        private set
    var autoSmsEnabled by mutableStateOf(repository.isAutoSmsEnabled)
        private set
    var isSyncingSms by mutableStateOf(false)
        private set
    var statusMessage by mutableStateOf<String?>(null)
        private set
    var lastSmsScanAt by mutableStateOf(repository.lastSmsScanAt)
        private set
    var lastNotificationAt by mutableStateOf(repository.lastNotificationAt)
        private set
    var lastImportSummary by mutableStateOf<ImportSummary?>(null)
        private set

    var receiptPreview by mutableStateOf<ImageBitmap?>(null)
        private set
    var receiptDraft by mutableStateOf<ReceiptParser.ParsedReceipt?>(null)
        private set
    var receiptBusy by mutableStateOf(false)
        private set
    var receiptError by mutableStateOf<String?>(null)
        private set
    var receiptMessage by mutableStateOf<String?>(null)
        private set

    private var lastAutoSmsSyncAt = 0L

    fun refreshSystemStates() {
        smsGranted = repository.hasSmsPermission()
        notificationGranted = repository.hasNotificationAccess()
        lastSmsScanAt = repository.lastSmsScanAt
        lastNotificationAt = repository.lastNotificationAt
    }

    /** 화면으로 돌아올 때마다 권한 상태를 새로 보고, 허용돼 있으면 새 결제 문자를 살펴본다. */
    fun onAppResumed() {
        refreshSystemStates()
        val now = System.currentTimeMillis()
        if (smsGranted && autoSmsEnabled && !isSyncingSms && now - lastAutoSmsSyncAt > 20_000L) {
            lastAutoSmsSyncAt = now
            syncSms(fullScan = repository.lastSmsScanAt == 0L, userInitiated = false)
        }
    }

    fun onSmsPermissionResult(granted: Boolean) {
        refreshSystemStates()
        if (granted && smsGranted) {
            statusMessage = "문자 권한을 허용했어요. 결제 문자를 살펴보는 중이에요."
            syncSms(fullScan = true, userInitiated = true)
        } else if (!smsGranted) {
            statusMessage = "문자 권한을 허용하지 않으면 결제 문자를 자동으로 기록할 수 없어요."
        }
    }

    fun changeAutoSmsEnabled(enabled: Boolean) {
        repository.isAutoSmsEnabled = enabled
        autoSmsEnabled = enabled
    }

    fun syncSms(fullScan: Boolean, userInitiated: Boolean = true) {
        if (isSyncingSms) return
        if (!repository.hasSmsPermission()) {
            refreshSystemStates()
            statusMessage = "먼저 문자 읽기 권한을 허용해 주세요."
            return
        }
        isSyncingSms = true
        viewModelScope.launch {
            val summary = SmsInboxReader.sync(app, repository, fullScan)
            isSyncingSms = false
            lastImportSummary = summary
            lastSmsScanAt = repository.lastSmsScanAt
            statusMessage = when {
                summary.error != null -> summary.error
                summary.inserted > 0 || summary.merged > 0 -> {
                    val parts = mutableListOf<String>()
                    if (summary.inserted > 0) parts += "새로 ${summary.inserted}건"
                    if (summary.merged > 0) parts += "겹친 결제 ${summary.merged}건 합침"
                    "결제 문자에서 ${parts.joinToString(", ")}을 장부에 반영했어요."
                }
                userInitiated -> "결제 문자 ${summary.scanned}개를 확인했지만 새로 추가할 내역은 없었어요."
                else -> null
            }
        }
    }

    fun selectMonth(yearMonth: YearMonth) {
        selectedMonth.value = yearMonth
    }

    fun previousMonth() {
        selectedMonth.value = selectedMonth.value.minusMonths(1)
    }

    fun nextMonth() {
        selectedMonth.value = selectedMonth.value.plusMonths(1)
    }

    fun goToCurrentMonth() {
        selectedMonth.value = YearMonth.now()
    }

    fun saveTransaction(
        input: TransactionInput,
        editing: TransactionEntity? = null,
        isOcr: Boolean = false,
        onDone: (ImportOutcome) -> Unit = {}
    ) {
        viewModelScope.launch {
            val outcome = when {
                editing != null -> repository.updateTransaction(editing, input)
                isOcr -> repository.saveOcr(
                    ParsedPayment(
                        type = input.type,
                        amount = input.amount,
                        merchant = input.merchant,
                        card = input.card,
                        category = input.category,
                        occurredAt = input.occurredAt,
                        memo = input.memo,
                        needsReview = false
                    )
                )
                else -> repository.saveManual(input)
            }
            statusMessage = when {
                editing != null -> "내역을 수정했어요."
                isOcr && outcome.merged -> "이미 장부에 있던 결제와 겹쳐서 한 건으로 합쳤어요."
                isOcr -> "영수증을 장부에 추가했어요."
                else -> "장부에 추가했어요."
            }
            if (isOcr) {
                receiptDraft = null
                receiptPreview = null
                receiptError = null
                receiptMessage = if (outcome.merged) "이미 장부에 있던 결제와 합쳤어요." else "영수증을 장부에 추가했어요."
            }
            onDone(outcome)
        }
    }

    fun deleteTransaction(id: Long, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteTransaction(id)
            statusMessage = "내역을 삭제했어요."
            onDone()
        }
    }

    /** 카메라로 찍거나 사진에서 고른 영수증을 읽는다. 사진과 글자는 기기 안에서만 처리된다. */
    fun processReceiptImage(uri: Uri) {
        receiptBusy = true
        receiptError = null
        receiptMessage = null
        receiptDraft = null
        receiptPreview = null
        viewModelScope.launch {
            receiptPreview = withContext(Dispatchers.IO) {
                ReceiptImages.loadPreview(app, uri)
            }
            val result = ReceiptOcr.recognize(app, uri)
            result.onSuccess { text ->
                if (text.isBlank()) {
                    receiptError = "영수증에서 글자를 찾지 못했어요. 밝은 곳에서 영수증 전체가 보이게 다시 찍어 주세요."
                } else {
                    val parsed = ReceiptParser.parse(text)
                    receiptDraft = parsed
                    receiptMessage = "영수증 글자를 읽었어요. 내용이 맞는지 확인하고 저장해 주세요."
                }
            }.onFailure { error ->
                receiptError = "영수증을 읽지 못했어요: ${error.message ?: "다시 시도해 주세요."}"
            }
            receiptBusy = false
        }
    }

    fun clearReceipt() {
        receiptPreview = null
        receiptDraft = null
        receiptError = null
        receiptMessage = null
        receiptBusy = false
    }

    fun clearStatusMessage() {
        statusMessage = null
    }
}
