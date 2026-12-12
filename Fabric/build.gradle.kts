import net.fabricmc.loom.api.LoomGradleExtensionAPI

subprojects {
    pluginManager.withPlugin("net.fabricmc.fabric-loom") {
        configure<BasePluginExtension> { archivesName = "serverunneedglobalip-fabric-${project.name}" }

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

        val toolchain = the<JavaPluginExtension>().toolchain
        tasks.named<ProcessResources>("processResources") {
            val properties =
                mapOf(
                    "version" to project.version,
                    "minecraft" to loom.minecraftVersion.get(),
                    "java" to toolchain.languageVersion.get(),
                )
            inputs.properties(properties)
            filesMatching("fabric.mod.json") { expand(properties) }
        }

        tasks.named<Jar>("jar") {
            from(zipTree(embed.elements.map { it.single() })) { exclude("META-INF/MANIFEST.MF") }
        }
    }
}
