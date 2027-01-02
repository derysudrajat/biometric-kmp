package io.github.derysudrajat.biometric.sample

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.derysudrajat.biometric.BiometricFallback
import io.github.derysudrajat.biometric.BiometricFallbackIcon
import io.github.derysudrajat.biometric.BiometricRequest
import io.github.derysudrajat.biometric.BiometricResult
import io.github.derysudrajat.biometric.BiometricReviewSheetMode
import io.github.derysudrajat.biometric.BiometricStrength
import io.github.derysudrajat.biometric.BiometricSummary
import io.github.derysudrajat.biometric.compose.BiometricReviewScope
import io.github.derysudrajat.biometric.compose.rememberBiometricLauncher

@Composable
fun App() {
    MaterialTheme {
        Surface(Modifier.fillMaxSize()) {
            var status by remember { mutableStateOf("Not authenticated") }
            var allowDeviceCredential by remember { mutableStateOf(true) }
            var strong by remember { mutableStateOf(true) }
            var showSummary by remember { mutableStateOf(false) }
            var showFallbacks by remember { mutableStateOf(false) }
            var enableReviewSheet by remember { mutableStateOf(true) }
            var useCustomSheet by remember { mutableStateOf(false) }

            val customSheetSlot: (@Composable (BiometricReviewScope) -> Unit)? = if (useCustomSheet) {
                { scope -> SampleCustomReviewSheet(scope) }
            } else {
                null
            }

            val launcher = rememberBiometricLauncher(reviewSheet = customSheetSlot) { result ->
                status = when (result) {
                    BiometricResult.Success -> "✅ Success"
                    BiometricResult.Canceled -> "↩️ Canceled"
                    is BiometricResult.FallbackSelected -> "🔀 Fallback: ${result.fallback.text} (id=${result.fallback.id})"
                    is BiometricResult.Failure -> "❌ ${result.error}: ${result.message.orEmpty()}"
                }
            }

            Column(
                modifier = Modifier
                    .safeDrawingPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text("biometric-kmp sample", style = MaterialTheme.typography.headlineSmall)
                LabeledSwitch("Allow PIN / passcode fallback", allowDeviceCredential) { allowDeviceCredential = it }
                LabeledSwitch("Require strong biometric", strong) { strong = it }
                LabeledSwitch("Show transaction summary", showSummary) { showSummary = it }
                LabeledSwitch("Offer other ways (custom fallbacks)", showFallbacks) { showFallbacks = it }
                LabeledSwitch("Pre-prompt review sheet", enableReviewSheet) { enableReviewSheet = it }
                LabeledSwitch("Use custom Compose sheet", useCustomSheet) { useCustomSheet = it }
                Button(onClick = {
                    launcher.launch(
                        BiometricRequest(
                            title = if (showSummary) "Confirm transfer" else "Unlock sample",
                            subtitle = if (showSummary) "Sample Bank" else "Use your fingerprint or face",
                            reason = if (showSummary) "Confirm your transfer" else "Unlock the biometric-kmp sample",
                            strength = if (strong) BiometricStrength.Strong else BiometricStrength.Weak,
                            allowDeviceCredential = allowDeviceCredential,
                            summary = if (showSummary) TransferSummary else null,
                            fallbacks = if (showFallbacks) SampleFallbacks else emptyList(),
                            reviewSheetMode = if (enableReviewSheet) {
                                BiometricReviewSheetMode.WhenNeeded
                            } else {
                                BiometricReviewSheetMode.Never
                            },
                        ),
                    )
                }) { Text("Authenticate") }
                Text(status, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SampleCustomReviewSheet(scope: BiometricReviewScope) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = { scope.cancel() },
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            scope.request.subtitle?.let { subtitle ->
                Text(
                    text = subtitle.uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Text(
                text = scope.request.title,
                style = MaterialTheme.typography.headlineSmall,
            )
            scope.request.summary?.let { summary ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        summary.title?.let { heading ->
                            Text(
                                text = heading,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        summary.items.forEach { item ->
                            Text(
                                text = if (summary.bulleted) "• $item" else item,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }
            }
            Button(
                onClick = { scope.confirm() },
                enabled = !scope.isAuthenticating,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(if (scope.isAuthenticating) "Authenticating…" else "Confirm with Biometrics")
            }
            if (scope.request.fallbacks.isNotEmpty()) {
                Text(
                    text = scope.request.iosOptions.fallbackButtonText,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
                scope.request.fallbacks.forEach { fallback ->
                    OutlinedButton(
                        onClick = { scope.selectFallback(fallback) },
                        enabled = !scope.isAuthenticating,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(fallback.text)
                    }
                }
            }
            TextButton(
                onClick = { scope.cancel() },
                enabled = !scope.isAuthenticating,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(scope.request.cancelText)
            }
        }
    }
}

private val TransferSummary = BiometricSummary(
    title = "Transaction summary",
    items = listOf("Amount: Rp 1.500.000", "To: Budi Santoso", "Account: Sample Bank ****1234", "Fee: Rp 0"),
)

private val SampleFallbacks = listOf(
    BiometricFallback(id = "password", text = "Use password", icon = BiometricFallbackIcon.Password),
    BiometricFallback(id = "qr", text = "Scan QR code", icon = BiometricFallbackIcon.QrCode),
)

@Composable
private fun LabeledSwitch(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Switch(checked = checked, onCheckedChange = onChange)
        Text(label)
    }
}
