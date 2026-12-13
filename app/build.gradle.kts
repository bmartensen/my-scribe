import com.android.build.api.artifact.SingleArtifact

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// Release signing from environment variables or user Gradle properties, never from the checkout.
// A complete neutral profile takes precedence; the compatible profile is selected as a whole.
val signingFields = listOf("storeFile", "storePassword", "keyAlias", "keyPassword")
val signingEnv = listOf("MY_SCRIBE_STORE_FILE", "MY_SCRIBE_STORE_PASSWORD", "MY_SCRIBE_KEY_ALIAS", "MY_SCRIBE_KEY_PASSWORD")
val neutralSigning = signingFields.mapIndexed { index, field ->
    providers.environmentVariable(signingEnv[index]).orNull?.takeIf { it.isNotBlank() }
        ?: providers.gradleProperty("myScribe.signing.$field").orNull?.takeIf { it.isNotBlank() }
}
val compatibleSigning = listOf("StoreFile", "StorePassword", "KeyAlias", "KeyPassword").map { field ->
    providers.gradleProperty("martensening$field").orNull?.takeIf { it.isNotBlank() }
}
val releaseSigning = if (neutralSigning.any { it != null }) neutralSigning else compatibleSigning

android {
    namespace = "com.martensening.my_scribe"
    compileSdk = 37
    buildToolsVersion = "37.0.0"
    ndkVersion = "30.0.16248370"

    defaultConfig {
        applicationId = "com.martensening.my_scribe"
        minSdk = 29
        targetSdk = 36
        versionCode = providers.gradleProperty("myScribe.versionCode").get().toInt()
        versionName = providers.gradleProperty("myScribe.versionName").get()
        manifestPlaceholders["appLabel"] = "@string/app_name"

        ndk {
            // whisper.cpp runs on 64-bit ARM phones; ggml picks the best NEON feature level at runtime.
            abiFilters += listOf("arm64-v8a")
        }
        externalNativeBuild {
            cmake {
                // whisper, ggml and its CPU backends are separate shared libraries.
                arguments += "-DANDROID_STL=c++_shared"
            }
        }
    }

    // Debug uses Android's local debug key. An incomplete release profile stays unsigned.
    signingConfigs {
        if (releaseSigning.all { it != null }) {
            create("release") {
                storeFile = file(releaseSigning[0]!!)
                storePassword = releaseSigning[1]
                keyAlias = releaseSigning[2]
                keyPassword = releaseSigning[3]
            }
        }
    }

    buildTypes {
        // A separate app next to the installed release, with its own models and settings.
        debug {
            manifestPlaceholders["appLabel"] = "My Scribe (Debug)"
        }
        release {
            signingConfig = signingConfigs.findByName("release")
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro"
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
        jniLibs {
            // ggml scans the native library directory for its CPU backends, so the libraries must be extracted.
            useLegacyPackaging = true
            // whisper.cpp also builds its Parakeet model library, which My Scribe does not use.
            excludes += "**/libparakeet.so"
        }
    }
    sourceSets {
        getByName("main") {
            // The license inventory is shown in About, from the same files the repository publishes.
            assets.directories.add("../licenses")
        }
    }
    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "4.1.2"
        }
    }
    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.kotlinx.coroutines.android)
    debugImplementation(libs.androidx.compose.ui.tooling)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}

// The debug app is com.martensening.my_scribe_debug; applicationIdSuffix cannot form it.
// Built APKs are also copied with the version name into the ignored .work/ directory.
val appVersion = providers.gradleProperty("myScribe.versionName").get()
val workDir = rootProject.layout.projectDirectory.dir(".work")
androidComponents {
    onVariants(selector().withBuildType("debug")) { variant ->
        variant.applicationId.set("com.martensening.my_scribe_debug")
    }
    onVariants { variant ->
        val variantName = variant.name.replaceFirstChar { it.uppercase() }
        val isDebug = variant.buildType == "debug"
        val apkDir = variant.artifacts.get(SingleArtifact.APK)
        val exportTask = tasks.register<Copy>("export${variantName}Apk") {
            from(apkDir)
            include("*.apk")
            into(workDir)
            rename { fileName ->
                when {
                    isDebug -> "MyScribe-$appVersion-debug.apk"
                    fileName.contains("unsigned", ignoreCase = true) -> "MyScribe-$appVersion-unsigned.apk"
                    else -> "MyScribe-$appVersion.apk"
                }
            }
        }
        tasks.matching { it.name == "assemble$variantName" }.configureEach {
            finalizedBy(exportTask)
        }
    }
}
