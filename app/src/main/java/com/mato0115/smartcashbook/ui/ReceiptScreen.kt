package com.mato0115.smartcashbook.ui

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.mato0115.smartcashbook.data.Categories
import com.mato0115.smartcashbook.data.TransactionInput
import com.mato0115.smartcashbook.data.TxType
import com.mato0115.smartcashbook.ocr.ReceiptImages
import com.mato0115.smartcashbook.parser.ReceiptParser

@Composable
fun ReceiptScreen(viewModel: MainViewModel) {
    val context = LocalContext.current
    var pendingUri by rememberSaveable { mutableStateOf<String?>(null) }

    val takePictureLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        val uriString = pendingUri
        pendingUri = null
        if (success && uriString != null) {
            viewModel.processReceiptImage(Uri.parse(uriString))
        }
    }

    val pickImageLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) viewModel.processReceiptImage(uri)
    }

    val onTakePhoto: () -> Unit = {
        try {
            val uri = ReceiptImages.createCaptureUri(context)
            pendingUri = uri.toString()
            takePictureLauncher.launch(uri)
        } catch (e: Exception) {
            Toast.makeText(
                context,
                "카메라를 열 수 없어요. 사진 고르기로 영수증 사진을 선택해 보세요.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        ScreenHeader("영수증으로 기록", "영수증을 찍으면 금액과 가게 이름을 읽어 장부에 넣어요.")

        InfoBanner(
            "영수증 전체가 잘 보이게 밝은 곳에서 찍어 주세요. 사진과 글자는 휴대폰 안에서만 읽고 밖으로 보내지 않아요."
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = onTakePhoto,
                enabled = !viewModel.receiptBusy,
                modifier = Modifier.weight(1f).height(64.dp),
                shape = RoundedCornerShape(18.dp)
            ) {
                Icon(Icons.Filled.CameraAlt, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("영수증 찍기")
            }
            OutlinedButton(
                onClick = { pickImageLauncher.launch("image/*") },
                enabled = !viewModel.receiptBusy,
                modifier = Modifier.weight(1f).height(64.dp),
                shape = RoundedCornerShape(18.dp)
            ) {
                Icon(Icons.Filled.PhotoLibrary, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("사진 고르기")
            }
        }

        if (viewModel.receiptBusy) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = CardSurface)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(30.dp), strokeWidth = 3.dp)
                    Spacer(Modifier.width(14.dp))
                    Text("영수증 글자를 읽는 중이에요. 잠시만 기다려 주세요.", style = MaterialTheme.typography.bodyLarge)
                }
            }
        }

        viewModel.receiptError?.let { error ->
            ErrorBanner(error)
        }

        viewModel.receiptPreview?.let { preview ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = CardSurface)
            ) {
                Image(
                    bitmap = preview,
                    contentDescription = "읽고 있는 영수증 사진",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 280.dp)
                        .clip(RoundedCornerShape(18.dp))
                )
            }
        }

        viewModel.receiptDraft?.let { draft ->
            ReceiptDraftForm(draft = draft, viewModel = viewModel)
        }

        if (!viewModel.receiptBusy && !viewModel.receiptMessage.isNullOrBlank()) {
            InfoBanner(viewModel.receiptMessage.orEmpty())
            if (viewModel.receiptDraft == null) {
                TextButton(onClick = viewModel::clearReceipt) { Text("확인") }
            }
        }

        if (viewModel.receiptDraft == null && !viewModel.receiptBusy && viewModel.receiptMessage == null) {
            InfoBanner("인식 결과는 저장하기 전에 화면에서 금액과 가게 이름을 고칠 수 있어요.")
        }
    }
}

@Composable
private fun ReceiptDraftForm(draft: ReceiptParser.ParsedReceipt, viewModel: MainViewModel) {
    val initialCategory = if (draft.category in Categories.EXPENSE) draft.category else Categories.DEFAULT
    var amountText by rememberSaveable(draft) { mutableStateOf(draft.amount?.toString() ?: "") }
    var merchant by rememberSaveable(draft) { mutableStateOf(draft.merchant) }
    var dateText by rememberSaveable(draft) { mutableStateOf(formatDateTimeInput(draft.occurredAt)) }
    var card by rememberSaveable(draft) { mutableStateOf(draft.card ?: "") }
    var category by rememberSaveable(draft) { mutableStateOf(initialCategory) }
    var memo by rememberSaveable(draft) {
        mutableStateOf(if (draft.amount == null) "영수증 사진 · 금액을 확인해 주세요" else "영수증 사진")
    }
    var error by rememberSaveable(draft) { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("읽은 내용 확인", style = MaterialTheme.typography.titleLarge)
        if (draft.amount == null) {
            ErrorBanner("금액을 읽지 못했어요. 영수증을 보고 금액을 직접 적어 주세요.")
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
            label = { Text("가게 이름") },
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

        OutlinedTextField(
            value = card,
            onValueChange = { card = it.take(30) },
            label = { Text("카드 (선택)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Text("분류", style = MaterialTheme.typography.titleSmall)
        CategorySelector(
            categories = Categories.EXPENSE,
            selected = category,
            onSelect = { category = it }
        )

        OutlinedTextField(
            value = memo,
            onValueChange = { memo = it.take(120) },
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
                    merchant.isBlank() -> error = "가게 이름을 적어 주세요."
                    occurredAt == null -> error = "날짜와 시간을 ‘2026-12-25 14:30’처럼 적어 주세요."
                    else -> {
                        error = null
                        viewModel.saveTransaction(
                            input = TransactionInput(
                                type = TxType.EXPENSE,
                                amount = amount,
                                merchant = merchant.trim(),
                                category = category,
                                card = card.trim().ifEmpty { null },
                                memo = memo.trim().ifEmpty { null },
                                occurredAt = occurredAt
                            ),
                            isOcr = true
                        )
                    }
                }
            },
            modifier = Modifier.fillMaxWidth().height(64.dp),
            shape = RoundedCornerShape(18.dp)
        ) {
            Text("장부에 저장하기")
        }

        TextButton(
            onClick = { viewModel.clearReceipt() },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("이 사진 버리기")
        }
    }
}
