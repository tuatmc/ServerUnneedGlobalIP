// Shared settings for the version modules of each runtime. Read by <runtime>/build.gradle.kts

import org.gradle.util.GradleVersion

val runtime = project.parent!!
val core = property("core") as String
val end = Ends.valueOf(providers.gradleProperty("end").getOrElse("oldest").uppercase())

extra["minecraft"] = versionAt("minecraft", end)
extra["loader"] = versionAt("loader", end)
if (hasProperty("fabricApiRange")) extra["fabricApi"] = versionAt("fabricApi", end)

checkDeclaration()
checkVariants()
chooseJava()
nameJar()
readSharedSources()
embedCore()
includeLicenses()
if (end == Ends.NEWEST) onlyCompile()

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
 * Runs Minecraft on the Java it needs, and compiles for the Java of the core. Both ends use the same compiler, so that
 * their classes can be compared.
 */
fun chooseJava() {
    val toolchains = the<JavaToolchainService>()
    configure<JavaPluginExtension> { toolchain.languageVersion = javaOf(extra["minecraft"] as String) }
    tasks.withType<JavaCompile>().configureEach {
        javaCompiler = toolchains.compilerFor { languageVersion = javaOf(versionAt("minecraft", Ends.NEWEST)) }
        options.release = core.removePrefix("java").toInt()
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
 * Creates no jar, because only the one built with the oldest versions is distributed. The newest versions may deprecate
 * what the oldest ones still need, so warnings are allowed.
 */
fun onlyCompile() {
    layout.buildDirectory = layout.projectDirectory.dir("build/newest")
    tasks.withType<AbstractArchiveTask>().configureEach { enabled = false }
    tasks.withType<JavaCompile>().configureEach { options.compilerArgs.remove("-Werror") }
}
