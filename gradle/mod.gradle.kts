// Shared settings for the version modules of each runtime. Read by <runtime>/build.gradle.kts

import org.gradle.util.GradleVersion

val runtime = project.parent!!
val core = property("core") as String
val end = Ends.valueOf(providers.gradleProperty("end").getOrElse("oldest").uppercase())

extra["minecraft"] = versionAt("minecraft", end)
extra["loader"] = versionAt("loader", end)
if (hasProperty("fabricApiRange")) extra["fabricApi"] = versionAt("fabricApi", end)
extra["javaLevel"] = javaLevel()
extra["gameJava"] = gameJava()

checkDeclaration()
checkVariants()
chooseJava()
nameJar()
readSharedSources()
includeIcon()
if (core == "java8") fillMixinLevel()
if (core == "java8" && runtime.name != "Fabric") {
    apply(plugin = "com.gradleup.shadow")
} else {
    embedCore()
    includeLicenses()
}
if (end == Ends.NEWEST) useNewestVersions()

/** Ends of the ranges that a module can be compiled against. The jar is always built with the oldest. */
enum class Ends {
    OLDEST,
    NEWEST,
}

/**
 * Returns the lower bound, or the inclusive upper bound. An open range has the newest version in its own property.
 * oldestBuildable<Name> replaces a lower bound that the Gradle plugin cannot prepare.
 */
fun versionAt(name: String, end: Ends): String {
    val suffix = name.replaceFirstChar(Char::uppercase)
    return when (end) {
        Ends.OLDEST -> findProperty("oldestBuildable$suffix") as String? ?: boundsOf(name).first()
        Ends.NEWEST -> findProperty("newest$suffix") as String? ?: boundsOf(name).last()
    }
}

fun boundsOf(name: String) = (property("${name}Range") as String).trim('[', ']', '(', ')').split(",")

fun checkDeclaration() {
    check(version != Project.DEFAULT_VERSION) { "$path: version is missing" }
    check(boundsOf("minecraft").first() == name) { "$path: minecraftRange must start with $name" }
    listOf("minecraft", "loader", "fabricApi").filter { hasProperty("${it}Range") }.forEach {
        val open = (property("${it}Range") as String).endsWith(")")
        val newest = "newest${it.replaceFirstChar(Char::uppercase)}"
        check(open == hasProperty(newest)) { "$path: $newest is needed if and only if ${it}Range has no last version" }
    }
}

/** Fails on a variant that is not named after a module that reads it, because it would be skipped without a message. */
fun checkVariants() {
    val runtimes = rootProject.childProjects.values.filter { it.name != "core" }
    checkVariants("core/$core/src", runtimes.flatMap { it.childProjects.values })
    checkVariants("${runtime.name}/$core/src", runtime.childProjects.values)
}

fun checkVariants(source: String, readers: Collection<Project>) {
    val versions = readers.filter { it.property("core") == core }.map { it.name }
    val unknown = foldersIn(source).filter { "-" in it && it.substringAfter("-") !in versions }
    check(unknown.isEmpty()) { "$source: no module is named after the variant ${unknown.joinToString()}" }
}

fun foldersIn(source: String) = rootProject.file(source).list().orEmpty().toList()

/**
 * Java version of the classes. With core/java8, it is the one of the oldest Minecraft in the range, because its classes
 * and those of the loader cannot be compiled against with less.
 */
fun javaLevel() = if (core == "java8") oldJavaOf(name) else core.removePrefix("java").toInt()

/** Java version that runs Minecraft in development. */
fun gameJava(): JavaLanguageVersion {
    val minecraft = extra["minecraft"] as String
    return if (core == "java8") JavaLanguageVersion.of(oldJavaOf(minecraft)) else javaOf(minecraft)
}

/** Java version that Mojang ships with a Minecraft before 1.20.5. */
fun oldJavaOf(minecraft: String): Int {
    val version = GradleVersion.version(minecraft)
    return when {
        version < GradleVersion.version("1.17") -> 8
        version < GradleVersion.version("1.18") -> 16
        else -> 17
    }
}

/** Both ends use the same compiler, so that their classes can be compared. */
fun chooseJava() {
    val toolchains = the<JavaToolchainService>()
    configure<JavaPluginExtension> { toolchain.languageVersion = javaOf(extra["minecraft"] as String) }
    tasks.withType<JavaCompile>().configureEach {
        javaCompiler = toolchains.compilerFor { languageVersion = javaOf(versionAt("minecraft", Ends.NEWEST)) }
        options.release = javaLevel()
        // JDK 21 warns that release 8 is obsolete
        if (core == "java8") options.compilerArgs.add("-Xlint:-options")
    }
    if (core == "java8") {
        tasks.withType<JavaExec>().configureEach { javaLauncher = toolchains.launcherFor { languageVersion = gameJava() } }
    }
}

fun javaOf(minecraft: String): JavaLanguageVersion {
    val needs25 = GradleVersion.version(minecraft) >= GradleVersion.version("26.1")
    return JavaLanguageVersion.of(if (needs25) 25 else 21)
}

fun nameJar() {
    configure<BasePluginExtension> { archivesName = "serverunneedglobalip-$name-$version-${runtime.name.lowercase()}" }
    tasks.withType<AbstractArchiveTask>().configureEach { archiveVersion = "" }
}

fun readSharedSources() {
    val main = the<SourceSetContainer>()["main"]
    val client = extra["clientSourceSet"] as SourceSet

    main.readFrom("core/$core/src/minecraft")
    client.readFrom("core/$core/src/minecraftClient")
    main.readFrom("${runtime.name}/$core/src/main")
    client.readFrom("${runtime.name}/$core/src/client")
}

/** The metadata of every loader names this file. Its name is unique, because Forge wants it at the root of the jar. */
fun includeIcon() {
    tasks.named<ProcessResources>("processResources") {
        from(rootProject.file("icon/icon.png")) { rename { "serverunneedglobalip.png" } }
    }
}

/** Reads the shared folder and its newest variant that is not newer than this module. */
fun SourceSet.readFrom(path: String) {
    listOfNotNull(path, variantOf(path)).map(rootProject::file).forEach {
        java.srcDir(it.resolve("java"))
        resources.srcDir(it.resolve("resources"))
    }
}

fun variantOf(path: String): String? {
    val module = GradleVersion.version(project.name)
    return foldersIn(path.substringBeforeLast("/"))
        .filter { it.startsWith("${path.substringAfterLast("/")}-") }
        .map { it.substringAfter("-") }
        .filter { GradleVersion.version(it) <= module }
        .maxByOrNull(GradleVersion::version)
        ?.let { "$path-$it" }
}

/** Mixin of old loaders does not know newer Java versions, and refuses classes that are newer than the declared one. */
fun fillMixinLevel() {
    val properties = mapOf("java" to javaLevel())
    tasks.withType<ProcessResources>().configureEach {
        inputs.properties(properties)
        filesMatching("*.mixins.json") { expand(properties) }
    }
}

fun embedCore() {
    val embed =
        configurations.create("embed") {
            isCanBeConsumed = false
            isTransitive = false
        }

    dependencies {
        "implementation"(project(":core:$core"))
        embed(project(":core:$core"))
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

/**
 * Compiles against the newest versions into build/newest. They may deprecate what the oldest ones still need, so
 * warnings are allowed. The jar is only for a comparison with the distributed one: with core/java8, the names are
 * changed after compiling. The others have the final names in their classes, so they need no jar.
 */
fun useNewestVersions() {
    layout.buildDirectory = layout.projectDirectory.dir("build/newest")
    tasks.withType<JavaCompile>().configureEach { options.compilerArgs.remove("-Werror") }
    if (core != "java8") tasks.withType<AbstractArchiveTask>().configureEach { enabled = false }
}
