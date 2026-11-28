plugins {
    kotlin("jvm") version "2.0.20"
    id("org.jetbrains.kotlin.plugin.compose") version "2.0.20"
    id("org.jetbrains.compose") version "1.7.3"
}

repositories {
    mavenCentral()
    google()
    maven("https://maven.pkg.jetbrains.space/public/p/compose/dev")
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation("io.ktor:ktor-client-core:2.3.12")
    implementation("io.ktor:ktor-client-cio:2.3.12")
    implementation("io.ktor:ktor-client-content-negotiation:2.3.12")
    implementation("io.ktor:ktor-serialization-gson:2.3.12")
    implementation("com.google.zxing:core:3.5.3")
    // Swing Main dispatcher：withContext(Dispatchers.Main) 需要它
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.8.1")
}

compose.desktop {
    application {
        mainClass = "com.picui.desktop.MainKt"

        nativeDistributions {
            // 本地回唤服务依赖 com.sun.net.httpserver，必须显式打进运行时
            modules("jdk.httpserver", "java.net.http", "jdk.unsupported")
            targetFormats(org.jetbrains.compose.desktop.application.dsl.TargetFormat.Msi)
            packageName = "PICUI"
            packageVersion = "0.6.9"
            vendor = "PICUI"
            windows {
                // 固定安装目录：去掉选目录对话框，顺带去掉「该目录已安装」的校验弹窗，
                // 升级由 MSI 的 RemoveExistingProducts 自动卸载旧版后重装（upgradeUuid 不变）
                menu = true
                shortcut = true
                dirChooser = false
                perUserInstall = true
                iconFile.set(rootProject.file("packaging/PICUI.ico"))
                upgradeUuid = "c3b7d1e0-8f2a-4c6b-9d4e-1a2b3c4d5e6f"
            }
        }
    }
}
