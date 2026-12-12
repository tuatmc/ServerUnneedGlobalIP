plugins { alias(libs.plugins.fabric.loom) }

java.toolchain.languageVersion = JavaLanguageVersion.of(25)

dependencies {
    minecraft(libs.minecraft.mc262)
    implementation(libs.fabric.loader.mc262)
    implementation(libs.fabric.api.mc262)
}
