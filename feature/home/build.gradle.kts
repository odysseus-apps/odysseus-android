plugins {
    id("odysseus.android.library")
    id("odysseus.android.compose")
    alias(libs.plugins.hilt)
    alias(libs.plugins.ksp)
}
android { testOptions.unitTests.isIncludeAndroidResources = true }
tasks.matching { it.name == "testReleaseUnitTest" }.configureEach { enabled = false }
dependencies {
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test)
    testImplementation(libs.robolectric)
    testImplementation(libs.activity.compose)
    testImplementation(libs.junit4)
    testRuntimeOnly(libs.junit.vintage)
    debugImplementation(libs.compose.ui.test.manifest)
    implementation(project(":core:designsystem"))
    implementation(project(":domain:commitment"))
    implementation(project(":domain:activity"))
    implementation(project(":domain:enforcement"))
    implementation(project(":platform:device"))
    implementation(libs.hilt.android)
    implementation(libs.core.ktx)
    ksp(libs.hilt.compiler)
    implementation(libs.hilt.navigation.compose)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.lifecycle.runtime.compose)
}
