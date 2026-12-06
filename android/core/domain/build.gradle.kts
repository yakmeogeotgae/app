// 순수 Kotlin 모듈. Android 의존성을 넣지 않는다(architecture.md 의존 방향).
plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        allWarningsAsErrors.set(true)
    }
}

dependencies {
    api(libs.kotlinx.serialization.json)
    testImplementation(libs.junit)
}

// 두 앱이 함께 읽는 시간 규칙 사례(shared/time-rules-cases.json). 테스트의 작업 폴더에 기대지 않는다.
tasks.test {
    val cases =
        rootProject.layout.projectDirectory
            .file("../shared/time-rules-cases.json")
            .asFile
    inputs.file(cases)
    systemProperty("timeRulesCases", cases.absolutePath)
}
