plugins {
    id("odysseus.android.library")
    id("odysseus.android.compose")
    alias(libs.plugins.hilt)
    alias(libs.plugins.ksp)
}
dependencies {
    implementation(project(":core:designsystem"))
    implementation(project(":domain:commitment"))
    implementation(project(":domain:partner"))
    implementation(project(":domain:activity"))
    implementation(project(":platform:device"))
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.hilt.navigation.compose)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.lifecycle.runtime.compose)
}
