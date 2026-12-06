package com.aliftools.admin.ui.viewmodel

import androidx.lifecycle.viewModelScope
import com.aliftools.admin.data.model.User
import com.aliftools.admin.data.repository.AdminRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface UserEditUiState {
    data object Loading : UserEditUiState
    data class Loaded(val user: User, val birthDateDisplay: String) : UserEditUiState
    data class Error(val message: String) : UserEditUiState
}

@HiltViewModel
class UserEditViewModel @Inject constructor(
    private val repository: AdminRepository,
) : ActionViewModel() {

    private val _uiState = MutableStateFlow<UserEditUiState>(UserEditUiState.Loading)
    val uiState: StateFlow<UserEditUiState> = _uiState.asStateFlow()

    private val _saved = MutableStateFlow(false)
    val saved: StateFlow<Boolean> = _saved.asStateFlow()

    private var currentId: Int = 0

    fun load(userId: Int) {
        currentId = userId
        viewModelScope.launch {
            _uiState.value = UserEditUiState.Loading
            repository.userDetail(userId)
                .onSuccess { env ->
                    _uiState.value = UserEditUiState.Loaded(
                        user = env.user,
                        birthDateDisplay = env.birthDateDisplay.orEmpty(),
                    )
                }
                .onFailure { err ->
                    _uiState.value = UserEditUiState.Error(err.message ?: "ইউজার লোড করা যায়নি")
                }
        }
    }

    fun save(
        fullName: String,
        username: String,
        phone: String,
        email: String,
        dateOfBirth: String,
    ) {
        if (currentId <= 0) return
        runAction(
            refreshList = false,
            messageOf = { it.message ?: "ইউজারের তথ্য আপডেট হয়েছে" },
            block = {
                repository.userEditSave(
                    id = currentId,
                    fullName = fullName.trim(),
                    username = username.trim(),
                    phone = phone.trim(),
                    email = email.trim(),
                    dateOfBirth = dateOfBirth.trim(),
                )
            },
            onSuccess = { env ->
                _uiState.value = UserEditUiState.Loaded(
                    user = env.user,
                    birthDateDisplay = env.birthDateDisplay.orEmpty(),
                )
                _saved.value = true
            },
        )
    }

    fun consumeSaved() {
        _saved.value = false
    }
}
