import java.io.File
import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// 正式签名配置，两个来源任选其一：
// 1) 本机 android/keystore.properties（已被 .gitignore 忽略，严禁提交）；
// 2) CI 环境变量：BAITUANTUAN_KEYSTORE_FILE / BAITUANTUAN_KEYSTORE_PASSWORD /
//    BAITUANTUAN_KEY_ALIAS / BAITUANTUAN_KEY_PASSWORD（由 GitHub Secrets 注入）。
// 两处都没有时，release 产物是未签名包，构建不会失败。
val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties = Properties().apply {
    if (keystorePropertiesFile.exists()) {
        keystorePropertiesFile.inputStream().use { load(it) }
    }
}

fun signingValue(propertyName: String, envName: String): String? {
    val fromFile = keystoreProperties.getProperty(propertyName)
    if (!fromFile.isNullOrBlank()) return fromFile
    return System.getenv(envName)?.takeIf { it.isNotBlank() }
}

val releaseStoreFile = signingValue("storeFile", "BAITUANTUAN_KEYSTORE_FILE")
val releaseStorePassword = signingValue("storePassword", "BAITUANTUAN_KEYSTORE_PASSWORD")
val releaseKeyAlias = signingValue("keyAlias", "BAITUANTUAN_KEY_ALIAS")
val releaseKeyPassword = signingValue("keyPassword", "BAITUANTUAN_KEY_PASSWORD") ?: releaseStorePassword

// 绝对路径按原样使用，相对路径按 rootProject（android/）解析。
val releaseStoreFileResolved: File? = releaseStoreFile?.let { path ->
    val candidate = File(path)
    if (candidate.isAbsolute) candidate else rootProject.file(path)
}

val hasReleaseKeystore = releaseStoreFileResolved != null &&
    releaseStorePassword != null &&
    releaseKeyAlias != null

android {
    namespace = "com.baituantuan.pet"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.baituantuan.pet"
        minSdk = 26
        targetSdk = 35
        // 版号规则：正式版从 1.3.0 / 3 起算，此后每发布一次 versionCode +1。
        versionCode = 3
        versionName = "1.3.0"
    }

    signingConfigs {
        if (hasReleaseKeystore) {
            create("release") {
                storeFile = releaseStoreFileResolved
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        getByName("release") {
            // 未配置密钥时为 null，AGP 会产出 app-release-unsigned.apk
            signingConfig = signingConfigs.findByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = JavaVersion.VERSION_17.toString()
    }

    buildFeatures { compose = true }
    packaging { resources.excludes += "/META-INF/{AL2.0,LGPL2.1}" }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    androidTestImplementation(composeBom)
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.10.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.datastore:datastore-preferences:1.1.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    debugImplementation("androidx.compose.ui:ui-tooling")
}
