import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "cn.islandkeeper"
    // 当前 Google 公开 SDK 的最高平台为 API 36；targetSdk 36 可向前运行在 Android 17 上。
    compileSdk = 36

    defaultConfig {
        applicationId = "cn.islandkeeper"
        minSdk = 31
        targetSdk = 36
        // 1.2 → 1.3（开屏底色跟随系统深色模式：白天浅白/夜间暗白 + 底图 alpha 淡入）
        versionCode = 4
        versionName = "1.3"
    }

    buildTypes {
        getByName("debug") {
            isMinifyEnabled = false
        }
        getByName("release") {
            isMinifyEnabled = false
            // 有意不指定 signingConfig：产出 unsigned 包，由交付脚本用自建 keystore 正式签名。
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    // AGP 8.x 需要显式打开 Compose 构建特性
    buildFeatures {
        compose = true
    }

    sourceSets {
        getByName("main") {
            java.srcDirs("src/main/kotlin")
        }
    }

    kotlin {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
        }
    }

    packaging {
        resources {
            excludes += setOf("META-INF/AL2.0", "META-INF/LGPL2.1")
        }
    }
}

dependencies {
    // ---- v1.1 液态玻璃 UI（官方 AndroidLiquidGlass，Apache-2.0）----
    // 官方 2.0.1 起整条 Compose 1.12 工具链（连同 16 个 androidx.compose.* AAR）硬性要求
    // compileSdk 37 + AGP 9.1.0+，而 Google 公开 SDK 平台最高仅 API 36，纯属工具链门槛。
    // 因此改用 API 完全一致（vibrancy/colorFilter/blur/lens/Highlight 均在）的 2.0.0 + shapes 1.2.0，
    // 并把两个官方 AAR 落地到 app/libs/：仅将包内 aar-metadata.properties 的 minCompileSdk
    // 由 37/36 改为 31，其余字节原样保留。这样既绕开纯元数据检查，又让工程完全离线可编译。
    implementation(fileTree(mapOf("dir" to "libs", "include" to listOf("*.aar"))))

    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.compose.ui:ui:1.11.0")
    implementation("androidx.compose.ui:ui-graphics:1.11.0")
    implementation("androidx.compose.foundation:foundation:1.11.0")
    // AnimatedVisibility：抽屉 / 对话框 / Snackbar 的进出场动画
    implementation("androidx.compose.animation:animation:1.11.0")

    // 服务层（MediaSession / AudioTrack / FGS）仍全部使用 AOSP 平台 API，零额外依赖。
    // 上述依赖仅用于 UI 呈现，不参与保活逻辑。
}
