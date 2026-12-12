pluginManagement {
    repositories {
        gradlePluginPortal()
        maven("https://maven.fabricmc.net/")
    }
}

rootProject.name = "ServerUnneedGlobalIP"

include(":core")
include(":Fabric:26.3")
