import groovy.json.JsonSlurper
import java.io.File
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

@Suppress("UNCHECKED_CAST")
fun buildState(): Map<String, Any> {
    val file = rootProject.file("build-state.json")
    if (!file.exists()) return emptyMap()
    return JsonSlurper().parse(file) as Map<String, Any>
}

val state = buildState()
val buildId = (project.findProperty("buildId") as String?)
    ?: (state["buildId"] as String? ?: "000000000")
val versionCodeValue = (project.findProperty("versionCode") as String?)?.toInt()
    ?: ((state["versionCode"] as? Number)?.toInt() ?: 1)
val phase = (project.findProperty("phase") as String?)
    ?: (state["phase"] as String? ?: "Pre-Alpha")
val versionNameValue =
    if (phase == "RTM") (project.findProperty("versionName") as String? ?: "1.0.0")
    else "$phase-$buildId"

val keystorePropertiesFile = File(
    System.getenv("PORTSIDE_KEYSTORE_PROPERTIES")
        ?: "/workspace/keys/Portside-Mobile/keystore.properties",
)
val keystoreProperties = Properties().apply {
    if (keystorePropertiesFile.isFile) {
        keystorePropertiesFile.inputStream().use { load(it) }
    }
}
val releaseSigningRequested = gradle.startParameter.taskNames.any {
    it.contains("release", ignoreCase = true)
}
if (releaseSigningRequested) {
    val requiredKeys = listOf("storeFile", "storePassword", "keyAlias", "keyPassword")
    val missing = requiredKeys.filter { keystoreProperties.getProperty(it).isNullOrBlank() }
    if (!keystorePropertiesFile.isFile || missing.isNotEmpty()) {
        throw GradleException(
            "Release signing is not configured: expected ${keystorePropertiesFile.absolutePath} " +
                "with keys $requiredKeys",
        )
    }
}

android {
    namespace = "com.bartku.portsidemobile"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.bartku.portsidemobile"
        minSdk = 26
        targetSdk = 36
        versionCode = versionCodeValue
        versionName = versionNameValue

        buildConfigField("String", "BUILD_ID", "\"$buildId\"")
        buildConfigField("String", "PHASE", "\"$phase\"")
    }

    signingConfigs {
        if (keystorePropertiesFile.isFile) {
            create("release") {
                storeFile = File(keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
                storeType = keystoreProperties.getProperty("storeType", "PKCS12")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            if (keystorePropertiesFile.isFile) {
                signingConfig = signingConfigs.getByName("release")
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlin {
        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
        }
    }

    packaging {
        resources.excludes += setOf(
            "/META-INF/{AL2.0,LGPL2.1}",
            "/META-INF/LICENSE.md",
            "/META-INF/NOTICE.md",
            "/META-INF/LICENSE",
            "/META-INF/NOTICE",
        )
    }
}

dependencies {
    implementation(project(":data"))
    implementation(project(":ssh"))
    implementation(project(":terminal-view"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.biometric)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.room.runtime)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.extended)

    debugImplementation(libs.compose.ui.tooling)
    debugImplementation(libs.compose.ui.test.manifest)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.test.junit)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test.junit4)
}

tasks.withType<Test>().configureEach {
    systemProperty(
        "roborazzi.test.record",
        providers.gradleProperty("roborazzi.test.record").orNull ?: "false",
    )
    systemProperty(
        "roborazzi.test.verify",
        providers.gradleProperty("roborazzi.test.verify").orNull ?: "true",
    )
}
