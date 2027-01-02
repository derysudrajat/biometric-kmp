plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kotlin.multiplatform.library)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.maven.publish)
}

@OptIn(org.jetbrains.kotlin.gradle.dsl.abi.ExperimentalAbiValidation::class)
kotlin {
    explicitApi()

    // Public API (ABI) check: `./gradlew checkKotlinAbi`; after an intended API change run `updateKotlinAbi`.
    abiValidation {
        filters {
            exclude {
                annotatedWith.add("io.github.derysudrajat.biometric.InternalBiometricApi")
            }
        }
    }
    jvmToolchain(17)

    android {
        namespace = "io.github.derysudrajat.biometric.compose"
        compileSdk {
            version = release(libs.versions.android.compileSdk.get().toInt()) {
                minorApiLevel = libs.versions.android.compileSdkMinor.get().toInt()
            }
        }
        minSdk = libs.versions.android.minSdk.get().toInt()
    }

    iosArm64()
    iosSimulatorArm64()

    sourceSets {
        commonMain.dependencies {
            api(project(":biometric-kmp"))
            implementation(libs.compose.runtime)
            implementation(libs.compose.runtime.saveable)
        }
        androidMain.dependencies {
            implementation(libs.androidx.biometric.compose)
        }
    }
}

mavenPublishing {
    publishToMavenCentral()
    if (providers.gradleProperty("signingInMemoryKey").isPresent ||
        providers.gradleProperty("signing.keyId").isPresent
    ) {
        signAllPublications()
    }
}
