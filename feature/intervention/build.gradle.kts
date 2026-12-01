plugins {
    id("odysseus.android.library")
    id("odysseus.android.compose")
}
dependencies {
    api(project(":core:model"))
    implementation(project(":core:designsystem"))
}
