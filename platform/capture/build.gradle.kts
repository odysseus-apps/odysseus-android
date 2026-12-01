plugins { id("odysseus.android.library") }
dependencies {
    api(project(":core:model"))
    implementation(libs.coroutines.android)
    implementation(libs.core.ktx)
}
