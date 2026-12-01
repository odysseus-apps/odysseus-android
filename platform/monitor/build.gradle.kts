plugins {
    id("odysseus.android.library")
    id("odysseus.android.compose")
    alias(libs.plugins.hilt)
    alias(libs.plugins.ksp)
}
dependencies {
    api(project(":domain:runtime"))
    implementation(project(":platform:capture"))
    implementation(project(":platform:ml"))
    implementation(project(":platform:overlay"))
    implementation(project(":platform:device"))
    implementation(project(":feature:intervention"))
    implementation(project(":core:designsystem"))
    implementation(libs.core.ktx)
    implementation(libs.coroutines.android)
    implementation(libs.lifecycle.service)
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
}
