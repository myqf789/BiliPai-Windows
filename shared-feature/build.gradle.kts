plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kotlin.multiplatform.library)
    alias(libs.plugins.jetbrains.compose)
    alias(libs.plugins.kotlin.compose)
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
        namespace = "com.android.purebilibili.sharedfeature"
        compileSdk = 37
        minSdk = 26

        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_21)
        }

        withHostTest {}

        lint {
            abortOnError = true
        }
    }

    jvm("desktop") {
        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_21)
        }
    }

    sourceSets {
        commonMain.dependencies {
            val composeVersion = libs.versions.composeMultiplatform.get()
            api(project(":design-system"))
            api(project(":design-tokens"))
            api(project(":material-icons"))
            api(project(":brand-motion"))
            api(project(":miuix-navigation"))
            api(project(":core-data"))
            api(project(":core-player"))
            api(project(":danmaku-engine"))
            api(project(":network-core"))
            api(project(":settings-core"))
            api(project(":plugin-sdk"))

            api("org.jetbrains.compose.runtime:runtime:$composeVersion")
            api("org.jetbrains.compose.foundation:foundation:$composeVersion")
            api("org.jetbrains.compose.animation:animation:$composeVersion")
            api("org.jetbrains.compose.material3:material3:1.12.0-alpha03")
            api("org.jetbrains.compose.ui:ui:$composeVersion")
            api("top.yukonga.miuix.kmp:miuix-blur:${libs.versions.miuix.get()}")
            api("androidx.lifecycle:lifecycle-runtime-compose:2.11.0")
            api("androidx.lifecycle:lifecycle-viewmodel-compose:2.11.0")
            api(libs.kotlinx.coroutines.core)
            api(libs.kotlinx.serialization.json)
            api("org.jetbrains.kotlinx:kotlinx-collections-immutable:0.4.0")
            api(libs.coil.compose)
            api(libs.coil.network.okhttp)
            api(libs.richeditor.compose)
            api(libs.material.kolor.material3)
            api(libs.colorpicker.compose)
            api("androidx.paging:paging-common:3.4.2")
            api("androidx.navigation3:navigation3-runtime:1.2.1")
            implementation("androidx.collection:collection:1.5.0")
            api(libs.quickjs.kt)
        }

        val jvmCommonMain by getting {
            dependencies {
                api(libs.jsoup)
                api(libs.tinypinyin)
                api(libs.readability4j)
                api(libs.nanohttpd)
                api(libs.zxing.core)
            }
        }

        androidMain.dependencies {
            api(project.dependencies.platform(libs.androidx.compose.bom))
            api("androidx.compose.material3:material3:1.5.0-alpha29")
            implementation("androidx.compose.material3.adaptive:adaptive:1.3.0")
            implementation("androidx.compose.material3.adaptive:adaptive-layout:1.3.0")
            implementation("androidx.compose.material3.adaptive:adaptive-navigation3:1.3.0")
            implementation("androidx.navigation3:navigation3-ui:1.2.1")
            implementation("androidx.lifecycle:lifecycle-viewmodel-navigation3:2.11.0")
            implementation("androidx.lifecycle:lifecycle-process:2.11.0")
            implementation(libs.androidx.core.ktx)
            implementation("androidx.appcompat:appcompat:1.7.1")
            implementation("androidx.window:window:1.5.1")
            implementation("androidx.metrics:metrics-performance:1.0.0")
            implementation("androidx.palette:palette-ktx:1.0.0")
            implementation("androidx.metrics:metrics-performance:1.0.0")
            implementation("io.coil-kt.coil3:coil-gif:3.6.3")
            implementation("com.airbnb.android:lottie-compose:6.7.1")
        }

        val desktopMain by getting {
            dependencies {
                implementation(compose.desktop.currentOs)
                implementation(libs.kotlinx.coroutines.swing)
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

composeCompiler {
    stabilityConfigurationFiles.add(
        rootProject.layout.projectDirectory.file("compose_stability.conf")
    )
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
    systemProperty(
        "bilipai.data.dir",
        layout.buildDirectory.dir("test-data").get().asFile.absolutePath,
    )
}
