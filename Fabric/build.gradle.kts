import net.fabricmc.loom.api.LoomGradleExtensionAPI

subprojects {
    // 難読化されている1.21.1だけがfabric-loom-remapを使う
    listOf("net.fabricmc.fabric-loom", "net.fabricmc.fabric-loom-remap").forEach {
        pluginManager.withPlugin(it) {
            configure<BasePluginExtension> {
                archivesName = "serverunneedglobalip-fabric-${project.name}"
            }
            readSharedSources()
            embedLibraries()
            fillModJson()
        }
    }
}

fun Project.readSharedSources() {
    val loom = the<LoomGradleExtensionAPI>()
    loom.splitEnvironmentSourceSets()

    val sourceSets = the<SourceSetContainer>()
    val shared = rootProject.file("core/src")
    sourceSets.named("main") {
        java.srcDirs(shared.resolve("minecraft/java"), rootProject.file("Fabric/src/main/java"))
        resources.srcDirs(
            shared.resolve("minecraft/resources"),
            rootProject.file("Fabric/src/main/resources"),
        )
    }
    sourceSets.named("client") {
        java.srcDirs(
            shared.resolve("minecraftClient/java"),
            rootProject.file("Fabric/src/client/java"),
        )
        resources.srcDir(shared.resolve("minecraftClient/resources"))
    }
    loom.mods.register("serverunneedglobalip") {
        sourceSet(sourceSets["main"])
        sourceSet(sourceSets["client"])
    }
}

fun Project.embedLibraries() {
    val embed =
        configurations.create("embed") {
            isCanBeConsumed = false
            isTransitive = false
        }

    dependencies {
        "implementation"(project(":core"))
        embed(project(":core"))
        listOf(rootProject.libs.night.config.core, rootProject.libs.night.config.toml).forEach {
            "implementation"(it)
            "include"(it)
        }
    }

    tasks.named<Jar>("jar") {
        from(zipTree(embed.elements.map { it.single() })) { exclude("META-INF/MANIFEST.MF") }
    }
}

fun Project.fillModJson() {
    val loom = the<LoomGradleExtensionAPI>()
    val toolchain = the<JavaPluginExtension>().toolchain
    tasks.named<ProcessResources>("processResources") {
        val minecraft = loom.minecraftVersion.get()
        val properties =
            mapOf(
                "version" to project.version,
                // 1.21.xは最後の数字が違うだけでも互換性がない
                "minecraft" to if (minecraft.startsWith("1.")) minecraft else "~$minecraft",
                "java" to toolchain.languageVersion.get(),
            )
        inputs.properties(properties)
        filesMatching("fabric.mod.json") { expand(properties) }
    }
}
