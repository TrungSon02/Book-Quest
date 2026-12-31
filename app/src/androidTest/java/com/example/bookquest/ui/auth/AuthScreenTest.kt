package com.example.bookquest.ui.auth

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Rule
import org.junit.Test

class AuthScreenTest {
    @get:Rule val compose = createComposeRule()

    // AC: UC-001/AC-10
    @Test fun switchesBetweenLoginAndSignUp() {
        compose.setContent {
            AuthScreen(
                onLoginSubmit = { _, _ -> LoginResult.ValidationError() },
                onRegisterSubmit = { _, _, _ -> RegisterResult.ValidationError() },
                onAuthenticated = { _, _ -> }
            )
        }
        compose.onNodeWithText("Sign up").performClick()
        compose.onNodeWithText("Already have an account?").assertExists()
        compose.onNodeWithText("Log in").performClick()
        compose.onNodeWithText("Don't have an account?").assertExists()
    }
}
