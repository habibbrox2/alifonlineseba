package com.aliftools.admin.ui.viewmodel

import androidx.lifecycle.viewModelScope
import com.aliftools.admin.data.repository.AdminRepository
import com.aliftools.admin.util.asIntOrNull
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ServicesViewModel @Inject constructor(
    private val repo: AdminRepository,
) : ActionViewModel() {

    private val _rows = MutableStateFlow<List<Map<String, Any?>>>(emptyList())
    val rows: StateFlow<List<Map<String, Any?>>> = _rows.asStateFlow()

    private val _categories = MutableStateFlow<List<Map<String, Any?>>>(emptyList())
    val categories: StateFlow<List<Map<String, Any?>>> = _categories.asStateFlow()

    private val _trashedCount = MutableStateFlow(0)
    val trashedCount: StateFlow<Int> = _trashedCount.asStateFlow()

    private val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    private var currentTrashed: String? = null

    init {
        load()
    }

    fun load(trashed: String? = currentTrashed) {
        currentTrashed = trashed
        viewModelScope.launch {
            _loading.value = true
            repo.services(trashed)
                .onSuccess { data ->
                    val list = data["rows"] as? List<*> ?: emptyList<Any?>()
                    _rows.value = list.filterIsInstance<Map<String, Any?>>()
                    val cats = data["categories"] as? List<*> ?: emptyList<Any?>()
                    _categories.value = cats.filterIsInstance<Map<String, Any?>>()
                    _trashedCount.value = data["trashedCount"].asIntOrNull() ?: 0
                }
                .onFailure { err ->
                    showSnack(err.message ?: "লোড ব্যর্থ হয়েছে")
                }
            _loading.value = false
        }
    }

    fun create(
        categoryId: Int,
        name: String,
        price: String,
        description: String,
        sortOrder: Int,
        status: String,
    ) {
        runAction(
            refreshList = false,
            messageOf = { it.message ?: "সার্ভিস তৈরি হয়েছে" },
            block = {
                repo.servicesAction(
                    action = "create",
                    categoryId = categoryId,
                    name = name,
                    price = price,
                    description = description,
                    sortOrder = sortOrder,
                    status = status,
                )
            },
            onSuccess = { load() },
        )
    }

    fun update(
        id: Int,
        categoryId: Int,
        name: String,
        price: String,
        description: String,
        sortOrder: Int,
        status: String,
    ) {
        runAction(
            refreshList = false,
            messageOf = { it.message ?: "সার্ভিস আপডেট হয়েছে" },
            block = {
                repo.servicesAction(
                    action = "update",
                    id = id,
                    categoryId = categoryId,
                    name = name,
                    price = price,
                    description = description,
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
            block = { repo.servicesAction("toggle", id = id) },
            onSuccess = { load() },
        )
    }

    fun delete(id: Int) {
        runAction(
            refreshList = false,
            messageOf = { it.message ?: "ট্র্যাশে পাঠানো হয়েছে" },
            block = { repo.servicesAction("delete", id = id) },
            onSuccess = { load() },
        )
    }

    fun restore(id: Int) {
        runAction(
            refreshList = false,
            messageOf = { it.message ?: "ফিরিয়ে আনা হয়েছে" },
            block = { repo.servicesAction("restore", id = id) },
            onSuccess = { load() },
        )
    }

    fun restoreAll() {
        runAction(
            refreshList = false,
            messageOf = { it.message ?: "সব ফিরিয়ে আনা হয়েছে" },
            block = { repo.servicesAction("restore_all") },
            onSuccess = { load() },
        )
    }
}
