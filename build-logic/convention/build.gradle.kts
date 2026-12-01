plugins { `kotlin-dsl` }
dependencies {
    compileOnly(libs.android.gradle)
    compileOnly(libs.kotlin.gradle)
    compileOnly(libs.compose.compiler.gradle)
}
gradlePlugin {
    plugins {
        register("jvmLibrary") { id = "odysseus.jvm.library"; implementationClass = "JvmLibraryPlugin" }
        register("androidLibrary") { id = "odysseus.android.library"; implementationClass = "AndroidLibraryPlugin" }
        register("androidCompose") { id = "odysseus.android.compose"; implementationClass = "AndroidComposePlugin" }
    }
}
