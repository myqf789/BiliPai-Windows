plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kotlin.multiplatform.library)
    alias(libs.plugins.jetbrains.compose)
    alias(libs.plugins.kotlin.compose)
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
        namespace = "com.android.purebilibili.designsystem"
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
            val miuixVersion = libs.versions.miuix.get()
            api(project(":design-tokens"))
            api(project(":material-icons"))
            api("org.jetbrains.compose.ui:ui:$composeVersion")
            api("org.jetbrains.compose.foundation:foundation:$composeVersion")
            api("org.jetbrains.compose.animation:animation:$composeVersion")
            api("org.jetbrains.compose.material3:material3:1.12.0-alpha03")
            implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.0")
            api("dev.chrisbanes.haze:haze:2.0.1")
            api("dev.chrisbanes.haze:haze-blur:2.0.1")
            implementation("dev.chrisbanes.haze:haze-blur-materials:2.0.1")
            implementation("io.github.alexzhirkevich:cupertino:0.1.0-alpha04")
            api("top.yukonga.miuix.kmp:miuix-ui:$miuixVersion")
            // Shared liquid value controls render a safe sibling track backdrop.
            implementation("top.yukonga.miuix.kmp:miuix-blur:$miuixVersion")
            implementation("top.yukonga.miuix.kmp:miuix-material:$miuixVersion")
            implementation("top.yukonga.miuix.kmp:miuix-squircle:$miuixVersion")
            implementation("top.yukonga.miuix.kmp:miuix-preference:$miuixVersion")
            implementation("top.yukonga.miuix.kmp:miuix-icons:$miuixVersion")
            // ModalBottomSheet/Dialog 侧边预测返回：与 app 内 NavigationBackHandler 同栈。
            implementation(libs.androidx.navigationevent.compose)
        }

        androidMain.dependencies {
            api(project.dependencies.platform(libs.androidx.compose.bom))
            api("androidx.compose.ui:ui")
            api("androidx.compose.foundation:foundation")
            api("androidx.compose.animation:animation")
            api("androidx.compose.material3:material3:1.5.0-alpha29")
        }

        val androidHostTest by getting {
            kotlin.srcDir("src/test/java")
            dependencies {
                implementation(libs.kotlin.test)
                implementation(libs.kotlin.test.junit5)
                implementation(libs.junit.jupiter)
                implementation(libs.junit)
                runtimeOnly(libs.junit.jupiter.engine)
                runtimeOnly(libs.junit.vintage.engine)
                runtimeOnly("org.junit.platform:junit-platform-launcher:1.10.2")
            }
        }

        val desktopTest by getting {
            dependencies {
                implementation(libs.kotlin.test)
                implementation(libs.kotlin.test.junit5)
                implementation(libs.junit.jupiter)
                runtimeOnly(libs.junit.jupiter.engine)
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
}
