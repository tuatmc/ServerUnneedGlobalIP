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

for (runtime in listOf("Fabric", "Forge", "NeoForge")) {
    rootDir.resolve(runtime).listFiles { file -> file.resolve("gradle.properties").isFile }!!.sorted().forEach {
        include(":$runtime:${it.name}")
    }
}
