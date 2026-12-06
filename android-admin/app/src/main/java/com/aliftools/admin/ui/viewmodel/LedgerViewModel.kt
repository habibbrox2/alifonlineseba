package com.aliftools.admin.ui.viewmodel

import androidx.lifecycle.viewModelScope
import com.aliftools.admin.data.repository.AdminRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class LedgerViewModel @Inject constructor(
    private val repo: AdminRepository,
) : ActionViewModel() {

    private val _data = MutableStateFlow<Map<String, Any?>>(emptyMap())
    val data: StateFlow<Map<String, Any?>> = _data.asStateFlow()

    private val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    val role = repo.userRoleFlow()

    private var lastScope: String? = "me"
    private var lastType: String? = null
    private var lastQuery: String? = null
    private var lastPage: Int = 1

    init {
        load()
    }

    fun load(
        page: Int = 1,
        scope: String? = lastScope,
        type: String? = lastType,
        query: String? = lastQuery,
    ) {
        lastPage = page
        lastScope = scope
        lastType = type
        lastQuery = query
        viewModelScope.launch {
            _loading.value = true
            repo.ledger(
                page = page,
                scope = scope,
                type = type?.ifBlank { null },
                query = query?.ifBlank { null },
            )
                .onSuccess { _data.value = it }
                .onFailure { err -> showSnack(err.message ?: "লোড ব্যর্থ হয়েছে") }
            _loading.value = false
        }
    }

    fun requestWithdraw(
        amount: String,
        method: String,
        accountDetails: String,
        note: String,
        onDone: () -> Unit,
    ) {
        runAction(
            refreshList = false,
            messageOf = { it.message ?: "উত্তোলন অনুরোধ জমা হয়েছে" },
            block = {
                repo.ledgerWithdrawRequest(
                    amount = amount.trim(),
                    method = method,
                    accountDetails = accountDetails.trim(),
                    note = note.trim().ifBlank { null },
                )
            },
            onSuccess = {
                onDone()
                load(page = 1, scope = lastScope, type = lastType, query = lastQuery)
            },
        )
    }
}
