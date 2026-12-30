# Changelog

## 0.1.0 — 2026-12-30
- Initial project: `biometric-kmp` (Android: androidx.biometric 1.4.0, iOS: LocalAuthentication) and `biometric-kmp-compose` (`rememberBiometricLauncher`).
- Public API (ABI) validation with committed `api/` dumps; `@InternalBiometricApi` excluded.
- Error-code mapping tests for Android (`BiometricPrompt.ERROR_*`) and iOS (`LAError*`).
- Minimum iOS version: 14 (same as Compose Multiplatform 1.13).
