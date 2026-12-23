plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// GitHub Actions ye values khud bhejta hai (repo ka naam, branch, build number)
val repoSlug = (project.findProperty("repoSlug") as String?) ?: "USERNAME/REPO"
val branchName = (project.findProperty("branchName") as String?) ?: "main"
val ciVersion = (project.findProperty("versionCode") as String?)?.toIntOrNull() ?: 1

android {
    namespace = "com.nx.player"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.nx.player"
        minSdk = 21
        targetSdk = 35
        versionCode = ciVersion
        versionName = "1.0.$ciVersion"
        buildConfigField("String", "REPO_SLUG", "\"$repoSlug\"")
        buildConfigField("String", "BRANCH", "\"$branchName\"")
    }

    signingConfigs {
        create("release") {
            storeFile = file("nxtv.keystore")
            storePassword = "nxtv12345"
            keyAlias = "nxtv"
            keyPassword = "nxtv12345"
            enableV1Signing = true
            enableV2Signing = true
            enableV3Signing = true
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName("release")
        }
        debug {
            signingConfig = signingConfigs.getByName("release")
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
    // Har processor ke liye alag chhoti APK + ek universal
    splits {
        abi {
            isEnable = true
            reset()
            include("armeabi-v7a", "arm64-v8a")
            isUniversalApk = false
        }
    }
    packaging {
        jniLibs { useLegacyPackaging = true }
    }
    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("io.coil-kt:coil-compose:2.7.0")

    // VLC player (har format chalata hai, slow internet par behtar)
    implementation("org.videolan.android:libvlc-all:3.6.5")
}
