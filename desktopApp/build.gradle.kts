plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.jetbrains.compose)
    alias(libs.plugins.kotlin.compose)
}

val syncAnime4KShaders = tasks.register<Sync>("syncAnime4KShaders") {
    from(rootProject.layout.projectDirectory.dir("app/src/main/assets/anime4k"))
    into(layout.buildDirectory.dir("generated-resources/anime4k/anime4k"))
}

kotlin {
    jvm("desktop") {
        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_21)
        }
    }

    sourceSets {
        val desktopMain by getting {
            resources.srcDir(layout.buildDirectory.dir("generated-resources/anime4k"))
            dependencies {
                implementation(compose.desktop.currentOs)
                implementation("org.jetbrains.compose.runtime:runtime:${libs.versions.composeMultiplatform.get()}")
                implementation("org.jetbrains.compose.foundation:foundation:${libs.versions.composeMultiplatform.get()}")
                implementation("org.jetbrains.compose.material3:material3:1.12.0-alpha03")
                implementation("org.jetbrains.compose.ui:ui:${libs.versions.composeMultiplatform.get()}")
                implementation(libs.kotlinx.coroutines.core)
                implementation(libs.kotlinx.coroutines.swing)
                implementation(libs.kotlinx.serialization.json)
                implementation(libs.coil.compose)
                implementation(libs.coil.network.okhttp)
                implementation(libs.jna)
                implementation(libs.jna.platform)

                implementation(project(":core-data"))
                implementation(project(":core-player"))
                implementation(project(":danmaku-engine"))
                implementation(project(":design-system"))
                implementation(project(":design-tokens"))
                implementation(project(":material-icons"))
                implementation(project(":brand-motion"))
                implementation(project(":miuix-navigation"))
                implementation(project(":network-core"))
                implementation(project(":settings-core"))
                implementation(project(":plugin-sdk"))
                implementation(project(":shared-feature"))
            }
        }
        val desktopTest by getting {
            dependencies {
                implementation(libs.kotlin.test)
                implementation(libs.kotlin.test.junit5)
                implementation(libs.junit.jupiter)
                implementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.11.0")
                runtimeOnly(libs.junit.jupiter.engine)
                runtimeOnly("org.junit.platform:junit-platform-launcher:1.10.2")
            }
        }
    }
}

tasks.matching { it.name == "desktopProcessResources" }.configureEach {
    dependsOn(syncAnime4KShaders)
}

val nativeWinX64Dir = layout.projectDirectory.dir("native/win-x64").asFile
val anime4KAssetsDir = rootProject.layout.projectDirectory.dir("app/src/main/assets/anime4k").asFile

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
    systemProperty(
        "bilipai.data.dir",
        layout.buildDirectory.dir("test-data").get().asFile.absolutePath,
    )
    if (nativeWinX64Dir.isDirectory) {
        systemProperty("bilipai.native.dir", nativeWinX64Dir.absolutePath)
    }
    if (anime4KAssetsDir.isDirectory) {
        systemProperty("bilipai.anime4k.dir", anime4KAssetsDir.absolutePath)
    }
}

tasks.withType<JavaExec>().configureEach {
    if (!System.getProperties().containsKey("bilipai.data.dir") &&
        System.getenv("BILIPAI_DATA_DIR").isNullOrBlank()
    ) {
        systemProperty(
            "bilipai.data.dir",
            layout.buildDirectory.dir("run-data").get().asFile.absolutePath,
        )
    }
    if (nativeWinX64Dir.isDirectory && !System.getProperties().containsKey("bilipai.native.dir")) {
        systemProperty("bilipai.native.dir", nativeWinX64Dir.absolutePath)
    }
    if (anime4KAssetsDir.isDirectory && !System.getProperties().containsKey("bilipai.anime4k.dir")) {
        systemProperty("bilipai.anime4k.dir", anime4KAssetsDir.absolutePath)
    }
}

compose.desktop {
    application {
        mainClass = "com.android.purebilibili.desktop.MainKt"
        jvmArgs += listOf(
            "-Xms64m",
            "-Xmx384m",
            "-XX:+UseG1GC",
            "-XX:MaxGCPauseMillis=50",
            "-XX:G1PeriodicGCInterval=30000",
            "-XX:MinHeapFreeRatio=10",
            "-XX:MaxHeapFreeRatio=20",
        )
        nativeDistributions {
            targetFormats(
                org.jetbrains.compose.desktop.application.dsl.TargetFormat.Exe,
                org.jetbrains.compose.desktop.application.dsl.TargetFormat.Msi,
            )
            packageName = "BiliPai"
            packageVersion = "0.10.6"
            modules(
                "java.logging",
                "java.naming",
                "java.sql",
                "jdk.unsupported",
            )
        }
    }
}
