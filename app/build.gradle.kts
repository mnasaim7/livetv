plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val build = (findProperty("versionCode") as String?)?.toIntOrNull() ?: 1
val keyPass: String? = System.getenv("SIGN_KEY")?.takeIf { it.isNotBlank() }

android {
    namespace = "com.airlinks.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.airlinksnetwork.app"
        minSdk = 24
        targetSdk = 36
        versionCode = build
        versionName = "1.0.$build"
        buildConfigField("String", "BASE", "\"https://airlinksnetwork.com/billing/\"")
        buildConfigField("String", "PORTAL", "\"https://airlinknetwork.zima.cloud/\"")
        buildConfigField("String", "UPDATES", "\"https://github.com/mnasaim7/livetv/releases/download/airlinks/\"")
        buildConfigField("boolean", "QA", "false")
        androidResources.localeFilters += "en"
    }

    // The key itself is in signing/ (locked with the SIGN_KEY secret). Without the secret the APK is left unsigned.
    signingConfigs {
        if (keyPass != null) create("release") {
            storeFile = rootProject.file("signing/airlinks.p12")
            storeType = "pkcs12"
            storePassword = keyPass
            keyAlias = "airlinks"
            keyPassword = keyPass
            enableV2Signing = true
            enableV3Signing = true
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (keyPass != null) signingConfig = signingConfigs.getByName("release")
        }
        // same shrunk build, pointed at the test server in ci/mock.py
        create("qa") {
            initWith(getByName("release"))
            applicationIdSuffix = ".qa"
            signingConfig = signingConfigs.getByName("debug")
            buildConfigField("String", "BASE", "\"http://10.0.2.2:8099/\"")
            buildConfigField("String", "PORTAL", "\"http://10.0.2.2:8099/portal\"")
            buildConfigField("String", "UPDATES", "\"http://10.0.2.2:8099/update/\"")
            buildConfigField("boolean", "QA", "true")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        isCoreLibraryDesugaringEnabled = true
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true; buildConfig = true }
    packaging { resources.excludes += setOf("META-INF/*.version", "META-INF/**/LICENSE.txt", "kotlin/**", "DebugProbesKt.bin") }
    lint { checkReleaseBuilds = false; abortOnError = false }
}

dependencies {
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.3")
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.core:core-splashscreen:1.0.1")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.biometric:biometric:1.1.0")
    implementation("androidx.fragment:fragment-ktx:1.8.5")
    implementation("androidx.work:work-runtime-ktx:2.10.0")
    implementation("com.google.firebase:firebase-messaging:24.1.0")
}
