package com.example.bookquest.ui.settings

data class AccountState(
    val coinBalance: Int,
    val username: String,
    val email: String
)

data class AccountUpdate(
    val username: String,
    val email: String,
    val newPassword: String?
)

sealed interface SaveResult {
    data object Success : SaveResult
    data class Failure(val message: String) : SaveResult
}

interface AccountActions {
    suspend fun verifyPassword(password: String): Boolean
    suspend fun saveAccount(update: AccountUpdate): SaveResult
}