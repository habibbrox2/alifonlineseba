package com.aliftools.admin.ui.viewmodel

import com.aliftools.admin.data.repository.AdminRepository
import com.aliftools.admin.ui.model.ScreenState
import dagger.hilt.android.lifecycle.HiltViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class CategoriesViewModel @Inject constructor(
    private val repo: AdminRepository,
) : ActionViewModel() {

    private val _rows = MutableStateFlow<List<Map<String, Any?>>>(emptyList())
    val rows: StateFlow<List<Map<String, Any?>>> = _rows.asStateFlow()

    private val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    private val _screenState = MutableStateFlow<ScreenState?>(null)
    val screenState: StateFlow<ScreenState?> = _screenState.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _loading.value = true
            if (_rows.value.isEmpty()) {
                _screenState.value = ScreenState.Loading
            }
            try {
                val result: Result<Map<String, Any?>> = repo.categories()
                result.fold(
                    onSuccess = { data: Map<String, Any?> ->
                        val list: List<*> = data["rows"] as? List<*> ?: emptyList<Any?>()
                        _rows.value = list.filterIsInstance<Map<String, Any?>>()
                        _screenState.value = null
                    },
                    onFailure = { error: Throwable ->
                        val state = ScreenState.ofThrowable(error)
                        _screenState.value = when (state) {
                            is ScreenState.Unauthorized -> state
                            is ScreenState.Forbidden -> state
                            is ScreenState.Offline -> if (_rows.value.isNotEmpty()) null else state
                            is ScreenState.Error -> if (_rows.value.isNotEmpty()) null else state
                            else -> if (_rows.value.isNotEmpty()) null else state
                        }
                        showSnack(error.message ?: "লোড ব্যর্থ হয়েছে")
                    },
                )
            } finally {
                _loading.value = false
                if (_screenState.value is ScreenState.Loading) {
                    _screenState.value = null
                }
            }
        }
    }

    fun create(name: String, slug: String) {
        runAction(
            refreshList = false,
            messageOf = { it.message ?: "তৈরি হয়েছে" },
            block = { repo.categoriesAction("create", name = name, slug = slug) },
            onSuccess = { load() },
        )
    }

    fun update(
        id: Int,
        name: String,
        icon: String,
        description: String,
        accent: String,
        sortOrder: Int,
        status: String,
    ) {
        runAction(
            refreshList = false,
            messageOf = { it.message ?: "হালনাগাদ হয়েছে" },
            block = {
                repo.categoriesAction(
                    "update",
                    id = id,
                    name = name,
                    icon = icon,
                    description = description,
                    accent = accent,
                    sortOrder = sortOrder,
                    status = status,
                )
            },
            onSuccess = { load() },
        )
    }

    fun toggle(id: Int) {
        runAction(
            refreshList = false,
            messageOf = { it.message ?: "হালনাগাদ হয়েছে" },
            block = { repo.categoriesAction("toggle", id = id) },
            onSuccess = { load() },
        )
    }

    fun delete(id: Int) {
        runAction(
            refreshList = false,
            messageOf = { it.message ?: "মুছে ফেলা হয়েছে" },
            block = { repo.categoriesAction("delete", id = id) },
            onSuccess = { load() },
        )
    }
}
