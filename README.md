<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/banner/banner-dark@2x.png">
  <img alt="biometric-kmp: Biometric authentication for Kotlin Multiplatform" src="docs/banner/banner-light@2x.png">
</picture>

# biometric-kmp

Kotlin Multiplatform biometric authentication for **Android** and **iOS**, with a **Compose Multiplatform** launcher.

- Android: built on [androidx.biometric 1.4.0](https://developer.android.com/jetpack/androidx/releases/biometric) (`rememberAuthenticationLauncher`, no `FragmentActivity` needed).
- iOS: built on `LocalAuthentication` (Face ID / Touch ID / passcode).

> Status: early development (0.x). API may change.

## Screenshots

Same shared Compose UI on both platforms (`sample/`):

### Basic authentication

| | Android (fingerprint) | iOS (Face ID) |
|---|:---:|:---:|
| **Ready** | <img src="docs/images/android-home.png" width="240" alt="Android sample before authentication"> | <img src="docs/images/ios-home.png" width="240" alt="iOS sample before authentication"> |
| **Success** | <img src="docs/images/android-result.png" width="240" alt="Android sample after successful authentication"> | <img src="docs/images/ios-result.png" width="240" alt="iOS sample after successful authentication"> |

### Default: transaction summary & custom fallbacks

Without a custom sheet, Android renders the summary and fallbacks inside the OS `BiometricPrompt` (1.4.0), and iOS presents a native UIKit review sheet before Face ID / Touch ID:

| Android — OS summary prompt | Android — OS fallback sheet | iOS — Native UIKit review sheet |
|:---:|:---:|:---:|
| <img src="docs/images/android-native-summary.png" width="260" alt="Android OS BiometricPrompt showing transaction summary and Verify another way"> | <img src="docs/images/android-native-fallbacks.png" width="260" alt="Android OS BiometricPrompt fallback options sheet"> | <img src="docs/images/ios-native-review-sheet.png" width="200" alt="iOS native UIKit pre-prompt review sheet with summary, Face ID button, and fallback options"> |

### Custom Compose `reviewSheet` slot

Passing `reviewSheet = { scope -> ... }` to `rememberBiometricLauncher` renders your own Compose UI on both platforms; confirming launches a clean OS biometric prompt without duplicating the summary:

| Android — Custom Compose sheet | Android — OS prompt after confirm | iOS — Custom Compose sheet |
|:---:|:---:|:---:|
| <img src="docs/images/android-custom-sheet.png" width="260" alt="Android custom Material 3 review sheet"> | <img src="docs/images/android-custom-prompt.png" width="260" alt="Android OS BiometricPrompt after confirming custom sheet without duplicated summary"> | <img src="docs/images/ios-custom-sheet.png" width="200" alt="iOS custom Material 3 review sheet"> |

## Install

```kotlin
// commonMain
implementation("io.github.derysudrajat:biometric-kmp-compose:0.1.0")
// or without Compose
implementation("io.github.derysudrajat:biometric-kmp:0.1.0")
```

## Usage (Compose Multiplatform)

```kotlin
val launcher = rememberBiometricLauncher { result ->
    when (result) {
        BiometricResult.Success -> { /* unlocked */ }
        BiometricResult.Canceled -> { /* user dismissed */ }
        is BiometricResult.FallbackSelected -> { /* result.fallback.id, e.g. "password" */ }
        is BiometricResult.Failure -> { /* result.error, result.message */ }
    }
}

Button(onClick = {
    launcher.launch(
        BiometricRequest(
            title = "Unlock",
            reason = "Unlock your vault",          // shown on iOS
            strength = BiometricStrength.Strong,
            allowDeviceCredential = true,         // PIN / passcode fallback
        )
    )
}) { Text("Unlock") }
```

### Optional: transaction summary and custom fallbacks

Both are off by default. Turn them on per request:

```kotlin
BiometricRequest(
    title = "Confirm transfer",
    subtitle = "Sample Bank",
    reason = "Confirm your transfer",
    allowDeviceCredential = false,
    summary = BiometricSummary(
        title = "Transaction summary",
        items = listOf("Amount: Rp 1.500.000", "To: Budi Santoso", "Fee: Rp 0"),
        bulleted = true,                       // false = plain lines
    ),
    fallbacks = listOf(
        BiometricFallback(id = "password", text = "Use password", icon = BiometricFallbackIcon.Password),
        BiometricFallback(id = "qr", text = "Scan QR code", icon = BiometricFallbackIcon.QrCode),
    ),
    reviewSheetMode = BiometricReviewSheetMode.WhenNeeded, // default (WhenNeeded / Always / Never)
    iosOptions = IosBiometricOptions(
        confirmButtonText = "Confirm with Face ID",         // null = auto per biometry type
        fallbackButtonText = "Verify another way",
        passcodeButtonText = "Use passcode",
        accentColorArgb = 0xFF0066CC,                       // null = host app tint
    ),
)
```

When the user picks a fallback you get `BiometricResult.FallbackSelected(fallback)` and run that flow yourself.
At most `BiometricRequest.MAX_FALLBACKS` (4) options, and `allowDeviceCredential = true` uses one of them.

| | Android (androidx.biometric 1.4.0) | iOS (LocalAuthentication + UIKit) |
|---|---|---|
| Summary (default) | Shown inside the system `BiometricPrompt` as a bulleted or plain list (OS anti-spoofing UI, text only) | Shown in a native UIKit review sheet before Face ID / Touch ID (`reviewSheetMode = WhenNeeded` or `Always`). With `Never`, appended to `localizedReason` (Touch ID / passcode only) |
| Fallbacks (default) | All shown under "Verify another way", with icons | All shown upfront in the native UIKit review sheet with SF Symbols. With `Never`, tapping the fallback button after a failed attempt opens a native action sheet listing all fallbacks (plus passcode if `allowDeviceCredential = true`) |
| Custom Compose sheet | Pass `reviewSheet = { scope -> ... }` to `rememberBiometricLauncher` to show your own Compose UI on both Android and iOS (OS prompt runs without duplicating summary/fallbacks) | Same custom Compose slot replaces the native UIKit review sheet |

> Security note: review sheets (native UIKit on iOS, or a custom Compose `reviewSheet` slot on either platform) are rendered in app UI, not by the OS biometric window, so they do not carry Android `BiometricPrompt`'s OS-level anti-spoofing guarantee.

```kotlin
val launcher = rememberBiometricLauncher(
    reviewSheet = { scope ->
        // Your own Material 3 / branded ModalBottomSheet
        // scope.request, scope.isAuthenticating, scope.confirm(), scope.selectFallback(f), scope.cancel()
    },
    onResult = { result -> /* handle result */ },
)
```

Android without Compose: `registerBiometricLauncher { result -> }` on a `ComponentActivity` (call it during initialization).
iOS without Compose: `createBiometricLauncher { result -> }`.

## Platform notes

| | Android | iOS |
|---|---|---|
| Min version | API 24 | iOS 14 (same as Compose Multiplatform 1.13) |
| Required setup | Host is a `ComponentActivity` | `NSFaceIDUsageDescription` in Info.plist |
| Strong vs weak | Class 3 vs Class 2 | Face ID / Touch ID are always strong |
| Device credential | PIN / pattern / password | Device passcode |

Android limits: on API 28–29, `Strong` + `allowDeviceCredential` is not supported by the platform.

iOS note: when linking an app with a deployment target below 18.5, Xcode may warn that `libicu.icudtl_dat.o` "was built for newer iOS-simulator version (18.5)". That object is ICU data shipped by Compose Multiplatform, not code; the warning is harmless.

## Project structure

```
biometric-kmp/            core API (commonMain) + androidMain + iosMain
biometric-kmp-compose/    rememberBiometricLauncher()
sample/shared/            Compose Multiplatform sample UI (+ iOS framework "SampleShared")
sample/androidApp/        Android host app for the sample
sample/iosApp/            iOS host app (Xcode) for the sample
```

## Build

```bash
./gradlew :sample:androidApp:installDebug         # run sample on device/emulator
./gradlew :biometric-kmp:allTests                 # tests (Android host + iOS simulator)
./gradlew publishToMavenLocal                     # local publish, no signing needed
./gradlew checkKotlinAbi                          # public API check against api/ dumps
./gradlew updateKotlinAbi                         # after an intended public API change
```

### API compatibility

The public API of each library module is recorded in its `api/` folder (Kotlin built-in ABI validation). `checkKotlinAbi` fails when the public API changes without an updated dump, so breaking changes are always intentional and visible in review. Declarations marked `@InternalBiometricApi` are excluded and may change at any time.

iOS sample: run `scripts/run-ios-simulator.sh` (also available as the **iosApp (Simulator)** run configuration in Android Studio), or open `sample/iosApp/iosApp.xcodeproj` in Xcode and run on a simulator. Simulate Face ID with **Features → Face ID → Enrolled**, then **Matching Face** / **Non-matching Face** while the prompt is open.

Emulator fingerprint: enroll a fingerprint in Settings, then `adb -e emu finger touch 1` while the prompt is open.

## License

Apache License 2.0. See [LICENSE](LICENSE).
