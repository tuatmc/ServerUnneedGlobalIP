plugins {
    `java-library`
}

java.toolchain.languageVersion = JavaLanguageVersion.of(21)

tasks.withType<JavaCompile>().configureEach { options.release = 21 }

dependencies {
    compileOnly(libs.gson)
    compileOnly(libs.jsch)
    compileOnly(libs.slf4j.api)
    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.gson)
    testImplementation(libs.jsch)
    testImplementation(libs.junit.jupiter)
    testImplementation(libs.slf4j.api)
    testRuntimeOnly(libs.junit.platform.launcher)
}

tasks.test {
    useJUnitPlatform()
    systemProperty("java.net.preferIPv6Addresses", "system")
    systemProperty("junit.jupiter.execution.timeout.default", "5s")
    systemProperty("junit.jupiter.execution.timeout.thread.mode.default", "separate_thread")
}
