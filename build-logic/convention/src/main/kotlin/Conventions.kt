import com.android.build.api.dsl.CommonExtension
import com.android.build.gradle.LibraryExtension
import org.gradle.api.JavaVersion
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.api.plugins.JavaPluginExtension
import org.gradle.api.tasks.testing.Test
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinJvmProjectExtension

/** One place for the toolchain decisions shared by every module. */
internal const val COMPILE_SDK = 35
internal const val MIN_SDK = 30
internal val JAVA = JavaVersion.VERSION_17
/** copy() of a data class keeps its constructor's visibility, so validated types stay valid. */
internal val KOTLIN_FLAGS = listOf("-Xconsistent-data-class-copy-visibility")

internal fun Project.lib(alias: String) =
    extensions.getByType(VersionCatalogsExtension::class.java).named("libs").findLibrary(alias).get()

/** Pure-Kotlin module (core:model, domain:*). JUnit 5. */
class JvmLibraryPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("org.jetbrains.kotlin.jvm")
        extensions.configure<JavaPluginExtension> { sourceCompatibility = JAVA; targetCompatibility = JAVA }
        extensions.configure<KotlinJvmProjectExtension> { compilerOptions { jvmTarget.set(JvmTarget.JVM_17); allWarningsAsErrors.set(true); freeCompilerArgs.addAll(KOTLIN_FLAGS) } }
        tasks.withType<Test>().configureEach { useJUnitPlatform() }
        dependencies {
            add("testImplementation", lib("junit5-api"))
            add("testImplementation", lib("junit5-params"))
            add("testImplementation", "org.jetbrains.kotlin:kotlin-test-junit5")
            add("testRuntimeOnly", lib("junit5-engine"))
        }
    }
}

internal fun Project.configureAndroid(ext: CommonExtension<*, *, *, *, *, *>) {
    ext.compileSdk = COMPILE_SDK
    ext.defaultConfig.minSdk = MIN_SDK
    ext.compileOptions { sourceCompatibility = JAVA; targetCompatibility = JAVA }
    extensions.configure<org.jetbrains.kotlin.gradle.dsl.KotlinAndroidProjectExtension> { compilerOptions { jvmTarget.set(JvmTarget.JVM_17); freeCompilerArgs.addAll(KOTLIN_FLAGS) } }
}

/** Android library (platform:*, feature:*). */
class AndroidLibraryPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("com.android.library")
        pluginManager.apply("org.jetbrains.kotlin.android")
        extensions.configure<LibraryExtension> {
            configureAndroid(this)
            namespace = "app.odysseus." + path.removePrefix(":").replace(':', '.').replace('-', '_')
            testOptions.unitTests.all { it.useJUnitPlatform() }
        }
        dependencies {
            add("testImplementation", lib("junit5-api"))
            add("testImplementation", "org.jetbrains.kotlin:kotlin-test-junit5")
            add("testRuntimeOnly", lib("junit5-engine"))
        }
    }
}

/** Adds Compose to an Android module. */
class AndroidComposePlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("org.jetbrains.kotlin.plugin.compose")
        extensions.configure<CommonExtension<*, *, *, *, *, *>>("android") { buildFeatures.compose = true }
        dependencies {
            val bom = platform(lib("compose-bom"))
            add("implementation", bom)
            add("implementation", lib("compose-ui"))
            add("implementation", lib("compose-foundation"))
            add("implementation", lib("compose-material3"))
            add("implementation", lib("compose-tooling-preview"))
            add("debugImplementation", lib("compose-tooling"))
        }
    }
}
