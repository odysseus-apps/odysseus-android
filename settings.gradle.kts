pluginManagement {
    includeBuild("build-logic")
    repositories { google(); mavenCentral(); gradlePluginPortal() }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories { google(); mavenCentral() }
}
rootProject.name = "Odysseus"
include(":core:model")
include(":core:designsystem")
include(":domain:commitment")
include(":domain:partner")
include(":domain:policy")
include(":domain:enforcement")
include(":domain:tamper")
include(":domain:webfilter")
include(":domain:detection")
include(":domain:support")
include(":domain:activity")
include(":domain:runtime")
include(":platform:storage")
include(":platform:device")
include(":platform:ml")
include(":platform:capture")
include(":platform:overlay")
include(":platform:monitor")
include(":feature:intervention")
include(":feature:setup")
include(":feature:home")
include(":feature:unlock")
include(":feature:partner")
include(":app")
