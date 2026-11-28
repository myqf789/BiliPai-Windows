plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kotlin.multiplatform.library)
}

kotlin {
    android {
        namespace = "com.android.purebilibili.materialicons"
        compileSdk = 37
        minSdk = 26

        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_21)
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
            api("org.jetbrains.compose.material:material-icons-core:1.7.3")
            api("org.jetbrains.compose.ui:ui:$composeVersion")
        }
        androidMain.dependencies {
            api("androidx.compose.material:material-icons-core:1.7.8")
        }
    }
}
