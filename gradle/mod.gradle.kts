// ランタイムの各バージョンのモジュールに共通の設定. <ランタイム>/build.gradle.ktsが読み込む

val runtime = project.parent!!

configure<BasePluginExtension> {
    archivesName = "serverunneedglobalip-${runtime.name.lowercase()}-${project.name}"
}

extra["minimumLoader"] = minimumLoader()

readSharedSources()
embedCore()
includeLicenses()

/** 利用者に求めるローダーの最低のバージョン. */
fun minimumLoader(): String {
    val catalog = rootProject.the<VersionCatalogsExtension>().named("libs")
    val key = "${runtime.name.lowercase()}-min-mc${project.name.replace(".", "")}"
    return catalog.findVersion(key).get().requiredVersion
}

fun readSharedSources() {
    val sourceSets = the<SourceSetContainer>()
    val main = sourceSets["main"]
    // クライアント用のソースセットを分けるのはFabricだけ
    val client = sourceSets.findByName("client") ?: main

    main.readFrom(rootProject.file("core/src/minecraft"))
    main.readFrom(runtime.file("src/main"))
    client.readFrom(rootProject.file("core/src/minecraftClient"))
    client.readFrom(rootProject.file("core/src/minecraftClient-${project.name}"))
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
        "implementation"(project(":core"))
        embed(project(":core"))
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
