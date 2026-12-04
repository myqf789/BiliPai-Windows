plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kotlin.multiplatform.library)
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    compilerOptions {
        freeCompilerArgs.add("-Xexpect-actual-classes")
    }

    @OptIn(org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi::class)
    applyDefaultHierarchyTemplate {
        common {
            group("jvmCommon") {
                withJvm()
                withCompilations { it.target.name == "android" }
            }
        }
    }

    android {
        namespace = "com.android.purebilibili.player.core"
        compileSdk = 37
        minSdk = 26

        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_21)
        }

        withHostTest {}
    }

    jvm("desktop") {
        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_21)
        }
    }

    sourceSets {
        commonMain.dependencies {
            api(project(":core-data"))
            implementation(project(":settings-core"))
            api(libs.kotlinx.coroutines.core)
            implementation(libs.kotlinx.serialization.json)
        }

        androidMain.dependencies {
            implementation(project(":dolby-ffmpeg-decoder"))
            api("androidx.media3:media3-exoplayer:1.11.1")
            implementation("androidx.media3:media3-exoplayer-dash:1.11.1")
            implementation("androidx.media3:media3-exoplayer-hls:1.11.1")
            implementation("androidx.media3:media3-datasource-okhttp:1.11.1")
            implementation("androidx.media3:media3-datasource-cronet:1.11.1") {
                exclude(group = "org.chromium.net", module = "cronet-api")
                exclude(group = "com.google.android.gms", module = "play-services-cronet")
            }
            implementation("org.chromium.net:cronet-bundled:500.1.0")
            api("androidx.media3:media3-session:1.11.1")
            api("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")
        }

        val desktopMain by getting {
            dependencies {
                implementation(libs.jna)
                implementation(libs.jna.platform)
            }
        }

        commonTest.dependencies {
            implementation(libs.kotlin.test)
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.11.0")
        }

        val jvmCommonTest by getting {
            dependencies {
                implementation(libs.kotlin.test.junit5)
                implementation(libs.junit.jupiter)
                implementation(libs.junit)
                runtimeOnly(libs.junit.jupiter.engine)
                runtimeOnly(libs.junit.vintage.engine)
                runtimeOnly("org.junit.platform:junit-platform-launcher:1.10.2")
            }
        }
    }
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
    systemProperty(
        "bilipai.data.dir",
        layout.buildDirectory.dir("test-data").get().asFile.absolutePath,
    )
    val nativeDir = rootProject.layout.projectDirectory.dir("desktopApp/native/win-x64").asFile
    if (nativeDir.isDirectory) {
        systemProperty("bilipai.native.dir", nativeDir.absolutePath)
    }
}
