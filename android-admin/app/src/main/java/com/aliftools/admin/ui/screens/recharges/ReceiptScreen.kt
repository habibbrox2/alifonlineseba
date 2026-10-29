package com.aliftools.admin.ui.screens.recharges

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.aliftools.admin.data.repository.Result
import com.aliftools.admin.ui.navigation.AdminNavGraph
import com.aliftools.admin.ui.viewmodel.RechargesViewModel
import kotlinx.coroutines.launch
import okhttp3.ResponseBody

@Composable
fun ReceiptScreen(
    rechargeId: Int,
    onBack: () -> Unit,
    viewModel: RechargesViewModel = hiltViewModel(),
) {
    val coroutineScope = rememberCoroutineScope()
    val receiptUri by remember { mutableStateOf<String?>(null) }
    val busy by viewModel.busy.collectAsState()
    val snack by viewModel.snack.collectAsState()

    // TODO: Replace with actual receipt download + file URI handling once
    // repository exposes a file-saving helper. For now, trigger the API call
    // to verify connectivity and surface errors.
    var loaded by remember(rechargeId) { mutableStateOf(false) }
    if (!loaded) {
        loaded = true
        coroutineScope.launch {
            val result = viewModel.rechargeReceipt(rechargeId)
            when (result) {
                is Result.Success -> {
                    receiptUri.value = "receipt://recharge/$rechargeId"
                }
                is Result.Failure -> {
                    snack.value = result.exception.message ?: "রিসিপ্ট লোড করা যায়নি"
                }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("রিসিপ্ট #$rechargeId") },
                navigationIcon = {
                    androidx.compose.material3.IconButton(onClick = onBack) {
                        androidx.compose.material3.Icon(
                            imageVector = androidx.compose.material.icons.Icons.Default.ArrowBack,
                            contentDescription = "ফিরে যান",
                        )
                    }
                },
                colors = MaterialTheme.topAppBarColors,
            )
        },
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(16.dp),
        ) {
            if (busy) {
                Text(text = "লোড করা হচ্ছে...", style = MaterialTheme.typography.bodyMedium)
            } else if (receiptUri != null) {
                Text(text = "রিসিপ্ট প্রস্তুত", style = MaterialTheme.typography.bodyMedium)
            } else {
                Text(text = "রিসিপ্ট পাওয়া যায়নি", style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
