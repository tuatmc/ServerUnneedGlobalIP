plugins {
    `java-library`
}

java.toolchain.languageVersion = JavaLanguageVersion.of(21)

dependencies {
    compileOnly(libs.gson.java8)
    compileOnly(libs.jsch)
    compileOnly(libs.slf4j.java8)
    testImplementation(platform(libs.junit.java8))
    testImplementation(libs.gson.java8)
    testImplementation(libs.jsch)
    testImplementation(libs.junit.jupiter)
    testImplementation(libs.slf4j.java8)
    testRuntimeOnly(libs.junit.platform.launcher)
}

tasks.withType<JavaCompile>().configureEach {
    options.release = 8
    // JDK 21 warns that release 8 is obsolete
    options.compilerArgs.add("-Xlint:-options")
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
    systemProperty("junit.jupiter.execution.timeout.default", "5s")
    systemProperty("junit.jupiter.execution.timeout.thread.mode.default", "separate_thread")
}

tasks.test {
    javaLauncher = javaToolchains.launcherFor { languageVersion = JavaLanguageVersion.of(8) }
    // Java 8 does not know the value "system"
    systemProperty("java.net.preferIPv6Addresses", "true")
}

val testOnJava17 =
    tasks.register<Test>("testOnJava17") {
        description = "Runs the test suite on Java 17."
        group = LifecycleBasePlugin.VERIFICATION_GROUP
        testClassesDirs = sourceSets.test.get().output.classesDirs
        classpath = sourceSets.test.get().runtimeClasspath
        javaLauncher = javaToolchains.launcherFor { languageVersion = JavaLanguageVersion.of(17) }
        systemProperty("java.net.preferIPv6Addresses", "system")
    }

tasks.check { dependsOn(testOnJava17) }
