package io.github.derysudrajat.biometric.compose

import androidx.compose.runtime.Composable
import io.github.derysudrajat.biometric.BiometricLauncher
import io.github.derysudrajat.biometric.BiometricResult

/**
 * Remembers a [BiometricLauncher] for the current composition.
 *
 * ```
 * val launcher = rememberBiometricLauncher { result -> status = result }
 * Button(onClick = { launcher.launch(BiometricRequest(title = "Unlock")) }) { Text("Unlock") }
 * ```
 *
 * Android: needs a `ComponentActivity` host. iOS: needs `NSFaceIDUsageDescription` in Info.plist.
 */
@Composable
public expect fun rememberBiometricLauncher(onResult: (BiometricResult) -> Unit): BiometricLauncher
