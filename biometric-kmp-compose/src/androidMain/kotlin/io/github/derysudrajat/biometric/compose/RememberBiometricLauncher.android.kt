package io.github.derysudrajat.biometric.compose

import androidx.biometric.compose.rememberAuthenticationLauncher
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import io.github.derysudrajat.biometric.BiometricFallback
import io.github.derysudrajat.biometric.BiometricFallbackIcon
import io.github.derysudrajat.biometric.BiometricLauncher
import io.github.derysudrajat.biometric.BiometricResult
import io.github.derysudrajat.biometric.InternalBiometricApi
import io.github.derysudrajat.biometric.toAuthenticationRequest
import io.github.derysudrajat.biometric.toBiometricResult

@OptIn(InternalBiometricApi::class)
@Composable
public actual fun rememberBiometricLauncher(onResult: (BiometricResult) -> Unit): BiometricLauncher {
    val currentOnResult by rememberUpdatedState(onResult)
    // Saved so a fallback tapped after a configuration change still maps to its id.
    var savedFallbacks by rememberSaveable { mutableStateOf(emptyList<String>()) }
    val launcher = rememberAuthenticationLauncher { result ->
        currentOnResult(result.toBiometricResult(savedFallbacks.map(::decodeFallback)))
    }
    return remember(launcher) {
        BiometricLauncher { request ->
            savedFallbacks = request.fallbacks.map(::encodeFallback)
            launcher.launch(request.toAuthenticationRequest())
        }
    }
}

private const val SEP = '\u0000'

private fun encodeFallback(f: BiometricFallback): String = listOf(f.id, f.text, f.icon.name).joinToString("$SEP")

private fun decodeFallback(s: String): BiometricFallback {
    val (id, text, icon) = s.split(SEP)
    return BiometricFallback(id, text, BiometricFallbackIcon.valueOf(icon))
}
