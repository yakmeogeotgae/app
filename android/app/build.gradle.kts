import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

// FCM(#43). 설정 파일은 Git 밖이다. 없으면 플러그인을 쓰지 않아 디버그 빌드는 FCM만 꺼진다(docs/credentials.md).
val hasGoogleServices: Boolean = file("google-services.json").exists()
if (hasGoogleServices) {
    apply(
        plugin =
            libs.plugins.google.services
                .get()
                .pluginId,
    )
}

/**
 * Git 밖의 secrets.properties의 [name], 없으면 환경 변수 [variable](CI)다(docs/credentials.md). 둘 다 없으면 임시 값이다.
 */
fun secretValue(
    name: String,
    variable: String,
): String =
    Properties()
        .apply {
            val file = rootProject.file("secrets.properties")
            if (file.exists()) file.inputStream().use { load(it) }
        }.getProperty(name)
        ?: providers.environmentVariable(variable).orNull?.takeIf { it.isNotBlank() }
        ?: "PLACEHOLDER_$variable"

/** Apple 웹 로그인(#42) */
val appleServiceId: String = secretValue("apple.serviceId", "APPLE_SERVICE_ID")
val appleRedirectUrl: String = secretValue("apple.redirectUrl", "APPLE_REDIRECT_URL")

/** 카카오 네이티브 앱 키(#41) */
val kakaoAppKey: String = secretValue("kakao.nativeAppKey", "KAKAO_NATIVE_APP_KEY")

android {
    namespace = "app.yakmeogeotgae"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "app.yakmeogeotgae"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "0.1.0"

        // 백엔드 주소(#44, 경로 `/v1`은 빼고 적는다). 임시 값이면 디버그는 목 API를 쓴다.
        buildConfigField("String", "API_BASE_URL", "\"${yakProperty("yak.apiBaseUrl")}\"")
        // 약관 `보기`의 주소(A1-Terms). 값은 gradle.properties의 yak.* 이고, 임시 값이면 화면이 열지 않는다(spec #19).
        buildConfigField("String", "TERMS_URL", "\"${yakProperty("yak.termsUrl")}\"")
        buildConfigField("String", "PRIVACY_URL", "\"${yakProperty("yak.privacyUrl")}\"")
        // 강제 업데이트의 `업데이트하기`가 여는 주소(Z6d). 임시 값이면 열지 않는다(spec #39).
        buildConfigField("String", "STORE_URL", "\"${yakProperty("yak.storeUrl")}\"")
        // 카카오 로그인과 카카오톡 공유(#41). 임시 값이면 디버그는 목 로그인을 쓴다.
        buildConfigField("String", "KAKAO_NATIVE_APP_KEY", "\"$kakaoAppKey\"")
        manifestPlaceholders["kakaoAppKey"] = kakaoAppKey
        // Apple 웹 로그인(#42). 임시 값이면 디버그는 목 로그인을 쓴다.
        buildConfigField("String", "APPLE_SERVICE_ID", "\"$appleServiceId\"")
        buildConfigField("String", "APPLE_REDIRECT_URL", "\"$appleRedirectUrl\"")
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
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

    testOptions {
        unitTests.isIncludeAndroidResources = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

fun yakProperty(name: String): String = providers.gradleProperty(name).getOrElse("")

/**
 * 릴리스 꾸러미를 만들기 전에 임시 값(`PLACEHOLDER_`)이 남았는지 본다(docs/credentials.md).
 * `yak.apiBaseUrl`은 https 주소여야 한다. 앱은 HTTPS만 쓴다(ADR-0010).
 * `:app:compileReleaseKotlin`(scripts/check.sh)은 이 작업에 기대지 않는다.
 */
val verifyReleaseConfig by tasks.registering {
    group = "verification"
    description = "릴리스 설정에 임시 값(PLACEHOLDER_)이 없는지 확인한다"
    val names = listOf("yak.apiBaseUrl", "yak.termsUrl", "yak.privacyUrl", "yak.storeUrl")
    val values =
        names.associateWith { providers.gradleProperty(it).orElse("") } +
            ("kakao.nativeAppKey" to providers.provider { kakaoAppKey }) +
            ("apple.serviceId" to providers.provider { appleServiceId }) +
            ("apple.redirectUrl" to providers.provider { appleRedirectUrl }) +
            ("app/google-services.json" to providers.provider { if (hasGoogleServices) "있음" else "" })
    val apiBaseUrl = providers.gradleProperty("yak.apiBaseUrl").orElse("")
    doLast {
        val placeholders = values.filter { (_, value) -> value.get().isBlank() || value.get().startsWith("PLACEHOLDER_") }.keys
        if (placeholders.isNotEmpty()) {
            throw GradleException("릴리스 설정에 임시 값이 남아 있어요: ${placeholders.joinToString()}. docs/credentials.md를 보세요.")
        }
        if (!apiBaseUrl.get().startsWith("https://")) {
            throw GradleException("yak.apiBaseUrl은 https 주소여야 해요.")
        }
    }
}

tasks.matching { it.name == "assembleRelease" || it.name == "bundleRelease" }.configureEach {
    dependsOn(verifyReleaseConfig)
}

dependencies {
    implementation(project(":core:designsystem"))
    implementation(project(":core:domain"))
    implementation(project(":core:data"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.hilt.navigation.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.hilt.android)
    implementation(libs.kakao.user)
    implementation(libs.kakao.share)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.messaging)
    ksp(libs.hilt.compiler)
    debugImplementation(libs.compose.ui.tooling)
    debugImplementation(libs.compose.ui.test.manifest)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.hilt.android.testing)
    kspTest(libs.hilt.compiler)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test.junit4)
}
