package com.aliftools.admin.ui.viewmodel

import androidx.lifecycle.viewModelScope
import com.aliftools.admin.data.model.PermissionsMatrixData
import com.aliftools.admin.data.repository.AdminRepository
import com.aliftools.admin.ui.model.ScreenState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface PermissionsMatrixUiState {
    data object Loading : PermissionsMatrixUiState
    data class Success(val data: PermissionsMatrixData) : PermissionsMatrixUiState
    data class Error(val message: String) : PermissionsMatrixUiState
    data object Offline : PermissionsMatrixUiState
    data object Forbidden : PermissionsMatrixUiState
    data object Unauthorized : PermissionsMatrixUiState
}

@HiltViewModel
class PermissionsMatrixViewModel @Inject constructor(
    private val repo: AdminRepository,
) : ActionViewModel() {

    private val _state = MutableStateFlow<PermissionsMatrixUiState>(PermissionsMatrixUiState.Loading)
    val state: StateFlow<PermissionsMatrixUiState> = _state.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            val previous = _state.value as? PermissionsMatrixUiState.Success
            if (_state.value !is PermissionsMatrixUiState.Success) {
                _state.value = PermissionsMatrixUiState.Loading
            }
            repo.permissionsMatrix()
                .onSuccess { raw ->
                    _state.value = PermissionsMatrixUiState.Success(
                        PermissionsMatrixData(
                            matrix = permissionsMatrix(raw["matrix"]),
                            ranks = intMap(raw["ranks"]),
                            categories = stringMap(raw["categories"]),
                        ),
                    )
                }
                .onFailure { err ->
                    val message = err.message ?: LOAD_FAILED
                    when (ScreenState.ofThrowable(err, fallbackMessage = LOAD_FAILED)) {
                        is ScreenState.Unauthorized -> _state.value = PermissionsMatrixUiState.Unauthorized
                        is ScreenState.Forbidden -> _state.value = PermissionsMatrixUiState.Forbidden
                        is ScreenState.Offline -> if (previous != null) {
                            _state.value = previous
                            showSnack(message)
                        } else {
                            _state.value = PermissionsMatrixUiState.Offline
                        }
                        is ScreenState.Error -> if (previous != null) {
                            _state.value = previous
                            showSnack(message)
                        } else {
                            _state.value = PermissionsMatrixUiState.Error(message)
                        }
                        else -> Unit
                    }
                }
        }
    }

    private fun permissionsMatrix(raw: Any?): Map<String, Map<String, Map<String, Boolean>>> {
        val roles = raw as? Map<*, *> ?: return emptyMap()
        return roles.entries.mapNotNull { (role, categoriesRaw) ->
            val roleName = role as? String ?: return@mapNotNull null
            val categories = categoriesRaw as? Map<*, *> ?: return@mapNotNull null
            val parsedCategories = categories.entries.mapNotNull { (category, actionsRaw) ->
                val categoryName = category as? String ?: return@mapNotNull null
                val actions = actionsRaw as? Map<*, *> ?: return@mapNotNull null
                val parsedActions = actions.entries.mapNotNull { (action, granted) ->
                    val actionName = action as? String ?: return@mapNotNull null
                    actionName to isGranted(granted)
                }.toMap()
                categoryName to parsedActions
            }.toMap()
            roleName to parsedCategories
        }.toMap()
    }

    private fun isGranted(granted: Any?): Boolean = when (granted) {
        true -> true
        is Number -> granted.toDouble() == 1.0
        is String -> granted == "true" || granted == "1"
        else -> false
    }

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

    private fun stringMap(raw: Any?): Map<String, String> {
        val map = raw as? Map<*, *> ?: return emptyMap()
        return map.entries.mapNotNull { (key, value) ->
            val k = key as? String ?: return@mapNotNull null
            val v = value as? String ?: return@mapNotNull null
            k to v
        }.toMap()
    }

    companion object {
        private const val LOAD_FAILED = "লোড ব্যর্থ হয়েছে"
    }
}
