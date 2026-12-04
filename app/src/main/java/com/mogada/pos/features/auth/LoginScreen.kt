package com.mogada.pos.features.auth

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mogada.pos.BuildConfig
import com.mogada.pos.R
import com.mogada.pos.ui.PosState
import com.mogada.pos.ui.components.*

@Composable
fun LoginScreen(
    state: PosState,
    onLogin: (String, String, String) -> Unit,
    onAppearance: () -> Unit,
) {
    var server by rememberSaveable {
        mutableStateOf(
            state.server.ifEmpty { if (BuildConfig.DEBUG) "http://10.0.2.2:8080" else "" }
        )
    }
    var username by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding().padding(28.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Spacer(Modifier.height(24.dp))
        Text(
            stringResource(R.string.app_name),
            style = MaterialTheme.typography.displaySmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
        )
        Text("RETAIL WORKSPACE", style = MaterialTheme.typography.labelSmall)
        Spacer(Modifier.height(24.dp))
        ScreenHeading("Welcome back.", "A clearer view of your shop, in the palm of your hand.")
        state.error?.let { MessageCard(it, true) }
        state.message?.let { MessageCard(it) }
        PosField(
            "POS server",
            server,
            { server = it },
            enabled = !state.busy,
            hint = "Your store's HTTPS address. No /api suffix.",
        )
        PosField("Username", username, { username = it }, enabled = !state.busy)
        PosField("Password", password, { password = it }, password = true, enabled = !state.busy)
        Button(
            onClick = {
                val value = password
                password = ""
                onLogin(server, username, value)
            },
            modifier = Modifier.fillMaxWidth().height(50.dp),
            enabled =
                !state.busy && server.isNotBlank() && username.isNotBlank() && password.isNotBlank(),
        ) {
            Text(if (state.busy) "Signing in..." else "Sign in to your workspace")
        }
        TextButton(onClick = onAppearance) { Text("Appearance settings") }
        Text(
            "Forgotten your password? Ask an administrator for a temporary password, valid for 24 hours. You must set a new password at sign-in.",
            style = MaterialTheme.typography.bodySmall,
        )
        Text(
            "Individual access. Server-verified stock. Secure sessions.\nAn internet or local server connection is required to trade.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.secondary,
        )
    }
}
