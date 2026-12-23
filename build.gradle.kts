plugins {
    alias(libs.plugins.fabric.loom) apply false
    alias(libs.plugins.fabric.loom.remap) apply false
    alias(libs.plugins.forge.gradle) apply false
    alias(libs.plugins.neoforge.moddev) apply false
    alias(libs.plugins.spotless) apply false
}

subprojects { repositories { mavenCentral() } }

// Configuring a version module triggers the Minecraft setup, so formatting and checks run in the parent modules
configure(childProjects.values) {
    apply(plugin = "checkstyle")
    apply(plugin = "com.diffplug.spotless")

    val sources = listOf("src/**/*.java", "*/src/**/*.java")

    // Targets files, not source sets, so that shared sources are not checked once for every module that reads them
    configure<CheckstyleExtension> {
        toolVersion = rootProject.libs.versions.checkstyle.get()
        maxWarnings = 0
        sourceSets = emptyList()
    }

    val checkstyle =
        tasks.register<Checkstyle>("checkstyle") {
            source(projectDir)
            include(sources)
            exclude("**/src/test/**")
            classpath = files()
        }

    tasks.named("check") { dependsOn(checkstyle) }

    configure<com.diffplug.gradle.spotless.SpotlessExtension> {
        java {
            target(sources)
            googleJavaFormat(rootProject.libs.versions.google.java.format.get()).aosp()
        }
    }
}

subprojects {
    pluginManager.withPlugin("java") {
        // Allows resolving the Minecraft dependencies that declare Java 25, even with release set to 21
        configure<JavaPluginExtension> { disableAutoTargetJvm() }

        tasks.withType<JavaCompile>().configureEach {
            options.encoding = "UTF-8"
            options.release = 21
            options.compilerArgs.addAll(listOf("-Xlint:all", "-Werror"))
        }
    }
}
