plugins {
    id("odysseus.android.library")
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}
dependencies {
    api(project(":core:model"))
    api(project(":domain:enforcement"))
    implementation(libs.serialization.json)
    implementation(libs.datastore)
    implementation(libs.tink)
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)
    implementation(libs.sqlcipher)
    implementation(libs.sqlite)
}
