plugins { id("odysseus.jvm.library") }
dependencies {
    api(project(":core:model"))
    api(project(":domain:enforcement"))
    api(project(":domain:tamper"))
    api(project(":domain:webfilter"))
    api(project(":domain:detection"))
    api(project(":domain:support"))
    api(project(":domain:commitment"))
    testImplementation(libs.coroutines.test)
}
