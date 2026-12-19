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
            "-Xmx512m",
            "-XX:+UseG1GC",
            "-XX:MaxGCPauseMillis=50",
            "-XX:G1PeriodicGCInterval=30000",
            "-XX:MinHeapFreeRatio=10",
            "-XX:MaxHeapFreeRatio=20",
            "-Dskiko.renderApi=OPENGL",
        )
        nativeDistributions {
            targetFormats(
                org.jetbrains.compose.desktop.application.dsl.TargetFormat.Exe,
                org.jetbrains.compose.desktop.application.dsl.TargetFormat.Msi,
            )
            packageName = "BiliPai"
            packageVersion = "0.11.9"
            description = "BiliPai Windows 10 KMP Desktop Client"
            vendor = "BiliPai"
            modules(
                "java.desktop",
                "java.logging",
                "java.management",
                "java.naming",
                "java.sql",
                "java.xml",
                "jdk.crypto.ec",
                "jdk.management",
                "jdk.unsupported",
            )
            appResourcesRootDir.set(layout.buildDirectory.dir("generated-app-resources"))
            windows {
                iconFile.set(project.file("icons/bilipai.ico"))
                perUserInstall = true
                dirChooser = true
                menu = true
                shortcut = true
            }
        }
    }
}

val preparePackagedAppResources = tasks.register<Sync>("preparePackagedAppResources") {
    group = "distribution"
    description = "Stages libmpv-2.dll, vulkan-1.dll, and Anime4K GLSL shaders into Compose appResourcesRootDir so both MSI and portable ZIP embed them."
    into(layout.buildDirectory.dir("generated-app-resources/windows-x64"))
    if (nativeWinX64Dir.isDirectory) {
        from(nativeWinX64Dir) {
            include("libmpv-2.dll", "vulkan-1.dll", "SHA256SUMS.txt")
            into("native/win-x64")
        }
    }
    if (anime4KAssetsDir.isDirectory) {
        from(anime4KAssetsDir) {
            include("*.glsl", "LICENSE")
            into("anime4k")
        }
    }
}

tasks.configureEach {
    if (name == "prepareAppResources") {
        dependsOn(preparePackagedAppResources)
    }
}

val portableStageRootDir = layout.buildDirectory.dir("portable")
val portableAppStageDir = layout.buildDirectory.dir("portable/BiliPai")

val stagePortableBundle = tasks.register<Sync>("stagePortableBundle") {
    group = "distribution"
    description = "Assembles self-contained Win10 x64 portable BiliPai bundle with jlink runtime, libmpv, Anime4K shaders, and portable data/ marker."
    dependsOn("createDistributable")

    val stageDirProvider = portableAppStageDir
    from(layout.buildDirectory.dir("compose/binaries/main/app/BiliPai"))
    into(stageDirProvider)

    doLast {
        val stageRoot = stageDirProvider.get().asFile
        val dataRoot = stageRoot.resolve("data")
        listOf("config", "db", "cache", "cache/image", "downloads", "logs").forEach { sub ->
            dataRoot.resolve(sub).mkdirs()
        }
        dataRoot.resolve(".portable").writeText(
            "portable=true\napp=BiliPai\nversion=0.11.8\n",
            Charsets.UTF_8,
        )
        dataRoot.resolve("config/portable-paths.properties").writeText(
            "portable.mode=true\n",
            Charsets.UTF_8,
        )
    }
}

val packagePortableZip = tasks.register<Zip>("packagePortableZip") {
    group = "distribution"
    description = "Packages BiliPai-Win10-x64-portable.zip containing BiliPai.exe, jlink runtime, libmpv-2.dll, vulkan-1.dll, anime4k/*.glsl, and portable data/ marker."
    dependsOn(stagePortableBundle)
    from(portableStageRootDir)
    archiveFileName.set("BiliPai-Win10-x64-portable.zip")
    destinationDirectory.set(layout.buildDirectory.dir("distributions"))
}
