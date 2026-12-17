plugins { alias(libs.plugins.fabric.loom) }

java.toolchain.languageVersion = JavaLanguageVersion.of(25)

dependencies {
    minecraft(libs.fabric.minecraft.mc263)
    implementation(libs.fabric.loader.mc263)
    implementation(libs.fabric.api.mc263)
}
