// ランタイムの各バージョンのモジュールに共通の設定. <ランタイム>/build.gradle.ktsが読み込む

val runtime = project.parent!!

if (runtime.name == "Forge") extra["minecraft"] = catalogVersion("forge-minecraft")
extra["loader"] = loader()
extra["minimumLoader"] = minimumLoader()

nameJar()
readSharedSources()
embedCore()
includeLicenses()

/** ビルドに使うローダーのバージョン. */
fun loader() = catalogVersion(if (runtime.name == "Fabric") "fabric-loader" else runtime.name.lowercase())

/** 利用者に求めるローダーの最低のバージョン. */
fun minimumLoader() = catalogVersion("${runtime.name.lowercase()}-min")

/** gradle/libs.versions.tomlの, このMinecraft用のバージョン. */
fun catalogVersion(name: String): String {
    val catalog = rootProject.the<VersionCatalogsExtension>().named("libs")
    return catalog.findVersion("$name-mc${project.name.replace(".", "")}").get().requiredVersion
}

/** ローダーの更新だけでも名前が変わるように, Modのバージョンの他にローダーのバージョンも入れる. */
fun nameJar() {
    configure<BasePluginExtension> {
        archivesName = "serverunneedglobalip-$version-${runtime.name.lowercase()}-${project.name}"
    }
    tasks.withType<AbstractArchiveTask>().configureEach { archiveVersion = loader() }
}

fun readSharedSources() {
    val sourceSets = the<SourceSetContainer>()
    val main = sourceSets["main"]
    // クライアント用のソースセットを分けるのはFabricだけ
    val client = sourceSets.findByName("client") ?: main

    main.readFrom(rootProject.file("core/src/minecraft"))
    main.readFrom(rootProject.file("core/src/minecraft-${project.name}"))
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
