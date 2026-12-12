plugins { alias(libs.plugins.fabric.loom) }

base.archivesName = "serverunneedglobalip-fabric-26.3"

java.toolchain.languageVersion = JavaLanguageVersion.of(25)

loom {
    splitEnvironmentSourceSets()
    mods {
        register("serverunneedglobalip") {
            sourceSet(sourceSets.main.get())
            sourceSet(sourceSets["client"])
        }
    }
}

val embed = configurations.create("embed") {
    isCanBeConsumed = false
    isTransitive = false
}

dependencies {
    minecraft(libs.minecraft)
    implementation(libs.fabric.loader)
    implementation(project(":core"))
    embed(project(":core"))
}

tasks.processResources {
    val properties = mapOf("version" to version)
    inputs.properties(properties)
    filesMatching("fabric.mod.json") { expand(properties) }
}

tasks.jar {
    from(zipTree(embed.elements.map { it.single() })) { exclude("META-INF/MANIFEST.MF") }
}
