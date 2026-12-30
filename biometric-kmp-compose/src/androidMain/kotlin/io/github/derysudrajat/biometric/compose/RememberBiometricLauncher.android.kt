package io.github.derysudrajat.biometric.compose

import androidx.biometric.compose.rememberAuthenticationLauncher
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import io.github.derysudrajat.biometric.BiometricLauncher
import io.github.derysudrajat.biometric.BiometricResult
import io.github.derysudrajat.biometric.InternalBiometricApi
import io.github.derysudrajat.biometric.toAuthenticationRequest
import io.github.derysudrajat.biometric.toBiometricResult

@OptIn(InternalBiometricApi::class)
@Composable
public actual fun rememberBiometricLauncher(onResult: (BiometricResult) -> Unit): BiometricLauncher {
    val currentOnResult by rememberUpdatedState(onResult)
    val launcher = rememberAuthenticationLauncher { result ->
        currentOnResult(result.toBiometricResult())
    }
    return remember(launcher) {
        BiometricLauncher { request -> launcher.launch(request.toAuthenticationRequest()) }
    }
}
