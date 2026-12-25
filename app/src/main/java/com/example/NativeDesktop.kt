package com.example

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import com.example.core.rdp.FreeRdpSessionClient

/**
 * Displays a secure credential / certificate fingerprint prompt whenever the embedded
 * pure-Kotlin RDP session requires user sign-in or server certificate approval.
 * Active desktop rendering and input are handled inline inside StreamViewportCard.
 */
@Composable
internal fun NativeDesktop(client: FreeRdpSessionClient) {
    val state by client.state.collectAsState()
    val request by client.login.collectAsState()
    val login = request ?: return
    if (!state.isConnecting && !state.isConnected) return
    Dialog(
        onDismissRequest = { client.disconnect() },
        properties = DialogProperties(
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
            securePolicy = SecureFlagPolicy.SecureOn
        )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .padding(16.dp),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            key(login) {
                Credentials(client, login, state.endpoint)
            }
        }
    }
}

@Composable
private fun Credentials(client: FreeRdpSessionClient, login: FreeRdpSessionClient.Login, endpoint: String) {
    var user by remember { mutableStateOf(login.config.username) }
    var domain by remember { mutableStateOf(login.config.domain) }
    var password by remember { mutableStateOf("") }
    var verified by remember { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("Sign in to $endpoint", style = MaterialTheme.typography.headlineSmall)
        Text(
            text = "Built-in RDP · NLA (CredSSP) / TLS · Live desktop in Stream viewport",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        login.fingerprint?.let {
            Text(
                text = "Untrusted certificate. Compare this SHA-256 fingerprint with the server host before continuing.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
            Text(it, style = MaterialTheme.typography.labelSmall)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = verified, onCheckedChange = { value -> verified = value })
                Text("Trust this certificate fingerprint for this session", style = MaterialTheme.typography.bodySmall)
            }
        }
        OutlinedTextField(
            value = user,
            onValueChange = { user = it },
            label = { Text("Username") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("rdp_login_username")
        )
        OutlinedTextField(
            value = domain,
            onValueChange = { domain = it },
            label = { Text("Domain / MicrosoftAccount (optional)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("rdp_login_domain")
        )
        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("Password") },
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("rdp_login_password")
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                enabled = user.isNotBlank() && password.isNotEmpty() &&
                    (login.fingerprint == null || verified),
                onClick = {
                    client.signIn(login, user, domain, password)
                    password = ""
                },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("rdp_login_connect_btn")
            ) {
                Text("Connect")
            }
            TextButton(
                onClick = { client.disconnect() },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("rdp_login_cancel_btn")
            ) {
                Text("Cancel")
            }
        }
    }
}
