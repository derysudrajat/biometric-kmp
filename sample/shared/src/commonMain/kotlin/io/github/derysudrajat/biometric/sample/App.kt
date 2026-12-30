package io.github.derysudrajat.biometric.sample

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.derysudrajat.biometric.BiometricRequest
import io.github.derysudrajat.biometric.BiometricResult
import io.github.derysudrajat.biometric.BiometricStrength
import io.github.derysudrajat.biometric.compose.rememberBiometricLauncher

@Composable
fun App() {
    MaterialTheme {
        Surface(Modifier.fillMaxSize()) {
            var status by remember { mutableStateOf("Not authenticated") }
            var allowDeviceCredential by remember { mutableStateOf(true) }
            var strong by remember { mutableStateOf(true) }

            val launcher = rememberBiometricLauncher { result ->
                status = when (result) {
                    BiometricResult.Success -> "✅ Success"
                    BiometricResult.Canceled -> "↩️ Canceled"
                    is BiometricResult.Failure -> "❌ ${result.error}: ${result.message.orEmpty()}"
                }
            }

            Column(
                modifier = Modifier.safeDrawingPadding().padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text("biometric-kmp sample", style = MaterialTheme.typography.headlineSmall)
                LabeledSwitch("Allow PIN / passcode fallback", allowDeviceCredential) { allowDeviceCredential = it }
                LabeledSwitch("Require strong biometric", strong) { strong = it }
                Button(onClick = {
                    launcher.launch(
                        BiometricRequest(
                            title = "Unlock sample",
                            subtitle = "Use your fingerprint or face",
                            reason = "Unlock the biometric-kmp sample",
                            strength = if (strong) BiometricStrength.Strong else BiometricStrength.Weak,
                            allowDeviceCredential = allowDeviceCredential,
                        ),
                    )
                }) { Text("Authenticate") }
                Text(status, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

@Composable
private fun LabeledSwitch(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Switch(checked = checked, onCheckedChange = onChange)
        Text(label)
    }
}
