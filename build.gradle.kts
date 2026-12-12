plugins {
    alias(libs.plugins.fabric.loom) apply false
    alias(libs.plugins.spotless) apply false
}

subprojects {
    pluginManager.withPlugin("java") {
        apply(plugin = "checkstyle")
        apply(plugin = "com.diffplug.spotless")

        repositories { mavenCentral() }

        tasks.withType<JavaCompile>().configureEach {
            options.encoding = "UTF-8"
            options.compilerArgs.addAll(listOf("-Xlint:all", "-Werror"))
        }

        configure<CheckstyleExtension> {
            toolVersion = rootProject.libs.versions.checkstyle.get()
            maxWarnings = 0
            sourceSets = the<SourceSetContainer>().matching { it.name != "test" }
        }

        configure<com.diffplug.gradle.spotless.SpotlessExtension> {
            java { googleJavaFormat(rootProject.libs.versions.google.java.format.get()).aosp() }
        }
    }
}
