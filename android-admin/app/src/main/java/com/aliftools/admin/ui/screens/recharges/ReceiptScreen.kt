package com.aliftools.admin.ui.screens.recharges

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.aliftools.admin.ui.components.AdminCard
import com.aliftools.admin.ui.components.AdminScaffold
import com.aliftools.admin.ui.components.EmptyStateView
import com.aliftools.admin.ui.components.ErrorStateView
import com.aliftools.admin.ui.components.LoadingStateView
import com.aliftools.admin.ui.viewmodel.RechargesViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private sealed interface ReceiptUiState {
    data object Loading : ReceiptUiState
    data class Pages(val images: List<ImageBitmap>, val mimeType: String) : ReceiptUiState
    data class Unsupported(val mimeType: String, val sizeBytes: Int) : ReceiptUiState
    data class Error(val message: String) : ReceiptUiState
}

@Composable
fun ReceiptScreen(
    rechargeId: Int,
    onBack: () -> Unit,
    viewModel: RechargesViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    var uiState by remember(rechargeId) { mutableStateOf<ReceiptUiState>(ReceiptUiState.Loading) }
    var reloadKey by remember { mutableIntStateOf(0) }

    LaunchedEffect(rechargeId, reloadKey) {
        uiState = ReceiptUiState.Loading
        val result = withContext(Dispatchers.IO) {
            viewModel.rechargeReceipt(rechargeId)
        }
        uiState = result.fold(
            onSuccess = { body ->
                withContext(Dispatchers.IO) {
                    body.use { responseBody ->
                        val mime = responseBody.contentType()?.toString()?.lowercase().orEmpty()
                        val bytes = responseBody.bytes()
                        if (bytes.isEmpty()) {
                            ReceiptUiState.Error("রিসিপ্ট ফাইলটি খালি।")
                        } else if (mime.contains("pdf")) {
                            val pages = renderPdfPages(context.cacheDir, rechargeId, bytes)
                            if (pages.isNotEmpty()) {
                                ReceiptUiState.Pages(pages, mime)
                            } else {
                                ReceiptUiState.Unsupported(mime, bytes.size)
                            }
                        } else {
                            val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                            if (bmp != null) {
                                ReceiptUiState.Pages(listOf(bmp.asImageBitmap()), mime.ifBlank { "image/*" })
                            } else {
                                ReceiptUiState.Unsupported(mime.ifBlank { "application/octet-stream" }, bytes.size)
                            }
                        }
                    }
                }
            },
            onFailure = { err ->
                ReceiptUiState.Error(err.message ?: "রিসিপ্ট লোড করা যায়নি")
            },
        )
    }

    AdminScaffold(
        title = "রিসিপ্ট #$rechargeId",
        onBack = onBack,
        actions = {
            IconButton(
                onClick = { reloadKey++ },
                enabled = uiState !is ReceiptUiState.Loading,
            ) {
                Icon(Icons.Default.Refresh, contentDescription = "পুনরায় লোড করুন")
            }
        },
    ) { padding ->
        when (val state = uiState) {
            is ReceiptUiState.Loading -> LoadingStateView(
                message = "রিসিপ্ট লোড হচ্ছে...",
                modifier = Modifier.padding(padding),
            )

            is ReceiptUiState.Error -> ErrorStateView(
                message = state.message,
                onRetry = { reloadKey++ },
                modifier = Modifier.padding(padding),
            )

            is ReceiptUiState.Unsupported -> EmptyStateView(
                title = "প্রিভিউ সমর্থিত নয়",
                subtitle = "ফাইল ধরন: ${state.mimeType} (${state.sizeBytes / 1024} KB)",
                modifier = Modifier.padding(padding),
            )

            is ReceiptUiState.Pages -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    itemsIndexed(state.images) { index, bitmap ->
                        AdminCard {
                            Column(modifier = Modifier.padding(8.dp)) {
                                if (state.images.size > 1) {
                                    Text(
                                        text = "পৃষ্ঠা ${index + 1} / ${state.images.size}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                                    )
                                }
                                Image(
                                    bitmap = bitmap,
                                    contentDescription = "রিসিপ্ট #$rechargeId পৃষ্ঠা ${index + 1}",
                                    modifier = Modifier.fillMaxWidth(),
                                    contentScale = ContentScale.FillWidth,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun renderPdfPages(cacheDir: File, rechargeId: Int, bytes: ByteArray): List<ImageBitmap> {
    val tempFile = File.createTempFile("receipt_${rechargeId}_", ".pdf", cacheDir)
    return try {
        tempFile.writeBytes(bytes)
        ParcelFileDescriptor.open(tempFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                val count = renderer.pageCount.coerceAtMost(10)
                buildList(count) {
                    for (i in 0 until count) {
                        renderer.openPage(i).use { page ->
                            val scale = 2
                            val width = (page.width * scale).coerceAtLeast(1)
                            val height = (page.height * scale).coerceAtLeast(1)
                            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                            bitmap.eraseColor(android.graphics.Color.WHITE)
                            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            add(bitmap.asImageBitmap())
                        }
                    }
                }
            }
        }
    } catch (_: Exception) {
        emptyList()
    } finally {
        tempFile.delete()
    }
}
