import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    // AGP 必须与 ../miuix 的 gradle/libs.versions.toml 完全同版本：composite build 里
    // 两个独立构建共用一个 AGP，不一致时在依赖解析期报 "Using multiple versions ..."。
    // v0.9.5-rc06 + 48（11f6898c）上游仍是 9.5.3，这里保持。
    id("com.android.application") version "9.5.3"
    // 上游 Kotlin 2.5.0、Compose Multiplatform 1.13.0 正式版（11f6898c 未变）。
    // KGP、compose 插件、compose runtime/foundation/ui 三者必须同版本，否则
    // composite build 会在编译器插件阶段报 "Compose compiler 版本与 runtime 不匹配"。
    id("org.jetbrains.kotlin.multiplatform") version "2.5.0"
    id("org.jetbrains.kotlin.plugin.compose") version "2.5.0"
    id("org.jetbrains.compose") version "1.13.0"
}

kotlin {
    androidTarget {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_21)
        }
    }

    sourceSets {
        commonMain.dependencies {
            implementation("org.jetbrains.compose.runtime:runtime:1.13.0")
            implementation("org.jetbrains.compose.foundation:foundation:1.13.0")
            implementation("org.jetbrains.compose.ui:ui:1.13.0")
            implementation("androidx.navigationevent:navigationevent-compose:1.2.0")
            implementation("org.jetbrains.kotlinx:kotlinx-serialization-core:1.13.0")

            // Miuix：由 ../miuix 这个 composite build 提供（group: top.yukonga.miuix.kmp）
            implementation("top.yukonga.miuix.kmp:miuix-ui")
            implementation("top.yukonga.miuix.kmp:miuix-preference")
            // miuix-material：GlassDefaults / GlassStyle / isRenderEffectSupported 在这里，
            // glass 模块不会把它们透出来，OS4 化必须显式依赖。
            implementation("top.yukonga.miuix.kmp:miuix-material")
            // miuix-squircle：OS4 的连续曲率圆角（squircleClip / squircleBackground），
            // 关于页的应用图标用它，而不是自己 clip 一个 RoundedCornerShape。
            // 不支持 RuntimeShader 的设备上它内部会自动退回普通圆角，不需要调用方判断。
            implementation("top.yukonga.miuix.kmp:miuix-squircle")
            implementation("top.yukonga.miuix.kmp:miuix-glass")
            // v0.9.5-rc03 起上游用内置可变符号图标（miuix-icons-symbol）取代了
            // miuix-glass-icons 与 miuix-icons（后者是 extended 线框集）两个模块：
            // 现在是 MiuixIcons.Symbol.* + 150f..700f 连续字重，一套图形覆盖全部入口。
            // 三个 UI 模块对它都是 `implementation`，不会透传，所以这里必须显式声明。
            implementation("top.yukonga.miuix.kmp:miuix-icons-symbol")
            // 反射 ApplicationInfo.setEnableOnBackInvokedCallback 需要解隐藏 API 豁免
            implementation("org.lsposed.hiddenapibypass:hiddenapibypass:6.1")
            implementation("top.yukonga.miuix.kmp:miuix-nav")
        }
        androidMain.dependencies {
            implementation("androidx.activity:activity-compose:1.13.1")
            implementation("androidx.core:core-ktx:1.17.0")
            implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.4")
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
        }
    }
}

android {
    namespace = "com.ayang.giftoolkit"
    // Miuix 0.9.5-beta01 起把自身编译目标提到 SDK 37.2，
    // 下游必须同档编译，否则 AGP 在配置期直接拒绝（"requires compile against 37.2 or later"）。
    // 基线跟到 11f6898c（v0.9.5-rc06 + 48 个提交）后上游 BuildConfig 仍是 37 / minor 2。
    // 这里只影响编译期可用 API，targetSdk 仍是 36，不改运行时行为。
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "com.ayang.giftoolkit"
        // 33：miuix-blur 的下限，也是 OS4 玻璃（RuntimeShader）能正常工作且不降级的起点
        minSdk = 33
        targetSdk = 36
        versionCode = 21
        versionName = "1.19"
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
}
