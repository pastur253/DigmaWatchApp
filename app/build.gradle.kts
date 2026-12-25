import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.compose.compiler)
}

android {
    namespace = "com.digma.watchapp"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.digma.watchapp"
        minSdk = 26
        targetSdk = 35
        versionCode = 13
        versionName = "0.1.4"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    val keystorePropsFile = rootProject.file("keystore.properties")
    val keystoreProps = Properties().apply {
        if (keystorePropsFile.exists()) {
            keystorePropsFile.inputStream().use { load(it) }
        }
    }

    signingConfigs {
        create("release") {
            val envPath = System.getenv("KEYSTORE_PATH")?.takeUnless { it.isBlank() }
                ?: keystoreProps.getProperty("storeFile")?.takeUnless { it.isBlank() }
            val keystoreFile = when {
                !envPath.isNullOrBlank() && file(envPath).exists() -> file(envPath)
                !envPath.isNullOrBlank() && rootProject.file(envPath).exists() -> rootProject.file(envPath)
                else -> null
            }
            val resolvedStorePassword = System.getenv("KEYSTORE_PASSWORD")
                ?.takeUnless { it.isBlank() || it == "true" }
                ?: keystoreProps.getProperty("storePassword")?.takeUnless { it.isBlank() }
            val resolvedKeyAlias = System.getenv("KEY_ALIAS")
                ?.takeUnless { it.isBlank() || it == "true" }
                ?: keystoreProps.getProperty("keyAlias")?.takeUnless { it.isBlank() }
            val resolvedKeyPassword = System.getenv("KEY_PASSWORD")
                ?.takeUnless { it.isBlank() || it == "true" }
                ?: keystoreProps.getProperty("keyPassword")?.takeUnless { it.isBlank() }

            if (keystoreFile != null && keystoreFile.exists() &&
                !resolvedStorePassword.isNullOrBlank() &&
                !resolvedKeyAlias.isNullOrBlank() &&
                !resolvedKeyPassword.isNullOrBlank()
            ) {
                storeFile = keystoreFile
                storePassword = resolvedStorePassword
                keyAlias = resolvedKeyAlias
                keyPassword = resolvedKeyPassword
            } else if (System.getenv("REQUIRE_RELEASE_SIGNING").equals("true", ignoreCase = true)) {
                throw GradleException("Release signing credentials are required when REQUIRE_RELEASE_SIGNING=true")
            } else {
                initWith(getByName("debug"))
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.getByName("release")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            if (keystoreProps.getProperty("signDebugWithRelease") == "true") {
                signingConfig = signingConfigs.getByName("release")
            }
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
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    lint {
        checkReleaseBuilds = true
        abortOnError = false
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.kotlinx.coroutines.android)

    testImplementation(libs.junit)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
