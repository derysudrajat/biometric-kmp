rootProject.name = "biometric-kmp"

pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
    }
}

include(
    ":biometric-kmp",
    ":biometric-kmp-compose",
    ":sample:shared",
    ":sample:androidApp",
)
