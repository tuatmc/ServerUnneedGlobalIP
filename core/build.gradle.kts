plugins {
    `java-library`
    checkstyle
    alias(libs.plugins.spotless)
}

repositories { mavenCentral() }

java.toolchain.languageVersion = JavaLanguageVersion.of(21)

dependencies {
    compileOnly(libs.gson)
    compileOnly(libs.slf4j.api)
    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.gson)
    testImplementation(libs.junit.jupiter)
    testImplementation(libs.slf4j.api)
    testRuntimeOnly(libs.junit.platform.launcher)
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.compilerArgs.addAll(listOf("-Xlint:all", "-Werror"))
}

tasks.test {
    useJUnitPlatform()
    systemProperty("java.net.preferIPv6Addresses", "system")
    systemProperty("junit.jupiter.execution.timeout.default", "5s")
    systemProperty("junit.jupiter.execution.timeout.thread.mode.default", "separate_thread")
}

checkstyle {
    toolVersion = libs.versions.checkstyle.get()
    maxWarnings = 0
    sourceSets = listOf(project.sourceSets.main.get())
}

spotless {
    java { googleJavaFormat(libs.versions.google.java.format.get()).aosp() }
}
