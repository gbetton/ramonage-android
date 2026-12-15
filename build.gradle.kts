import io.gitlab.arturbosch.detekt.Detekt

plugins {
    alias(libs.plugins.android.application) apply false
    // Not applied: the Android plugin compiles Kotlin itself. Declared to choose the Kotlin version it uses.
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.openapi.generator) apply false
    alias(libs.plugins.kover) apply false
    alias(libs.plugins.spotless)
    alias(libs.plugins.detekt)
}

val ktlintVersion = libs.versions.ktlint.get()

spotless {
    // Targets list source folders explicitly: scanning the whole tree would also walk the build/ directories.
    kotlin {
        target("app/src/**/*.kt")
        ktlint(ktlintVersion).editorConfigOverride(
            // Composable functions are named like types, as the Compose guidelines require.
            mapOf("ktlint_function_naming_ignore_when_annotated_with" to "Composable"),
        )
    }
    kotlinGradle {
        target("*.gradle.kts", "app/*.gradle.kts")
        ktlint(ktlintVersion)
    }
    format("misc") {
        target(
            "*.md",
            "docs/**/*.md",
            ".github/**/*.md",
            ".github/**/*.yml",
            "app/src/**/*.xml",
            "config/**/*.yml",
            "gradle/*.toml",
            "gradle.properties",
            ".gitignore",
            ".editorconfig",
            ".gitleaks.toml",
        )
        trimTrailingWhitespace()
        endWithNewline()
    }
}

detekt {
    buildUponDefaultConfig = true
    config.setFrom(files("config/detekt/detekt.yml"))
    source.setFrom(files("app/src/main/kotlin", "app/src/test/kotlin"))
    parallel = true
}

tasks.withType<Detekt>().configureEach {
    // The highest JVM target detekt 1.23 knows; it only affects type resolution in analysis.
    jvmTarget = "22"
    reports {
        html.required.set(true)
        sarif.required.set(true)
        xml.required.set(false)
        txt.required.set(false)
        md.required.set(false)
    }
}

// Every check of the app, as run before each commit (scripts/check.sh) and in CI.
tasks.register("checkAll") {
    group = "verification"
    description = "Checks formatting, static analysis, lint, tests, coverage and the debug and staging builds."
    dependsOn(
        "spotlessCheck",
        "detekt",
        ":app:lintDebug",
        ":app:testDebugUnitTest",
        ":app:koverVerifyDebug",
        ":app:assembleDebug",
        ":app:assembleStaging",
    )
}
