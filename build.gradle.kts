// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.compose.compiler) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.spotless)
}

val stagedKotlinFiles = providers.environmentVariable("SPOTLESS_STAGED_KT").orNull?.lines()?.filter(String::isNotBlank)

val stagedKotlinGradleFiles = providers.environmentVariable("SPOTLESS_STAGED_KTS").orNull?.lines()?.filter(String::isNotBlank)

spotless {
    kotlin {
        val defaultTargets =
            listOf(
                "app/src/main/java/io/github/miuzarte/**/*.kt",
                "app/src/test/java/io/github/miuzarte/**/*.kt",
                "app/src/androidTest/java/io/github/miuzarte/**/*.kt",
            )
        target(*(stagedKotlinFiles?.takeIf { it.isNotEmpty() } ?: defaultTargets).toTypedArray())
        ktfmt(libs.versions.ktfmt.get()).kotlinlangStyle().configure { it.setMaxWidth(140) }
    }
    kotlinGradle {
        val defaultTargets = listOf("*.gradle.kts", "app/*.gradle.kts")
        target(*(stagedKotlinGradleFiles?.takeIf { it.isNotEmpty() } ?: defaultTargets).toTypedArray())
        ktfmt(libs.versions.ktfmt.get()).kotlinlangStyle().configure { it.setMaxWidth(140) }
    }
}
