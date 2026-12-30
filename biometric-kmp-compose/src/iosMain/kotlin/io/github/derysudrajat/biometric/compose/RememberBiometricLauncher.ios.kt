package io.github.derysudrajat.biometric.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import io.github.derysudrajat.biometric.BiometricLauncher
import io.github.derysudrajat.biometric.BiometricResult
import io.github.derysudrajat.biometric.createBiometricLauncher

@Composable
public actual fun rememberBiometricLauncher(onResult: (BiometricResult) -> Unit): BiometricLauncher {
    val currentOnResult by rememberUpdatedState(onResult)
    return remember { createBiometricLauncher { result -> currentOnResult(result) } }
}
