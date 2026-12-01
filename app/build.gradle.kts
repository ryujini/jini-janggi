import java.util.Base64

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// 릴리스 서명: 고정 release 키로 서명합니다.
//  - SIGNING_KEY_FILE : 미리 풀어 둔 키스토어 파일 경로 (CI 가 secret 을 base64 로 풀어 둠)
//  - SIGNING_KEYSTORE_B64 : 키스토어를 base64 로 담은 secret (있으면 여기서 직접 풉니다)
// 둘 다 없으면(로컬 실험 빌드) 안드로이드 표준 debug 열쇠로 서명합니다.
val signingKeyFile: File? = run {
    val direct = System.getenv("SIGNING_KEY_FILE")?.let { File(it) }?.takeIf { it.isFile }
    if (direct != null) return@run direct
    val b64 = System.getenv("SIGNING_KEYSTORE_B64")?.trim()?.takeIf { it.isNotEmpty() } ?: return@run null
    runCatching {
        val f = File(rootProject.layout.buildDirectory.get().asFile, "signing/release.jks")
        f.parentFile?.mkdirs()
        f.writeBytes(Base64.getDecoder().decode(b64))
        f
    }.getOrNull()
}
val hasSigningKey = signingKeyFile != null
val signingAlias: String? = System.getenv("SIGNING_KEY_ALIAS") ?: System.getenv("SIGNING_ALIAS")

android {
    namespace = "com.ryujini.jinijanggi"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.ryujini.jinijanggi"
        minSdk = 26
        targetSdk = 34
        versionCode = 10
        versionName = "1.0.8"

        // v1.0.6: 설정의 'Google Gemini' 엔진이 쓰는 Gemini 키.
        // 저장소가 공개라 소스를 적지 않고, CI(GitHub Actions)의 secret 을 환경변수로 받아 심습니다.
        // 사용자가 설정에 자기 키를 넣으면 그 키가 우선하고, 비어 있으면 이 내장 키를 씁니다.
        buildConfigField(
            "String",
            "GEMINI_API_KEY",
            "\"" + (System.getenv("GEMINI_API_KEY") ?: "") + "\""
        )

        // 폰: arm64-v8a, 에뮬레이터: x86_64. 두 ABI 모두 Fairy-Stockfish 를 함께 넣습니다.
        ndk {
            abiFilters += listOf("arm64-v8a", "x86_64")
        }
    }

    signingConfigs {
        if (hasSigningKey) {
            require(signingAlias != null) { "SIGNING_KEY_ALIAS secret 이 필요합니다" }
            create("release") {
                storeFile = signingKeyFile
                storePassword = System.getenv("SIGNING_STORE_PASS")
                keyAlias = signingAlias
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

    testOptions {
        unitTests.isIncludeAndroidResources = true
        unitTests.all {
            // Robolectric 이 임시 파일·의존성 jar 를 쓸 수 있는 확실한 위치를 지정합니다.
            val tmp = layout.buildDirectory.dir("test-tmp").get().asFile.apply { mkdirs() }
            it.systemProperty("java.io.tmpdir", tmp.absolutePath)
            it.systemProperty("user.home", tmp.absolutePath)
            // 테스트 JVM 이 쓰는 스레드·메모리를 묶어 둡니다(작은 러너에서도 안정적).
            it.maxHeapSize = "1536m"
            it.maxParallelForks = 1
            it.jvmArgs("-XX:ActiveProcessorCount=1", "-XX:MaxMetaspaceSize=512m", "-Xss768k")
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

    // 온디바이스 Gemma 4 추론 (MediaPipe LLM Inference). 설정에서 고른 '온디바이스 Gemma 4' 엔진이 씁니다.
    implementation("com.google.mediapipe:tasks-genai:0.10.35")

    implementation(platform("androidx.compose:compose-bom:2024.06.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")

    testImplementation("junit:junit:4.13.2")
    // 화면이 실제로 그려지는지(구성 단계에서 죽지 않는지) 확인하는 스모크 테스트용
    testImplementation("org.robolectric:robolectric:4.12.2")
    testImplementation("androidx.test:core-ktx:1.5.0")
    testImplementation("androidx.compose.ui:ui-test-junit4")
    testImplementation("androidx.compose.ui:ui-test-manifest")
}
