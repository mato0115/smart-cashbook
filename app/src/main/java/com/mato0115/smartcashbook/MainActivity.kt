package com.mato0115.smartcashbook

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.mato0115.smartcashbook.ui.MainScreen
import com.mato0115.smartcashbook.ui.MainViewModel
import com.mato0115.smartcashbook.ui.SmartCashbookTheme

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SmartCashbookTheme {
                MainScreen(viewModel)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // 설정 화면에서 권한을 켜고 돌아왔을 수 있으니 권한 상태와 새 문자를 다시 확인한다.
        viewModel.onAppResumed()
    }
}
