package com.mato0115.smartcashbook.ui

import android.Manifest
import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.mato0115.smartcashbook.data.TransactionEntity

@Composable
fun MainScreen(viewModel: MainViewModel) {
    val context = LocalContext.current
    var selectedTab by rememberSaveable { mutableStateOf(0) }
    var editorVisible by remember { mutableStateOf(false) }
    var editingTransaction by remember { mutableStateOf<TransactionEntity?>(null) }

    val smsPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val granted = result[Manifest.permission.READ_SMS] == true
        viewModel.onSmsPermissionResult(granted)
    }

    val requestSmsPermission: () -> Unit = {
        smsPermissionLauncher.launch(
            arrayOf(Manifest.permission.READ_SMS, Manifest.permission.RECEIVE_SMS)
        )
    }

    val openNotificationSettings: () -> Unit = {
        try {
            context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        } catch (_: Exception) {
            Toast.makeText(
                context,
                "알림 접근 설정을 열 수 없어요. 휴대폰 설정에서 ‘알림 접근’을 찾아 주세요.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    if (editorVisible) {
        TransactionEditorScreen(
            initial = editingTransaction,
            onSave = { input ->
                viewModel.saveTransaction(
                    input = input,
                    editing = editingTransaction,
                    isOcr = false
                ) {
                    editorVisible = false
                    editingTransaction = null
                }
            },
            onCancel = {
                editorVisible = false
                editingTransaction = null
            },
            onDelete = editingTransaction?.let { transaction ->
                {
                    viewModel.deleteTransaction(transaction.id) {
                        editorVisible = false
                        editingTransaction = null
                    }
                }
            }
        )
        return
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Filled.AccountBalanceWallet, contentDescription = null) },
                    label = { Text("장부") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Filled.BarChart, contentDescription = null) },
                    label = { Text("통계") }
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Filled.ReceiptLong, contentDescription = null) },
                    label = { Text("영수증") }
                )
                NavigationBarItem(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    icon = { Icon(Icons.Filled.Settings, contentDescription = null) },
                    label = { Text("설정") }
                )
            }
        }
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            when (selectedTab) {
                0 -> HomeScreen(
                    viewModel = viewModel,
                    onAddManual = {
                        editingTransaction = null
                        editorVisible = true
                    },
                    onOpenReceipt = { selectedTab = 2 },
                    onEdit = { transaction ->
                        editingTransaction = transaction
                        editorVisible = true
                    },
                    onRequestSms = requestSmsPermission,
                    onOpenNotificationSettings = openNotificationSettings
                )
                1 -> StatsScreen(viewModel)
                2 -> ReceiptScreen(viewModel)
                else -> SettingsScreen(
                    viewModel = viewModel,
                    onRequestSms = requestSmsPermission,
                    onOpenNotificationSettings = openNotificationSettings
                )
            }
        }
    }
}
