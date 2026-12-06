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
class ReferralsViewModel @Inject constructor(
    private val repo: AdminRepository,
) : ActionViewModel() {

    private val _data = MutableStateFlow<Map<String, Any?>>(emptyMap())
    val data: StateFlow<Map<String, Any?>> = _data.asStateFlow()

    private val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    private var lastPage: Int = 1
    private var lastStatus: String? = null
    private var lastQuery: String? = null

    init {
        load()
    }

    fun load(
        page: Int = 1,
        status: String? = lastStatus,
        query: String? = lastQuery,
    ) {
        lastPage = page
        lastStatus = status
        lastQuery = query
        viewModelScope.launch {
            _loading.value = true
            repo.referrals(
                page = page,
                status = status?.ifBlank { null },
                query = query?.ifBlank { null },
            )
                .onSuccess { _data.value = it }
                .onFailure { err -> showSnack(err.message ?: "লোড ব্যর্থ হয়েছে") }
            _loading.value = false
        }
    }

    fun pay(referralId: Int, adminNote: String) = decide("pay", referralId, adminNote = adminNote)

    fun reject(referralId: Int, reason: String) = decide("reject", referralId, reason = reason)

    fun reset(referralId: Int) = decide("reset", referralId)

    private fun decide(
        action: String,
        referralId: Int,
        adminNote: String? = null,
        reason: String? = null,
    ) {
        runAction(
            refreshList = false,
            messageOf = { it.message ?: "রেফারেল আপডেট হয়েছে" },
            block = { repo.referralsAction(action, referralId, adminNote, reason) },
            onSuccess = { load(lastPage, lastStatus, lastQuery) },
        )
    }
}
