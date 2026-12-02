package com.example.bookquest.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.bookquest.ui.auth.AuthRepository
import com.example.bookquest.ui.theme.BookQuestTheme
import kotlinx.coroutines.launch

private const val MIN_PASSWORD_LENGTH = AuthRepository.MIN_PASSWORD_LENGTH
private val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

@Composable
fun AccountInfoPage(
    account: AccountState,
    onSave: suspend (AccountUpdate) -> SaveResult,
    onSaved: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var username by rememberSaveable { mutableStateOf(account.username) }
    var email by rememberSaveable { mutableStateOf(account.email) }
    var newPassword by rememberSaveable { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    val usernameBlank = username.isBlank()
    val emailInvalid = !EMAIL_REGEX.matches(email.trim())
    val passwordTooShort = newPassword.isNotEmpty() && newPassword.length < MIN_PASSWORD_LENGTH
    val hasChanges = username.trim() != account.username ||
            email.trim() != account.email ||
            newPassword.isNotEmpty()
    val canSave = hasChanges && !usernameBlank && !emailInvalid && !passwordTooShort && !isSaving

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Text(
                text = "Account information",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        }

        OutlinedTextField(
            value = username,
            onValueChange = {
                username = it
                errorMessage = null
            },
            label = { Text("Username") },
            singleLine = true,
            isError = usernameBlank,
            supportingText = { if (usernameBlank) Text("Username is required") },
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = email,
            onValueChange = {
                email = it
                errorMessage = null
            },
            label = { Text("Email") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            isError = emailInvalid,
            supportingText = { if (emailInvalid) Text("Please enter a valid email address") },
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = newPassword,
            onValueChange = {
                newPassword = it
                errorMessage = null
            },
            label = { Text("New password") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            isError = passwordTooShort,
            supportingText = {
                Text(
                    if (passwordTooShort) {
                        "Password must be at least $MIN_PASSWORD_LENGTH characters"
                    } else {
                        "Leave blank to keep your current password"
                    }
                )
            },
            modifier = Modifier.fillMaxWidth()
        )

        val serverError = errorMessage
        if (serverError != null) {
            Text(
                text = serverError,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error
            )
        }

        Button(
            onClick = {
                scope.launch {
                    isSaving = true
                    errorMessage = null
                    val result = onSave(
                        AccountUpdate(
                            username = username.trim(),
                            email = email.trim(),
                            newPassword = newPassword.ifEmpty { null }
                        )
                    )
                    when (result) {
                        SaveResult.Success -> onSaved()
                        is SaveResult.Failure -> errorMessage = result.message
                    }
                    isSaving = false
                }
            },
            enabled = canSave,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
        ) {
            if (isSaving) {
                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            } else {
                Text("Save Changes")
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun AccountInfoPagePreview() {
    BookQuestTheme {
        AccountInfoPage(
            account = AccountState(
                coinBalance = 5000,
                username = "reader",
                email = "reader@example.com"
            ),
            onSave = { SaveResult.Success },
            onSaved = {},
            onBack = {}
        )
    }
}