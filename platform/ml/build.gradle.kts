plugins { id("odysseus.android.library") }
dependencies {
    api(project(":domain:detection"))
    implementation(libs.litert)
}
