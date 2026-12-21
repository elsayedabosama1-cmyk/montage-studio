import java.util.Properties

plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }

// Signing details live outside the repository: CI supplies them through environment
// variables (GitHub Actions secrets), a local build may use keystore.properties (gitignored).
val keystorePropsFile = rootProject.file("keystore.properties")
val keystoreProps = Properties().apply {
    if (keystorePropsFile.exists()) keystorePropsFile.inputStream().use { load(it) }
}
val envStorePath = System.getenv("MONTAGE_KEYSTORE_PATH")?.takeIf { it.isNotBlank() }
val envStorePassword = System.getenv("MONTAGE_KEYSTORE_PASSWORD")?.takeIf { it.isNotBlank() }
val envKeyAlias = System.getenv("MONTAGE_KEY_ALIAS")?.takeIf { it.isNotBlank() }
val envKeyPassword = System.getenv("MONTAGE_KEY_PASSWORD")?.takeIf { it.isNotBlank() }
val hasEnvSigning = envStorePath != null && file(envStorePath).exists() &&
    envStorePassword != null && envKeyAlias != null && envKeyPassword != null

android {
    namespace = "studio.montage.app"
    compileSdk = 34

    defaultConfig {
        applicationId = "studio.montage.app"
        minSdk = 26
        targetSdk = 34
        versionCode = 42
        versionName = "0.24.5"
    }

    signingConfigs {
        // Fixed key for TEST builds only, so a newer test APK installs over an older one and keeps projects.
        getByName("debug") {
            storeFile = file("test-signing.keystore"); storePassword = "android"; keyAlias = "androiddebugkey"; keyPassword = "android"
        }
        if (hasEnvSigning) {
            create("release") {
                storeFile = file(envStorePath!!)
                storePassword = envStorePassword
                keyAlias = envKeyAlias
                keyPassword = envKeyPassword
                // v3 as well as v1/v2, signed with the same key.
                enableV3Signing = true
            }
        } else if (keystoreProps.getProperty("storeFile") != null) {
            create("release") {
                storeFile = rootProject.file(keystoreProps.getProperty("storeFile"))
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
                enableV3Signing = true
            }
        }
    }

    buildFeatures { compose = true }
    composeOptions { kotlinCompilerExtensionVersion = "1.5.14" }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17"; freeCompilerArgs += "-opt-in=androidx.media3.common.util.UnstableApi" }

    buildTypes {
        release {
            // Minification is on: the app has to fit in a small download, and every library it uses
            // ships consumer keep rules. Our own code is kept unrenamed (see proguard-rules.pro) so a
            // crash trace stays readable.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("release")
        }
        debug { applicationIdSuffix = ".debug"; versionNameSuffix = "-debug" }
    }
    // Lint starts its own JVM, and on a one-core box it competes with R8 for memory and kills the
    // build. It runs as its own task when wanted instead of on every release build.
    lint { checkReleaseBuilds = false; abortOnError = false }
    packaging { resources.excludes += setOf("/META-INF/{AL2.0,LGPL2.1}") }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("androidx.security:security-crypto:1.1.0-alpha06")
    implementation("androidx.work:work-runtime-ktx:2.9.0")
    testImplementation("org.json:json:20231013")
    val media3 = "1.3.1"
    implementation(platform("androidx.compose:compose-bom:2024.06.00"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.activity:activity-compose:1.9.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.0")
    implementation("androidx.media3:media3-exoplayer:$media3")
    implementation("androidx.media3:media3-transformer:$media3")
    implementation("androidx.media3:media3-effect:$media3")
    implementation("androidx.media3:media3-ui:$media3")
}
