plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "app.starshore"
    compileSdk = 34

    defaultConfig {
        applicationId = "app.starshore"
        minSdk = 24
        targetSdk = 34
        versionCode = 1
        versionName = "1.0.0"
        // Library Rust hanya dibuat untuk arm64-v8a. Tanpa library (build lokal tanpa Rust), aplikasi memakai kode Kotlin.
        ndk {
            abiFilters += listOf("arm64-v8a")
        }
    }

    signingConfigs {
        create("release") {
            storeFile = file("keystore.jks")
            storePassword = System.getenv("KEYSTORE_PASSWORD")
            keyAlias = System.getenv("KEY_ALIAS")
            keyPassword = System.getenv("KEY_PASSWORD")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // Kunci rilis hanya dipakai bila password terisi (bukan string kosong) DAN file keystore ada.
            // Cabang biasa (bukan tag) tanpa keystore: pakai kunci debug supaya APK uji tetap jadi.
            // Build tag v*: wajib kunci rilis; kalau tidak lengkap, gagalkan build (jangan rilis APK debug-signed).
            val ksPass = System.getenv("KEYSTORE_PASSWORD")
            val ksFile = file("keystore.jks")
            val canRelease = !ksPass.isNullOrBlank() && ksFile.exists()
            val isTag = (System.getenv("GITHUB_REF") ?: "").startsWith("refs/tags/v")
            if (isTag && !canRelease) {
                throw GradleException("Build tag rilis butuh keystore.jks dan KEYSTORE_PASSWORD; tidak boleh rilis dengan kunci debug")
            }
            signingConfig = if (canRelease) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
        }
    }

    packaging {
        jniLibs {
            // library native disimpan tanpa kompresi dan selaras 16 KB (AGP 8.5.1 ke atas)
            useLegacyPackaging = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
        freeCompilerArgs += "-opt-in=androidx.media3.common.util.UnstableApi"
    }
    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
    lint {
        abortOnError = false
        checkReleaseBuilds = false
    }
}

dependencies {
    implementation("androidx.media3:media3-transformer:1.4.1")
    implementation("androidx.media3:media3-effect:1.4.1")
    implementation("androidx.media3:media3-common:1.4.1")
    implementation("dev.rikka.shizuku:api:13.1.5")
    implementation("dev.rikka.shizuku:provider:13.1.5")
    testImplementation("junit:junit:4.13.2")
}

// CI membangun library Rust untuk host dan memberi tahu lokasinya, supaya tes paritas Kotlin lawan Rust
// berjalan lewat JNI sungguhan. Tanpa variabel ini tes paritas dilewati (build lokal tetap hijau).
tasks.withType<Test>().configureEach {
    val dir = System.getenv("STARSHORE_HOST_LIB_DIR")
    if (!dir.isNullOrBlank()) systemProperty("java.library.path", dir)
}
