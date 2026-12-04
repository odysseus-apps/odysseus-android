plugins { id("odysseus.jvm.library") }
dependencies {
    api(project(":core:model"))
    api(project(":domain:partner"))
}
