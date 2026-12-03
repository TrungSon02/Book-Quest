package com.example.bookquest.ui.browse

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

internal const val PHASE3_DEMO_ENABLED = false

// Release builds have no demo account creation or selection code.
@Composable
internal fun Phase3AccountPanel(modifier: Modifier, selectedDemoUserId: Long?, onSelectDemoUser: (Long?) -> Unit) {
    Text("Account", modifier)
}
