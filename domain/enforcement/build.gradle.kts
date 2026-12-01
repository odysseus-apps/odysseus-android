plugins { id("odysseus.jvm.library") }
dependencies {
    api(project(":core:model"))
    testImplementation(libs.coroutines.test)
}
