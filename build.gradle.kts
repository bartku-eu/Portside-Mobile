buildscript {
    dependencies {
        // AGP 9 compiles Kotlin through its built-in Kotlin support and resolves
        // the Kotlin Gradle plugin from the build classpath. The stack profile
        // pins Kotlin 2.4.21, so request it explicitly.
        classpath("org.jetbrains.kotlin:kotlin-gradle-plugin:2.4.21")
    }
}

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ksp) apply false
}
