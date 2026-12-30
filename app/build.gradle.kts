import java.io.File
import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.dagger.hilt.android")
    id("com.google.devtools.ksp")
    id("androidx.baselineprofile")
}

private val channelVersionPattern = Regex("^(\\d+)(?:\\.(\\d+))?(?:\\.(\\d+))?(?:-[a-z0-9]+(?:[.-][a-z0-9]+)*)?(?:\\+[a-z0-9.-]+)?$", RegexOption.IGNORE_CASE)
private val betaNumberPattern = Regex("-beta(?:[.]?(\\d+))?", RegexOption.IGNORE_CASE)

fun channelVersionCode(versionName: String): Int? {
    val raw = versionName.trim().removePrefix("v").removePrefix("V")
    val match = channelVersionPattern.matchEntire(raw) ?: return null
    val major = match.groupValues[1].toLongOrNull() ?: return null
    val minor = match.groupValues[2].ifEmpty { "0" }.toLongOrNull() ?: return null
    val patch = match.groupValues[3].ifEmpty { "0" }.toLongOrNull() ?: return null
    if (major > 2100 || minor !in 0..99 || patch !in 0..99) return null
    val beta = betaNumberPattern.find(raw)
    val suffix = if (beta == null) 99L else beta.groupValues[1].ifEmpty { "1" }.toLongOrNull()?.coerceIn(1L, 98L) ?: 98L
    val code = major * 1_000_000L + minor * 10_000L + patch * 100L + suffix
    return code.takeIf { it in 1..2_100_000_000L }?.toInt()
}

val appVersionName = "1.1.9"
val testingVersionSuffix = "-beta.1"

val localProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) {
        file.inputStream().use { load(it) }
    }
}

fun secret(name: String): String? =
    System.getenv(name)?.takeIf { it.isNotBlank() }
        ?: localProperties.getProperty(name)?.takeIf { it.isNotBlank() }

android {
    namespace = "com.mioo.dao"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.mioo.dao"
        minSdk = 26
        targetSdk = 34
        versionCode = requireNotNull(channelVersionCode(appVersionName))
        versionName = appVersionName

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("boolean", "BETA", "false")
    }

    val releaseStorePath = secret("RELEASE_STORE_FILE")
    val releaseStore = releaseStorePath?.let { path ->
        val candidate = File(path)
        if (candidate.isAbsolute) candidate else rootProject.file(path)
    }
    val releaseStorePassword = secret("RELEASE_STORE_PASSWORD")
    val releaseKeyAlias = secret("RELEASE_KEY_ALIAS")
    val releaseKeyPassword = secret("RELEASE_KEY_PASSWORD")
    val hasReleaseKeystore = releaseStore != null &&
        releaseStore.exists() &&
        !releaseStorePassword.isNullOrBlank() &&
        !releaseKeyAlias.isNullOrBlank() &&
        !releaseKeyPassword.isNullOrBlank()

    if (hasReleaseKeystore && releaseStore != null) {
        val store = releaseStore
        val storePass = releaseStorePassword.orEmpty()
        val alias = releaseKeyAlias.orEmpty()
        val keyPass = releaseKeyPassword.orEmpty()
        signingConfigs {
            create("release") {
                storeFile = store
                storePassword = storePass
                keyAlias = alias
                keyPassword = keyPass
            }
        }
    }

    // 测试版签名：与正式版不同的 keystore，可并行安装互不覆盖。
    // 未配置 BETA_* 时退回 debug 证书（同样与正式版不同签名）。
    val betaStorePath = secret("BETA_STORE_FILE")
    val betaStore = betaStorePath?.let { path ->
        val candidate = File(path)
        if (candidate.isAbsolute) candidate else rootProject.file(path)
    }
    val betaStorePassword = secret("BETA_STORE_PASSWORD")
    val betaKeyAlias = secret("BETA_KEY_ALIAS")
    val betaKeyPassword = secret("BETA_KEY_PASSWORD")
    val hasBetaKeystore = betaStore != null &&
        betaStore.exists() &&
        !betaStorePassword.isNullOrBlank() &&
        !betaKeyAlias.isNullOrBlank() &&
        !betaKeyPassword.isNullOrBlank()
    if (hasBetaKeystore && betaStore != null) {
        val store = betaStore
        val storePass = betaStorePassword.orEmpty()
        val alias = betaKeyAlias.orEmpty()
        val keyPass = betaKeyPassword.orEmpty()
        signingConfigs {
            create("beta") {
                storeFile = store
                storePassword = storePass
                keyAlias = alias
                keyPassword = keyPass
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            isDebuggable = false
            // A configured RELEASE_* keystore is used when present.
            // Otherwise keep the debug cert already shipped, so updates install in place.
            signingConfig = if (hasReleaseKeystore) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
        val verifyPreviewSigning = tasks.register("verifyPreviewSigning") {
            doLast {
                check(hasReleaseKeystore) { "Public preview APKs require the official RELEASE_* signing configuration." }
            }
        }
        tasks.matching { it.name == "packagePreview" || it.name == "signPreviewBundle" }.configureEach {
            dependsOn(verifyPreviewSigning)
        }
        // Public testing channel: same package and release signing identity as stable.
        create("preview") {
            initWith(getByName("release"))
            matchingFallbacks += listOf("release")
            versionNameSuffix = testingVersionSuffix
        }
        // 测试版：包名加 .beta 后缀可与正式版共存，签名独立，应用名区分
        create("beta") {
            matchingFallbacks += listOf("release")
            applicationIdSuffix = ".beta"
            versionNameSuffix = testingVersionSuffix
            isMinifyEnabled = true
            isShrinkResources = true
            isDebuggable = false
            signingConfig = if (hasBetaKeystore) {
                signingConfigs.getByName("beta")
            } else {
                signingConfigs.getByName("debug")
            }
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            buildConfigField("boolean", "BETA", "true")
            resValue("string", "app_name", "喵岛测试版")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

androidComponents {
    onVariants(selector().all()) { variant ->
        val name = appVersionName + if (variant.buildType in setOf("preview", "beta")) testingVersionSuffix else ""
        variant.outputs.forEach { it.versionCode.set(requireNotNull(channelVersionCode(name))) }
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

baselineProfile {
    automaticGenerationDuringBuild = false
    saveInSrc = true
}

dependencies {
    testImplementation("junit:junit:4.13.2")
    implementation("androidx.core:core-ktx:1.12.0")
    implementation("androidx.core:core-splashscreen:1.0.1")
    implementation("androidx.appcompat:appcompat:1.6.1")
    implementation("com.google.android.material:material:1.9.0")

    // Jetpack Compose
    val composeBom = platform("androidx.compose:compose-bom:2025.03.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("top.yukonga.miuix.kmp:miuix-android:0.3.4")
    implementation("dev.chrisbanes.haze:haze-android:1.1.1")
    implementation("androidx.activity:activity-compose:1.8.0")
    implementation("androidx.browser:browser:1.8.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.6.2")
    implementation("androidx.navigation:navigation-compose:2.7.5")
    implementation("androidx.hilt:hilt-navigation-compose:1.1.0")

    // Room
    val roomVersion = "2.6.0"
    implementation("androidx.room:room-runtime:$roomVersion")
    implementation("androidx.room:room-ktx:$roomVersion")
    ksp("androidx.room:room-compiler:$roomVersion")

    // DataStore
    implementation("androidx.datastore:datastore-preferences:1.0.0")

    // Retrofit & OkHttp
    implementation("com.squareup.retrofit2:retrofit:2.9.0")
    implementation("com.squareup.retrofit2:converter-moshi:2.9.0")
    implementation("com.squareup.okhttp3:okhttp:4.11.0")
    implementation("com.squareup.okhttp3:okhttp-dnsoverhttps:4.11.0")
    testImplementation("com.squareup.okhttp3:mockwebserver:4.11.0")
    implementation("com.squareup.okhttp3:logging-interceptor:4.11.0")

    // Moshi
    val moshiVersion = "1.15.0"
    implementation("com.squareup.moshi:moshi:$moshiVersion")
    ksp("com.squareup.moshi:moshi-kotlin-codegen:$moshiVersion")

    // Hilt
    val hiltVersion = "2.51.1"
    implementation("com.google.dagger:hilt-android:$hiltVersion")
    ksp("com.google.dagger:hilt-compiler:$hiltVersion")

    // Coil (Image Loading)
    implementation("io.coil-kt:coil-compose:2.5.0")
    implementation("io.coil-kt:coil-gif:2.5.0")
    implementation("androidx.exifinterface:exifinterface:1.3.6")
    // Decode composited GIF frames for upload compression.
    implementation("com.github.bumptech.glide:gifdecoder:4.16.0")

    // Coroutines
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3")

    // Baseline Profile installer — applies AOT profile on first install/update
    implementation("androidx.profileinstaller:profileinstaller:1.4.1")
    baselineProfile(project(":benchmark"))

    // ZXing Embedded QR Scanner
    implementation("com.journeyapps:zxing-android-embedded:4.3.0")

    // Background subscription poll (蓝岛-style local notifications)
    implementation("androidx.work:work-runtime-ktx:2.9.0")
    implementation("androidx.hilt:hilt-work:1.1.0")
    ksp("androidx.hilt:hilt-compiler:1.1.0")

}
