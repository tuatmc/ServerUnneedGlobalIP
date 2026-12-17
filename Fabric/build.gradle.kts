import net.fabricmc.loom.api.LoomGradleExtensionAPI

subprojects {
    // 難読化されている1.21.1だけがfabric-loom-remapを使う
    listOf("net.fabricmc.fabric-loom", "net.fabricmc.fabric-loom-remap").forEach {
        pluginManager.withPlugin(it) {
            the<LoomGradleExtensionAPI>().splitEnvironmentSourceSets()
            apply(from = rootProject.file("gradle/mod.gradle.kts"))
            registerMod()
            includeLibraries()
            includeNightConfigLicense()
            fillModJson()
        }
    }
}

fun Project.registerMod() {
    val sourceSets = the<SourceSetContainer>()
    the<LoomGradleExtensionAPI>().mods.register("serverunneedglobalip") {
        sourceSet(sourceSets["main"])
        sourceSet(sourceSets["client"])
    }
}

fun Project.includeLibraries() {
    dependencies {
        listOf(rootProject.libs.jsch, rootProject.libs.night.config.core, rootProject.libs.night.config.toml).forEach {
            "implementation"(it)
            "include"(it)
        }
    }
}

fun Project.includeNightConfigLicense() {
    tasks.named<Jar>("jar") { from(rootProject.file("Fabric/licenses")) { into("licenses") } }
}

fun Project.fillModJson() {
    val loom = the<LoomGradleExtensionAPI>()
    val toolchain = the<JavaPluginExtension>().toolchain
    val minimumLoader = extra["minimumLoader"]
    tasks.named<ProcessResources>("processResources") {
        val minecraft = loom.minecraftVersion.get()
        val properties =
            mapOf(
                "version" to project.version,
                "loader" to minimumLoader,
                // 1.21.xは最後の数字が違うだけでも互換性がない
                "minecraft" to if (minecraft.startsWith("1.")) minecraft else "~$minecraft",
                "java" to toolchain.languageVersion.get(),
            )
        inputs.properties(properties)
        filesMatching("fabric.mod.json") { expand(properties) }
    }
}
