plugins {
    id("com.android.application")
    id("com.google.gms.google-services")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.kapt")
    id("org.jetbrains.kotlin.plugin.compose")
}

val wajedDirectUpdates = providers.gradleProperty("wajedDirectUpdates").orElse("false").get().toBoolean()

android {
    namespace = "com.goldeniptv.player"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.wajedplay.player"
        minSdk = 24
        targetSdk = 36
        // Optional single APK for ARM phones, TVs and TV boxes (32 + 64 bit).
        // Normal AAB and local universal builds remain unchanged.
        if (providers.gradleProperty("wajedArmOnly").orElse("false").get().toBoolean()) {
            ndk {
                abiFilters += setOf("arm64-v8a", "armeabi-v7a")
            }
        }
        buildConfigField("boolean", "WAJED_DIRECT_UPDATES", wajedDirectUpdates.toString())
        versionCode = 34
        versionName = "2.1.2-smart-audio"
        buildConfigField(
            "String",
            "GOLDEN_PANEL_API",
            "\"https://goldenrq.xyz/golden-host-manager/api/index.php\""
        )
        buildConfigField(
            "String",
            "GOLDEN_ADS_API",
            "\"https://goldenrq.xyz/golden-host-manager/api/ads.php\""
        )
        buildConfigField(
            "String",
            "GOLDEN_DEVICE_REGISTER_API",
            "\"https://goldenrq.xyz/golden-host-manager/api/register-device-v2.php\""
        )
        val enrollmentUrl = providers.gradleProperty("wajedEnrollmentUrl").orElse("").get()
        require(enrollmentUrl.isBlank() || (enrollmentUrl.startsWith("https://") && enrollmentUrl.none { it == '"' || it == '\\' || it.isISOControl() })) {
            "wajedEnrollmentUrl must be a valid HTTPS URL"
        }
        buildConfigField("String", "WAJED_ENROLLMENT_URL", "\"$enrollmentUrl\"")
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables.useSupportLibrary = true
    }

    if (wajedDirectUpdates) sourceSets.getByName("main").manifest.srcFile("src/main/AndroidManifest-direct.xml")
    sourceSets.getByName("main").jniLibs.srcDir(project.layout.buildDirectory.dir("generated/wajedAudio/jniLibs"))

    signingConfigs {
        // A dedicated debug-only signing key is restored from a GitHub secret when configured.
        // Never use the production release key for debuggable APKs.
        val stableDebugKey = System.getenv("WAJED_DEBUG_KEYSTORE_FILE")
        if (!stableDebugKey.isNullOrBlank()) {
            require(file(stableDebugKey).isFile) { "Configured WAJED debug keystore does not exist" }
            getByName("debug") {
                storeFile = file(stableDebugKey)
                storePassword = "android"
                keyAlias = "androiddebugkey"
                keyPassword = "android"
            }
        }
        val releaseStoreBase64 = System.getenv("GOLDEN_KEYSTORE_BASE64")
        if (!releaseStoreBase64.isNullOrBlank() &&
            !System.getenv("GOLDEN_KEYSTORE_PASSWORD").isNullOrBlank() &&
            !System.getenv("GOLDEN_KEY_ALIAS").isNullOrBlank() &&
            !System.getenv("GOLDEN_KEY_PASSWORD").isNullOrBlank()
        ) {
            create("release") {
                storeFile = file("golden-release.jks")
                storePassword = System.getenv("GOLDEN_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("GOLDEN_KEY_ALIAS")
                keyPassword = System.getenv("GOLDEN_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            if (!System.getenv("GOLDEN_KEYSTORE_BASE64").isNullOrBlank() &&
                !System.getenv("GOLDEN_KEYSTORE_PASSWORD").isNullOrBlank() &&
                !System.getenv("GOLDEN_KEY_ALIAS").isNullOrBlank() &&
                !System.getenv("GOLDEN_KEY_PASSWORD").isNullOrBlank()
            ) {
                signingConfig = signingConfigs.getByName("release")
            }
            isMinifyEnabled = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
        freeCompilerArgs += listOf("-opt-in=kotlin.RequiresOptIn")
    }
    packaging {
        resources.excludes += setOf(
            "/META-INF/{AL2.0,LGPL2.1}",
            "META-INF/DEPENDENCIES",
            "META-INF/LICENSE*"
        )
    }
}

kapt {
    correctErrorTypes = true
}

dependencies {
    implementation(platform("com.google.firebase:firebase-bom:35.2.0"))
    implementation("com.google.firebase:firebase-messaging")
    val composeBom = platform("androidx.compose:compose-bom:2026.06.01")
    implementation(composeBom)
    implementation("androidx.compose.runtime:runtime-saveable")
    androidTestImplementation(composeBom)

    implementation("androidx.core:core-ktx:1.17.0")
    implementation("androidx.activity:activity-compose:1.12.4")
    implementation("androidx.activity:activity-ktx:1.12.4")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.10.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.10.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.10.0")

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.animation:animation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    debugImplementation("androidx.compose.ui:ui-tooling")

    implementation("androidx.media3:media3-exoplayer:1.11.1")
    implementation("androidx.media3:media3-decoder:1.11.1")
    // Same annotation version used by the matching upstream decoder sources.
    compileOnly("org.checkerframework:checker-qual:3.13.0")
    implementation("androidx.media3:media3-exoplayer-hls:1.11.1")
    implementation("androidx.media3:media3-exoplayer-dash:1.11.1")
    implementation("androidx.media3:media3-exoplayer-rtsp:1.11.1")
    // Stable alternative decoder, initialized only when a stream needs it.
    implementation("org.videolan.android:libvlc-all:3.6.5")
    implementation("androidx.media3:media3-ui:1.11.1")
    implementation("androidx.media3:media3-cast:1.11.1")

    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.google.zxing:core:3.5.3")
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")

    implementation("androidx.room:room-runtime:2.8.5")
    implementation("androidx.room:room-ktx:2.8.5")
    kapt("androidx.room:room-compiler:2.8.5")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.7.0")
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}

// CI must not publish an APK that silently omits Smart Audio.
val requireSmartAudio = providers.gradleProperty("wajedRequireAudioEngine").orElse("false")
val verifySmartAudioNative by tasks.registering {
    doLast {
        if (requireSmartAudio.get().toBoolean()) {
            val directory = layout.buildDirectory.dir("generated/wajedAudio/jniLibs").get().asFile
            for (abi in listOf("armeabi-v7a", "arm64-v8a", "x86", "x86_64")) {
                val library = directory.resolve("$abi/libffmpegJNI.so")
                check(library.isFile && library.length() > 0) { "Missing Smart Audio for $abi; run scripts/build-smart-audio.sh" }
            }
        }
    }
}
tasks.named("preBuild") { dependsOn(verifySmartAudioNative) }
