plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
}

val flexrProxyUrl = (project.findProperty("FLEXR_PROXY_URL") as String?)
    ?: "https://flexr-proxy.vercel.app"

android {
    namespace = "sh.kakarot.flexr"
    compileSdk = 37

    defaultConfig {
        applicationId = "sh.kakarot.flexr"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("String", "PROXY_BASE_URL", "\"$flexrProxyUrl\"")
    }

    signingConfigs {
        create("release") {
            val ksPath = project.findProperty("FLEXR_KEYSTORE_PATH") as String?
            val ksPass = project.findProperty("FLEXR_KEYSTORE_PASSWORD") as String?
            val keyAliasVal = project.findProperty("FLEXR_KEY_ALIAS") as String?
            val keyPassVal = project.findProperty("FLEXR_KEY_PASSWORD") as String?
            if (ksPath != null && file(ksPath).exists()) {
                storeFile = file(ksPath)
                storePassword = ksPass ?: ""
                keyAlias = keyAliasVal ?: "flexr"
                keyPassword = keyPassVal ?: ""
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            isShrinkResources = false
            val relSigning = signingConfigs.getByName("release")
            if (relSigning.storeFile != null) {
                signingConfig = relSigning
            }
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
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.mlkit.text.recognition)
    implementation(libs.multimult)
    implementation(libs.okhttp)
    implementation(libs.seeker.connect)
    implementation(libs.seeker.connect.compose)
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
