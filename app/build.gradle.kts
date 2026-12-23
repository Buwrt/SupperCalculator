plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.code.suppercalculator"
    // 原 module.toml 写的是 36（Android 16 预览），为让 CI 稳定拉取平台，这里用 35。
    // 需要 API 36 时把 compileSdk / targetSdk 一起改为 36，并安装对应 platform 即可。
    compileSdk = 35

    defaultConfig {
        applicationId = "com.code.suppercalculator"
        minSdk = 26          // Android 8.0，与 README 安装说明一致
        targetSdk = 35
        versionCode = 25
        versionName = "2.7.5"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            // 个人项目：复用 debug 签名，使 assembleRelease 产出的 APK 可直接侧载安装，
            // 不必额外配置 keystore（正式上架请换成自己的签名配置）。
            signingConfig = signingConfigs.getByName("debug")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }

    buildFeatures { compose = true }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.10.01")
    implementation(composeBom)

    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    // 交互舆图（议题 #2 方案二）：WebViewAssetLoader 标准虚拟源，仅用于 assets/atlas 本地页面
    implementation("androidx.webkit:webkit:1.12.1")

    debugImplementation("androidx.compose.ui:ui-tooling")

    // 纯 JVM 单元测试：只测 MathLab / ChemLab / PhysicsLab，不依赖 Android 运行时
    testImplementation("junit:junit:4.13.2")
}
