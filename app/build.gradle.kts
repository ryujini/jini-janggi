plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// 릴리스 서명: CI 에 SIGNING_KEY_BASE64 secret 이 있으면 그 열쇠로 서명하고,
// 없으면 안드로이드 표준 debug 열쇠로 서명합니다(설치는 그대로 됩니다).
val signingKeyFile: File? = System.getenv("SIGNING_KEY_FILE")
    ?.let { File(it) }
    ?.takeIf { it.isFile }
val hasSigningKey = signingKeyFile != null

android {
    namespace = "com.ryujini.jinijanggi"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.ryujini.jinijanggi"
        minSdk = 26
        targetSdk = 34
        versionCode = 2
        versionName = "1.0.1"

        // 폰: arm64-v8a, 에뮬레이터: x86_64. 두 ABI 모두 Fairy-Stockfish 를 함께 넣습니다.
        ndk {
            abiFilters += listOf("arm64-v8a", "x86_64")
        }
    }

    signingConfigs {
        if (hasSigningKey) {
            create("release") {
                storeFile = signingKeyFile
                storePassword = System.getenv("SIGNING_STORE_PASS")
                keyAlias = System.getenv("SIGNING_ALIAS")
                keyPassword = System.getenv("SIGNING_KEY_PASS")
                storeType = if (signingKeyFile!!.name.endsWith(".jks")) "JKS" else "PKCS12"
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = if (hasSigningKey) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    composeOptions {
        // Kotlin 1.9.24 와 짝이 맞는 Compose 컴파일러.
        kotlinCompilerExtensionVersion = "1.5.14"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    packaging {
        // 장기 엔진(libjanggi.so)은 라이브러리가 아니라 실행 파일입니다.
        // APK 안에 압축된 채로 두면 실행할 수 없으므로 설치 때 풀리도록 합니다.
        jniLibs {
            useLegacyPackaging = true
            keepDebugSymbols += "**/libjanggi.so"
        }
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")

    // 한 판이 끝나면 보여 주는 전면 광고 (Google AdMob)
    implementation("com.google.android.gms:play-services-ads:23.1.0")
    implementation("androidx.activity:activity-compose:1.9.0")

    implementation(platform("androidx.compose:compose-bom:2024.06.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")

    testImplementation("junit:junit:4.13.2")
}
