package com.mogada.pos.features.auth

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mogada.pos.ui.PosState
import com.mogada.pos.ui.components.*

@Composable
fun PasswordChangeScreen(
    state: PosState,
    onChange: (String, String, String) -> Unit,
    onLogout: () -> Unit,
) {
    var current by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding().padding(28.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        ScreenHeading(
            "Set your new password",
            "Your administrator issued a temporary password. Choose a private password before opening the workspace.",
        )
        state.error?.let { MessageCard(it, true) }
        PosField(
            "Temporary password",
            current,
            { current = it },
            password = true,
            enabled = !state.busy,
        )
        PosField(
            "New password",
            password,
            { password = it },
            password = true,
            enabled = !state.busy,
            hint = "12-72 characters; at most 72 UTF-8 bytes.",
        )
        PosField(
            "Confirm new password",
            confirmation,
            { confirmation = it },
            password = true,
            enabled = !state.busy,
        )
        Button(
            onClick = {
                val old = current
                val next = password
                val repeated = confirmation
                current = ""
                password = ""
                confirmation = ""
                onChange(old, next, repeated)
            },
            enabled =
                !state.busy &&
                    current.isNotBlank() &&
                    password.isNotBlank() &&
                    confirmation.isNotBlank(),
        ) {
            Text(if (state.busy) "Saving..." else "Update password and sign out")
        }
        Text(
            "Sign in again after saving. All sessions will be revoked. Pending financial requests are kept; recover them after signing in with your new password.",
            style = MaterialTheme.typography.bodySmall,
        )
        TextButton(onClick = onLogout, enabled = !state.busy) { Text("Sign out") }
    }
}
