package com.example.bookquest.ui.settings

import com.example.bookquest.ui.auth.PasswordHasher
import data.dao.UserDao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class RoomAccountActions(
    private val userDao: UserDao,
    private val userId: Long
) : AccountActions {

    override suspend fun verifyPassword(password: String): Boolean =
        withContext(Dispatchers.IO) {
            val user = userDao.getUserById(userId) ?: return@withContext false
            PasswordHasher.verify(password, user.passwordHash)
        }

    override suspend fun saveAccount(update: AccountUpdate): SaveResult =
        withContext(Dispatchers.IO) {
            val user = userDao.getUserById(userId)
                ?: return@withContext SaveResult.Failure("Account not found")

            val username = update.username.trim()
            val email = update.email.trim()

            if (!username.equals(user.username, ignoreCase = true) &&
                userDao.isUsernameTaken(username)
            ) {
                return@withContext SaveResult.Failure("This username is already taken")
            }
            if (!email.equals(user.email, ignoreCase = true) &&
                userDao.isEmailTaken(email)
            ) {
                return@withContext SaveResult.Failure("This email is already registered")
            }

            try {
                val newHash = update.newPassword?.let { PasswordHasher.hash(it) }
                    ?: user.passwordHash
                userDao.updateUser(
                    user.copy(
                        username = username,
                        email = email,
                        passwordHash = newHash
                    )
                )
                SaveResult.Success
            } catch (e: Exception) {
                SaveResult.Failure("Account information could not be saved. Please try again.")
            }
        }
}