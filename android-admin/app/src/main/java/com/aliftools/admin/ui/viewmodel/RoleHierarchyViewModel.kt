package com.aliftools.admin.ui.viewmodel

import androidx.lifecycle.viewModelScope
import com.aliftools.admin.data.api.ActionResponse
import com.aliftools.admin.data.model.RoleHierarchyData
import com.aliftools.admin.data.repository.AdminRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface RoleHierarchyUiState {
    data object Loading : RoleHierarchyUiState
    data class Success(val data: RoleHierarchyData) : RoleHierarchyUiState
    data class Error(val message: String) : RoleHierarchyUiState
}

@HiltViewModel
class RoleHierarchyViewModel @Inject constructor(
    private val repo: AdminRepository,
) : ActionViewModel() {

    private val _state = MutableStateFlow<RoleHierarchyUiState>(RoleHierarchyUiState.Loading)
    val state: StateFlow<RoleHierarchyUiState> = _state.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _state.value = RoleHierarchyUiState.Loading
            repo.roleHierarchy()
                .onSuccess { raw ->
                    _state.value = RoleHierarchyUiState.Success(
                        RoleHierarchyData(
                            ranks = intMap(raw["ranks"]),
                            defaultRanks = intMap(raw["defaultRanks"]),
                        ),
                    )
                }
                .onFailure { err ->
                    _state.value = RoleHierarchyUiState.Error(err.message ?: LOAD_FAILED)
                }
        }
    }

    fun saveRanks(ranks: Map<String, Int>) = runAction(
        refreshList = false,
        messageOf = { it.message ?: "র‌্যাংক সফলভাবে সংরক্ষিত হয়েছে।" },
        block = { repo.saveRoleRanks(ranks.mapValues { it.value.toString() }) },
        onSuccess = { load() },
    )

    fun resetRanks() = runAction(
        refreshList = false,
        messageOf = { it.message ?: "র‌্যাংক ডিফল্টে রিসেট করা হয়েছে।" },
        block = { repo.resetRoleRanks() },
        onSuccess = { load() },
    )

    private fun intMap(raw: Any?): Map<String, Int> {
        val map = raw as? Map<*, *> ?: return emptyMap()
        return map.entries.mapNotNull { (key, value) ->
            val k = key as? String ?: return@mapNotNull null
            val v = when (value) {
                is Number -> value.toInt()
                is String -> value.toIntOrNull()
                else -> null
            } ?: return@mapNotNull null
            k to v
        }.toMap()
    }

    companion object {
        private const val LOAD_FAILED = "লোড ব্যর্থ হয়েছে"
    }
}
