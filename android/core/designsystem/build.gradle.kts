// 토큰, 그림, 글꼴, 공용 부품. 모델과 API(:core:domain, :core:data)를 가져오지 않는다(architecture.md 의존 방향).
plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "app.yakmeogeotgae.core.designsystem"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        minSdk = 26
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

// dev-kit에서 복사한 토큰 파일은 dev-kit과 견주기 쉽게 모양을 그대로 둔다(spec #13 "AI가 정한 것").
ktlint {
    filter {
        rootDir
            .resolve("../dev-kit/android/designsystem")
            .listFiles()
            .orEmpty()
            .forEach { exclude("**/core/designsystem/${it.name}") }
    }
}

dependencies {
    // 덮개 창의 상태 바 아이콘 색(WindowCompat)
    implementation(libs.androidx.core.ktx)
    api(platform(libs.compose.bom))
    api(libs.compose.ui)
    api(libs.compose.foundation)
    api(libs.compose.material3)
    api(libs.compose.ui.tooling.preview)
    debugImplementation(libs.compose.ui.tooling)
    // 부품 갤러리(src/debug)의 시스템 뒤로 가기
    debugImplementation(libs.androidx.activity.compose)
    debugImplementation(libs.compose.ui.test.manifest)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.compose.ui.test.junit4)
    testImplementation(libs.kotlinx.coroutines.test)
}
