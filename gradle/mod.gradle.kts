// Shared settings for the version modules of each runtime. Read by <runtime>/build.gradle.kts

val runtime = project.parent!!

if (runtime.name == "Forge") extra["minecraft"] = catalogVersion("forge-minecraft")
extra["loader"] = loader()
extra["minimumLoader"] = minimumLoader()

nameJar()
readSharedSources()
embedCore()
includeLicenses()

/** Loader version used for the build. */
fun loader() = catalogVersion(if (runtime.name == "Fabric") "fabric-loader" else runtime.name.lowercase())

/** Minimum loader version required from users. */
fun minimumLoader() = catalogVersion("${runtime.name.lowercase()}-min")

/** Version for this Minecraft in gradle/libs.versions.toml. */
fun catalogVersion(name: String): String {
    val catalog = rootProject.the<VersionCatalogsExtension>().named("libs")
    return catalog.findVersion("$name-mc${project.name.replace(".", "")}").get().requiredVersion
}

/** Adds the loader version to the mod version, so that the name changes even when only the loader is updated. */
fun nameJar() {
    configure<BasePluginExtension> {
        archivesName = "serverunneedglobalip-$version-${runtime.name.lowercase()}-${project.name}"
    }
    tasks.withType<AbstractArchiveTask>().configureEach { archiveVersion = loader() }
}

fun readSharedSources() {
    val sourceSets = the<SourceSetContainer>()
    val main = sourceSets["main"]
    // Only Fabric has a separate source set for the client
    val client = sourceSets.findByName("client") ?: main

    main.readFrom(rootProject.file("core/java21/src/minecraft"))
    main.readFrom(rootProject.file("core/java21/src/minecraft-${project.name}"))
    main.readFrom(runtime.file("src/main"))
    client.readFrom(rootProject.file("core/java21/src/minecraftClient"))
    client.readFrom(rootProject.file("core/java21/src/minecraftClient-${project.name}"))
    client.readFrom(runtime.file("src/client"))
}

fun SourceSet.readFrom(directory: File) {
    java.srcDir(directory.resolve("java"))
    resources.srcDir(directory.resolve("resources"))
}

fun embedCore() {
    val embed =
        configurations.create("embed") {
            isCanBeConsumed = false
            isTransitive = false
        }

    dependencies {
        "implementation"(project(":core:java21"))
        embed(project(":core:java21"))
    }

    tasks.named<Jar>("jar") {
        from(zipTree(embed.elements.map { it.single() })) { exclude("META-INF/MANIFEST.MF") }
    }
}

fun includeLicenses() {
    tasks.named<Jar>("jar") {
        from(rootProject.file("LICENSE"))
        from(rootProject.file("licenses")) { into("licenses") }
    }
}
