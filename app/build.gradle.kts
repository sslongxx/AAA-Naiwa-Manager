import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

// 正式签名：仓库根目录 keystore.properties（不入库），或环境变量
// ARKE_KEYSTORE_FILE / ARKE_KEYSTORE_PASSWORD / ARKE_KEY_ALIAS / ARKE_KEY_PASSWORD。
val keystoreProperties = Properties().apply {
    val file = rootProject.file("keystore.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}

fun signingValue(property: String, env: String): String? =
    System.getenv(env)?.takeIf { it.isNotBlank() }
        ?: keystoreProperties.getProperty(property)?.takeIf { it.isNotBlank() }

val releaseStoreFile = signingValue("storeFile", "ARKE_KEYSTORE_FILE")
val releaseStorePassword = signingValue("storePassword", "ARKE_KEYSTORE_PASSWORD")
val releaseKeyAlias = signingValue("keyAlias", "ARKE_KEY_ALIAS")
val releaseKeyPassword = signingValue("keyPassword", "ARKE_KEY_PASSWORD")

android {
    namespace = "com.lx.manager"
    compileSdk = 36

    defaultConfig {
        minSdk = 26
        targetSdk = 36
        versionCode = 52
        versionName = "0.22.2"

    }

    // 按 ABI 分包：每个版本分别产出 arm64-v8a 与 x86_64 两个安装包，不再把两份原生库塞进同一个 APK。
    splits {
        abi {
            isEnable = true
            reset()
            include("arm64-v8a", "x86_64")
            isUniversalApk = false
        }
    }

    // 两个发布版本共用同一份代码与签名：
    //  - naiwa（奶蛙版）：保留 com.lx.manager，现有用户可直接升级；奶蛙图标与内置默认背景；
    //  - standard（标准版，LX管理器）：独立包名 com.lx.manager.standard，可与奶蛙版同时安装；
    //    无默认背景，旧版橙红配色与红色文件夹图标。
    flavorDimensions += "edition"
    productFlavors {
        create("naiwa") {
            dimension = "edition"
            applicationId = "com.lx.manager"
        }
        create("standard") {
            dimension = "edition"
            applicationId = "com.lx.manager.standard"
        }
    }

    signingConfigs {
        if (releaseStoreFile != null && releaseStorePassword != null && releaseKeyAlias != null && releaseKeyPassword != null) {
            create("release") {
                storeFile = rootProject.file(releaseStoreFile)
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
                // 同一张证书同时输出 v1（JAR）+ v2 + v3 签名：
                // Android 8（API 26–27）用 v2，Android 9+ 优先 v3，老工具也能校验 v1。
                enableV1Signing = true
                enableV2Signing = true
                enableV3Signing = true
            }
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.findByName("release")
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.documentfile)
    implementation(libs.androidx.exifinterface)
    implementation(libs.androidx.work.runtime)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)

    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
    testImplementation("org.json:json:20240303")
}

// 可选：./gradlew :app:buildRust 重新交叉编译 Rust 桥接层。
// 需要 ANDROID_NDK_HOME / ANDROID_HOME 与 Rust 1.100 工具链；日常构建直接用 jniLibs 里已编好的 .so。
tasks.register<Exec>("buildRust") {
    workingDir = rootProject.projectDir
    commandLine("bash", "scripts/build-rust.sh")
}
