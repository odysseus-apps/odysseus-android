plugins { id("odysseus.android.library") }
dependencies {
    api(project(":core:model"))
    implementation(libs.core.ktx)
}
