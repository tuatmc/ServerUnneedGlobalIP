plugins { alias(libs.plugins.neoforge.moddev) }

java.toolchain.languageVersion = JavaLanguageVersion.of(21)

neoForge {
    enable {
        version = libs.versions.neoforge.mc1211.get()
        // 逆コンパイルは多くのメモリを使い, 異常終了することがある
        isDisableRecompilation = true
    }
}

// 1.21.1のNeoForgeは, 開発時にクラスパスのMod以外のjarをModに見せない
dependencies {
    "additionalRuntimeClasspath"(project(":core"))
    "additionalRuntimeClasspath"(libs.jsch)
}
