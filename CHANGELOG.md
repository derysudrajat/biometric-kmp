# Changelog

## Unreleased (0.2.0)
- New optional `BiometricRequest.summary` (`BiometricSummary`): bulleted or plain list. Android shows it in the prompt body (`BodyContent.VerticalList`); iOS displays it in the native UIKit pre-authentication review sheet (or appends it to `localizedReason` when `reviewSheetMode = Never`).
- New optional `BiometricRequest.fallbacks` (`BiometricFallback`, `BiometricFallbackIcon`): Android maps them to `Fallback.CustomOption` ("Verify another way"). On iOS, the native review sheet lists all fallbacks upfront with SF Symbols; when `reviewSheetMode = Never`, tapping the fallback button after a failed attempt opens a native `UIAlertController` action sheet listing all fallbacks plus passcode when `allowDeviceCredential = true`.
- New `BiometricRequest.reviewSheetMode` (`BiometricReviewSheetMode`: `WhenNeeded` default, `Always`, `Never`) and `BiometricRequest.iosOptions` (`IosBiometricOptions`: `confirmButtonText`, `fallbackButtonText`, `passcodeButtonText`, `accentColorArgb`).
- New cross-platform `rememberBiometricLauncher(reviewSheet, onResult)` overload and `BiometricReviewScope` in `biometric-kmp-compose` (zero new dependencies). When `reviewSheet` is non-null, both Android and iOS render the custom Compose sheet before calling the OS prompt (with summary/fallbacks stripped on `confirm()` to avoid duplication); when `null`, native defaults are used.
- New result `BiometricResult.FallbackSelected(fallback)`. On iOS, `LAErrorUserFallback` now returns it (it was `Canceled` before) when a fallback is set.
- Validation: at most `BiometricRequest.MAX_FALLBACKS` (4) options, counting the device credential; fallback ids and texts must be unique; non-blank checks on `IosBiometricOptions` labels.
- Binary-incompatible: the `BiometricRequest` constructor and `copy` have new defaulted parameters (`summary`, `fallbacks`, `reviewSheetMode`, `iosOptions`). Source-compatible thanks to defaults. Existing 1-arg `rememberBiometricLauncher(onResult)` is unchanged. Recompile.

## 0.1.0 — 2026-12-30
- Initial project: `biometric-kmp` (Android: androidx.biometric 1.4.0, iOS: LocalAuthentication) and `biometric-kmp-compose` (`rememberBiometricLauncher`).
- Public API (ABI) validation with committed `api/` dumps; `@InternalBiometricApi` excluded.
- Error-code mapping tests for Android (`BiometricPrompt.ERROR_*`) and iOS (`LAError*`).
- Minimum iOS version: 14 (same as Compose Multiplatform 1.13).
