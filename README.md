# biometric-kmp

Kotlin Multiplatform biometric authentication for **Android** and **iOS**, with a **Compose Multiplatform** launcher.

- Android: built on [androidx.biometric 1.4.0](https://developer.android.com/jetpack/androidx/releases/biometric) (`rememberAuthenticationLauncher`, no `FragmentActivity` needed).
- iOS: built on `LocalAuthentication` (Face ID / Touch ID / passcode).

> Status: early development (0.x). API may change.

## Install

```kotlin
// commonMain
implementation("io.github.derysudrajat:biometric-kmp-compose:<version>")
// or without Compose
implementation("io.github.derysudrajat:biometric-kmp:<version>")
```

## Usage (Compose Multiplatform)

```kotlin
val launcher = rememberBiometricLauncher { result ->
    when (result) {
        BiometricResult.Success -> { /* unlocked */ }
        BiometricResult.Canceled -> { /* user dismissed */ }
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
