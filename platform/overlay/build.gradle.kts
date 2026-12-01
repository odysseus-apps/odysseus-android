plugins {
    id("odysseus.android.library")
    id("odysseus.android.compose")
}
dependencies {
    implementation(libs.lifecycle.runtime)
    implementation(libs.savedstate)
}
