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
    implementation(libs.fabric.api)
    implementation(project(":core"))
    embed(project(":core"))
    implementation(libs.night.config.core)
    implementation(libs.night.config.toml)
    include(libs.night.config.core)
    include(libs.night.config.toml)
    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}

tasks.test {
    useJUnitPlatform()
    systemProperty("junit.jupiter.execution.timeout.default", "5s")
    systemProperty("junit.jupiter.execution.timeout.thread.mode.default", "separate_thread")
}

tasks.processResources {
    val properties = mapOf("version" to version)
    inputs.properties(properties)
    filesMatching("fabric.mod.json") { expand(properties) }
}

tasks.jar {
    from(zipTree(embed.elements.map { it.single() })) { exclude("META-INF/MANIFEST.MF") }
}
