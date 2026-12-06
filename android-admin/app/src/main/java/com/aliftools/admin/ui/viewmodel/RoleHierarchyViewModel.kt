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
class RoleHierarchyViewModel @Inject constructor(
    private val repo: AdminRepository,
) : ActionViewModel() {

    private val _data = MutableStateFlow<Map<String, Any?>>(emptyMap())
    val data: StateFlow<Map<String, Any?>> = _data.asStateFlow()

    private val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _loading.value = true
            repo.roleHierarchy()
                .onSuccess { _data.value = it }
                .onFailure { err -> showSnack(err.message ?: "লোড ব্যর্থ হয়েছে") }
            _loading.value = false
        }
    }

    fun saveRanks(ranks: Map<String, String>) {
        runAction(
            refreshList = false,
            messageOf = { it["message"]?.toString() ?: "রোল র‍্যাঙ্ক সংরক্ষণ হয়েছে" },
            block = { repo.roleHierarchyAction("save_ranks", ranks) },
            onSuccess = { _data.value = it },
        )
    }

    fun resetRanks() {
        runAction(
            refreshList = false,
            messageOf = { it["message"]?.toString() ?: "ডিফল্ট র‍্যাঙ্ক ফিরিয়ে আনা হয়েছে" },
            block = { repo.roleHierarchyAction("reset") },
            onSuccess = { _data.value = it },
        )
    }
}
