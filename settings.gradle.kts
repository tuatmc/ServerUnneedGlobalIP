pluginManagement {
    repositories {
        gradlePluginPortal()
        maven("https://maven.fabricmc.net/")
        maven("https://maven.minecraftforge.net/")
    }
}

rootProject.name = "ServerUnneedGlobalIP"

include(":core:java8")
include(":core:java21")
include(":Fabric:26.4")
include(":Fabric:26.3")
include(":Fabric:26.2")
include(":Fabric:26.1")
include(":Fabric:1.21.1")
include(":Forge:26.4")
include(":Forge:26.3")
include(":Forge:26.2")
include(":Forge:26.1")
include(":Forge:1.21.1")
include(":NeoForge:26.4")
include(":NeoForge:26.3")
include(":NeoForge:26.2")
include(":NeoForge:26.1")
include(":NeoForge:1.21.1")
