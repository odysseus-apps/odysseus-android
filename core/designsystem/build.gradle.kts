plugins {
    id("odysseus.android.library")
    id("odysseus.android.compose")
}
android { testOptions.unitTests.isIncludeAndroidResources = true }
// Compose UI tests need the test activity from ui-test-manifest, which must stay debug-only (it would leak into the
// release app). So these tests run for the debug variant only.
tasks.matching { it.name == "testReleaseUnitTest" }.configureEach { enabled = false }
dependencies {
    // Compose UI tests on the JVM (Robolectric) — JUnit 4 rules run on the JUnit 5 platform via the vintage engine.
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test)
    testImplementation(libs.robolectric)
    testImplementation(libs.junit4)
    testRuntimeOnly(libs.junit.vintage)
    debugImplementation(libs.compose.ui.test.manifest)
}
