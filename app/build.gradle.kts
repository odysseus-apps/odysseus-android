import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.hilt)
    alias(libs.plugins.ksp)
}

android {
    namespace = "app.odysseus"
    compileSdk = 35
    defaultConfig {
        applicationId = "app.odysseus"
        minSdk = 30
        targetSdk = 35
        versionCode = 2
        versionName = "0.1.1"
    }
    // Release signing comes from a properties file kept outside the repository (ODYSSEUS_SIGNING, or ~/.odysseus-signing.properties).
    val signingFile = file(System.getenv("ODYSSEUS_SIGNING") ?: "${System.getProperty("user.home")}/.odysseus-signing.properties")
    signingConfigs {
        if (signingFile.exists()) create("release") {
            val p = Properties().apply { signingFile.inputStream().use { load(it) } }
            storeFile = file(p.getProperty("storeFile")); storePassword = p.getProperty("storePassword")
            keyAlias = p.getProperty("keyAlias"); keyPassword = p.getProperty("keyPassword")
        }
    }
    buildTypes {
        release {
            // Not minified: an optimised build must be tested on a device first (reflection users: Hilt, Tink, SQLCipher, LiteRT).
            isMinifyEnabled = false
            if (signingFile.exists()) signingConfig = signingConfigs.getByName("release")
        }
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    buildFeatures { compose = true }
    androidResources { noCompress += "tflite" }
}

kotlin { compilerOptions { jvmTarget.set(JvmTarget.JVM_17) } }

android { testOptions.unitTests.isIncludeAndroidResources = true }
tasks.matching { it.name == "testReleaseUnitTest" }.configureEach { enabled = false }
dependencies {
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test)
    testImplementation(libs.robolectric)
    testImplementation(libs.junit4)
    testRuntimeOnly(libs.junit.vintage)
    testImplementation(libs.activity.compose)
    testImplementation(project(":domain:activity"))
    testImplementation(project(":feature:intervention"))
    testImplementation(project(":domain:commitment"))
    debugImplementation(libs.compose.ui.test.manifest)
    implementation(project(":core:model"))
    implementation(project(":core:designsystem"))
    implementation(project(":domain:runtime"))
    implementation(project(":domain:commitment"))
    implementation(project(":domain:support"))
    implementation(project(":domain:webfilter"))
    implementation(project(":domain:enforcement"))
    implementation(project(":platform:storage"))
    implementation(project(":platform:device"))
    implementation(project(":platform:monitor"))
    implementation(project(":feature:setup"))
    implementation(project(":feature:home"))
    implementation(project(":feature:unlock"))
    implementation(project(":feature:partner"))
    implementation(project(":domain:partner"))
    implementation(libs.core.ktx)
    implementation(libs.appcompat)
    implementation(libs.activity.compose)
    implementation(libs.navigation.compose)
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.hilt.navigation.compose)
    implementation(libs.lifecycle.runtime.compose)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
}
