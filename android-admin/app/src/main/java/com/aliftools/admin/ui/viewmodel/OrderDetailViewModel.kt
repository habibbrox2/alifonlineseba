package com.aliftools.admin.ui.viewmodel

import androidx.lifecycle.viewModelScope
import com.aliftools.admin.data.repository.AdminRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface OrderDetailUiState {
    data object Loading : OrderDetailUiState
    data class Loaded(val payload: Map<String, Any?>) : OrderDetailUiState
    data class Error(val message: String) : OrderDetailUiState
}

@HiltViewModel
class OrderDetailViewModel @Inject constructor(
    private val repository: AdminRepository,
) : ActionViewModel() {

    private val _uiState = MutableStateFlow<OrderDetailUiState>(OrderDetailUiState.Loading)
    val uiState: StateFlow<OrderDetailUiState> = _uiState.asStateFlow()

    private var currentId: Int = 0

    fun load(orderId: Int) {
        currentId = orderId
        viewModelScope.launch {
            _uiState.value = OrderDetailUiState.Loading
            repository.orderDetail(orderId)
                .onSuccess { _uiState.value = OrderDetailUiState.Loaded(it) }
                .onFailure { _uiState.value = OrderDetailUiState.Error(it.message ?: "অর্ডার লোড করা যায়নি") }
        }
    }

    override fun refresh() {
        if (currentId > 0) load(currentId)
    }

    fun approve(note: String) = perform(
        block = { repository.orderAction(currentId, "approve", adminNote = note.ifBlank { null }) },
    )

    fun reject(status: String, reason: String, note: String) = perform(
        block = {
            repository.orderAction(
                id = currentId,
                action = "reject",
                status = status,
                reason = reason,
                adminNote = note.ifBlank { null },
            )
        },
    )

    fun release() = perform(
        block = { repository.orderAction(currentId, "release") },
    )

    fun setStatus(status: String, note: String) = perform(
        block = {
            repository.orderAction(
                id = currentId,
                action = "status",
                status = status,
                adminNote = note.ifBlank { null },
            )
        },
    )

    fun attachFile(fileName: String, mimeType: String, bytes: ByteArray) = perform(
        block = { repository.orderAttach(currentId, fileName, mimeType, bytes) },
    )

    fun detachFile() = perform(
        block = { repository.orderAction(currentId, "detach") },
    )

    private fun perform(block: suspend () -> Result<Map<String, Any?>>) {
        if (currentId <= 0) return
        runAction(
            refreshList = false,
            messageOf = { it["message"]?.toString() ?: "অর্ডার আপডেট হয়েছে" },
            block = block,
            onSuccess = { payload ->
                if (payload.containsKey("order")) {
                    _uiState.value = OrderDetailUiState.Loaded(payload)
                } else {
                    refresh()
                }
            },
        )
    }
}
